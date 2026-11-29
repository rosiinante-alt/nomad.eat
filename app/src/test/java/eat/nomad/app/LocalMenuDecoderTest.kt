package eat.nomad.app

import eat.nomad.app.ai.LocalMenuDecoder
import eat.nomad.app.ai.MenuPage
import eat.nomad.app.translate.PhraseTranslator
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The offline decoder is replayed against a captured page.
 *
 * The fixture is the OCR of a real menu photo (the Oyako chicken menu): the
 * same words, the same boxes, so the layout rules can be tuned on a plain JVM
 * instead of through a camera on a phone.
 */
class LocalMenuDecoderTest {

    private fun page(name: String): MenuPage {
        val text = File("src/test/resources/$name").readText()
        return Json { ignoreUnknownKeys = true }.decodeFromString(MenuPage.serializer(), text)
    }

    private fun decode(name: String): List<String> {
        val result = runBlocking {
            val decoder = LocalMenuDecoder(PhraseTranslator())
            decoder.trace = true
            decoder.decode(page(name))
        }
        println("--- $name : ${result.menu.restaurantContext} ---")
        result.menu.dishes.forEachIndexed { index, dish ->
            println("  ${dish.localName} = ${dish.priceText} [${result.kinds.getOrNull(index)}]")
        }
        return result.menu.dishes.map { "${it.localName}=${it.priceText}" }
    }

    private fun assertDish(dishes: List<String>, dish: String) {
        assertTrue("the menu should hold \"$dish\", it holds $dishes", dishes.contains(dish))
    }

    private fun assertNoDish(dishes: List<String>, name: String) {
        assertTrue(
            "the menu should not hold \"$name\", it holds $dishes",
            dishes.none { it.startsWith("$name=") },
        )
    }

    @Test
    fun readsTheOyakoMenu() {
        val dishes = decode("oyako.json")
        assertTrue("the menu should not be empty", dishes.isNotEmpty())

        // The signature dish of the place, with the two sizes it comes in.
        assertDish(dishes, "Oyako Chicken Bowl=¥498")
        assertDish(dishes, "Fried Chicken Bowl=¥478")
        assertDish(dishes, "Fried Chicken Meal=¥608")

        // The sets printed on the first line of prices.
        assertDish(dishes, "Salad Set=¥188")
        assertDish(dishes, "Potato Salad Set=¥218")
        assertDish(dishes, "Pickles Set=¥178")
        assertDish(dishes, "Kimchi Set=¥178")
        assertDish(dishes, "Fried Chicken Set=¥188")

        // The bowls and meals, printed on two lines each.
        assertDish(dishes, "Fried Chicken & Salty Green Onion Meal=¥708")
        assertDish(dishes, "Fried Chicken & Salty Green Onion Bowl=¥578")
        assertDish(dishes, "Fried Chicken & Beef Bowl=¥578")
        assertDish(dishes, "Chinese-style Fried Chicken Bowl=¥578")
        assertDish(dishes, "Fried Chicken Meal with Tartar Sauce=¥708")
        assertDish(dishes, "Fried Chicken Bowl with Tartar Sauce=¥578")

        // The extras printed along the bottom of the menu.
        assertDish(dishes, "Extra Fried Chicken=¥100")
        assertDish(dishes, "Extra Fried Chicken=¥200")
        assertDish(dishes, "Extra Beef=¥168")
        assertDish(dishes, "Extra Onion=¥128")
        assertDish(dishes, "Chili Scallion Oil=¥128")
        assertDish(dishes, "Gren Onions & Raw Egg=¥138")
        assertDish(dishes, "Raw Egg=¥88")
        assertDish(dishes, "Cheese=¥128")
        assertDish(dishes, "Pickles=¥128")
        assertDish(dishes, "Kimchi=¥128")
        assertDish(dishes, "Soft Boiled Egg=¥98")

        // The soups and the add-ons printed in the middle of the menu.
        assertDish(dishes, "Miso Soup=¥78")
        assertDish(dishes, "Pork Miso Soup=¥198")
        assertDish(dishes, "Pork Miso Soup=¥120")
        assertDish(dishes, "Asari Clam Soup=¥100")
        assertDish(dishes, "Chicken=¥110")

        // The price printed with the tax is not a dish of its own.
        assertNoDish(dishes, "Kimchi Set=¥195")
        assertNoDish(dishes, "Oyako Chicken Bowl=¥547")
    }
}
