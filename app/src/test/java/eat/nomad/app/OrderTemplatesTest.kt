package eat.nomad.app

import eat.nomad.app.ai.DecodedDish
import eat.nomad.app.order.OrderStyle
import eat.nomad.app.order.applyStyle
import eat.nomad.app.order.composeOffline
import eat.nomad.app.order.orderTotal
import eat.nomad.app.order.splitIntoSegments
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OrderTemplatesTest {

    private fun dish(
        local: String,
        romanized: String = "ramen",
        english: String = "Ramen",
        price: String = "¥900"
    ) = DecodedDish(
        localName = local,
        englishName = english,
        romanized = romanized,
        description = "",
        ingredients = emptyList(),
        allergens = emptyList(),
        spiceLevel = "mild",
        dietaryTags = emptyList(),
        priceText = price,
        priceValue = 0.0,
        variants = emptyList(),
        confidence = 1.0
    )

    @Test
    fun `offline japanese order has greeting, one segment per dish and a closing`() {
        val segments = composeOffline("ja", listOf(dish("ラーメン") to 1, dish("餃子") to 2))
        assertNotNull(segments)
        val segs = segments!!
        assertEquals(4, segs.size)
        assertTrue(segs.first().local.contains("すみません"))
        assertTrue(segs.last().local.contains("以上"))
    }

    @Test
    fun `quantity uses native japanese counters`() {
        val one = composeOffline("ja", listOf(dish("餃子") to 1))!!.first { it.local.contains("餃子") }
        val two = composeOffline("ja", listOf(dish("餃子") to 2))!!.first { it.local.contains("餃子") }
        assertTrue(one.local.contains("ひとつ"))
        assertTrue(two.local.contains("ふたつ"))
    }

    @Test
    fun `english dish segments read as a list`() {
        val segs = composeOffline("ja", listOf(dish("親子丼", english = "Oyako Chicken Bowl") to 2, dish("サラダセット", english = "Salad Set") to 1))!!
        val english = segs.joinToString(" ") { it.english }
        assertEquals(
            "Excuse me, I'd like to order. 2 × Oyako Chicken Bowl, 1 × Salad Set. That's all, thank you.",
            english
        )
    }

    @Test
    fun `no template exists for unsupported languages so the ai path is used`() {
        assertNull(composeOffline("th", listOf(dish("ข้าวผัด") to 1)))
    }

    @Test
    fun `just dishes style drops greeting and closing`() {
        val polite = composeOffline("ja", listOf(dish("ラーメン") to 1, dish("餃子") to 1))!!
        val short = applyStyle(polite, OrderStyle.JUST_DISHES)
        assertEquals(polite.size - 2, short.size)
        assertTrue(short.none { it.local.contains("すみません") })
    }

    @Test
    fun `total sums printed prices and keeps the currency format`() {
        val total = orderTotal(
            listOf(
                dish("親子丼", price = "¥498") to 1,
                dish("サラダセット", price = "+¥188") to 2
            )
        )
        assertEquals("¥874", total)
    }

    @Test
    fun `total is null when no price can be parsed`() {
        assertNull(orderTotal(listOf(dish("Water", price = "water") to 1)))
    }

    @Test
    fun `ai utterance is split into sentence segments`() {
        val segments = splitIntoSegments(
            "すみません。ラーメンをお願いします。",
            "Sumimasen. Ramen o onegai shimasu.",
            "Excuse me. I'd like a ramen."
        )
        assertEquals(2, segments.size)
        assertTrue(segments[0].local.contains("すみません"))
    }
}
