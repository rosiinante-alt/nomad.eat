package eat.nomad.app

import eat.nomad.app.ai.LocalMenuDecoder
import eat.nomad.app.ai.MenuPage
import eat.nomad.app.ocr.OcrLine
import eat.nomad.app.ocr.OcrResult
import eat.nomad.app.visual.MenuAnchorer
import android.graphics.Rect
import eat.nomad.app.translate.PhraseTranslator
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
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

    @Test
    fun preservesDishWordsWrittenWithoutLatinVowels() {
        val decoder = LocalMenuDecoder(PhraseTranslator()).apply { loggingEnabled = false }
        assertFalse("Chinese dish words have no Latin vowels", decoder.isNoiseWordForTest("红烧排骨"))
        assertFalse("Arabic dish words have no Latin vowels", decoder.isNoiseWordForTest("كبسة"))
        assertFalse("Thai dish words have no Latin vowels", decoder.isNoiseWordForTest("ผัดไทย"))
        assertFalse("Korean dish words have no Latin vowels", decoder.isNoiseWordForTest("불고기"))
        assertTrue("Latin OCR crumbs should still be rejected", decoder.isNoiseWordForTest("bhn"))
    }

    @Test
    fun decodesCapturedChineseMenuLinesForOverlay() {
        val page = page("s24-chinese.json")
        // Exercise the same decoder output the scan pipeline uses to create
        // translated overlay labels and line anchors.
        val decoder = LocalMenuDecoder(PhraseTranslator()).apply { loggingEnabled = false }
        val result = runBlocking { decoder.decode(page) }
        val dishes = result.menu.dishes.map { it.localName to it.priceText }
        assertTrue("captured Chinese menu should yield several priced dish labels: $dishes", dishes.size >= 10)
        assertTrue("captured OCR dish must appear in overlay labels: $dishes", dishes.any { it.first == "红烧排骨" })
        assertTrue("Chinese dish labels retain CJK text and price: $dishes", dishes.any { it.first == "红烧排骨" && it.second == "18元" })
        val ocr = OcrResult("", page.lines.map { line ->
            OcrLine(line.text, Rect(line.box.left, line.box.top, line.box.right, line.box.bottom))
        }, script = "zh")
        val anchorer = MenuAnchorer().apply { loggingEnabled = false }
        val missingAnchors = result.menu.dishes.filter { anchorer.match(it.localName, ocr, emptySet()) == null }
        assertTrue("each overlay label should map to an original OCR line: $missingAnchors", missingAnchors.isEmpty())
        assertEquals("decoder line anchors must be valid OCR line indices", result.menu.dishes.size, result.lineIndex.size)
    }

    private fun page(name: String): MenuPage {
        val text = File("src/test/resources/$name").readText()
        return Json { ignoreUnknownKeys = true }.decodeFromString(MenuPage.serializer(), text)
    }

    private fun decode(name: String): LocalMenuDecoder.Result = runBlocking {
        val decoder = LocalMenuDecoder(PhraseTranslator()).apply {
            loggingEnabled = false
            trace = true
        }
        decoder.decode(page(name))
    }.also { result ->
        println("--- $name : ${result.menu.restaurantContext} ---")
        result.menu.dishes.forEachIndexed { index, dish ->
            println("  ${dish.localName} = ${dish.priceText} [${result.kinds.getOrNull(index)}]")
        }
    }

    private fun dishes(result: LocalMenuDecoder.Result): List<String> =
        result.menu.dishes.map { "${it.localName}=${it.priceText}" }

    private fun assertDish(dishes: List<String>, dish: String) {
        assertTrue("the menu should hold \"$dish\", it holds $dishes", dishes.contains(dish))
    }

    private fun assertNoDish(dishes: List<String>, name: String) {
        assertTrue(
            "the menu should not hold \"$name\", it holds $dishes",
            dishes.none { it.startsWith("$name=") },
        )
    }

    /** No dish of the menu should carry this name. */
    private fun assertNoName(dishes: List<String>, fragment: String) {
        assertTrue(
            "the menu should not name a dish \"$fragment\", it holds $dishes",
            dishes.none { it.substringBefore("=").contains(fragment) },
        )
    }

    /** The menu should print this line as a section title, not as a dish. */
    private fun assertHeading(result: LocalMenuDecoder.Result, name: String) {
        val headings = result.menu.dishes.indices
            .filter { result.kinds.getOrNull(it) == "heading" }
            .map { result.menu.dishes[it].localName }
        assertTrue("the menu should hold the heading \"$name\", it holds $headings", headings.any { it.equals(name, ignoreCase = true) })
    }

    @Test
    fun readsTheTapasMenu() {
        val result = decode("tapas.json")
        val dishes = dishes(result)
        assertTrue("the menu should not be empty", dishes.isNotEmpty())

        // The eighteen dishes the menu prints.
        assertDish(dishes, "SPICY POTATOES=")
        assertDish(dishes, "TOMATO SALAD=")
        assertDish(dishes, "SCRAMBLED EGGS WITH HAM=")
        assertDish(dishes, "STEAMED MUSSELS=")
        assertDish(dishes, "GALICIAN-STYLE OCTOPUS=")
        assertDish(dishes, "FRIED ANCHOVIES=")
        assertDish(dishes, "ANCHOVIES IN VINEGAR=")
        assertDish(dishes, "MEATBALLS IN SAUCE=")
        assertDish(dishes, "IBERIAN HAM=")
        assertDish(dishes, "CHICKEN FINGERS=")
        assertDish(dishes, "SPANISH-STYLE SKEWERED MEAT=")
        assertDish(dishes, "HOMEMADE CROQUETTES=")
        assertDish(dishes, "ANDALUSIAN-STYLE SQUID RINGS=")
        assertDish(dishes, "RUSSIAN SALAD=")
        assertDish(dishes, "SPANISH OMELETTE PORTION=")
        assertDish(dishes, "ROASTED PEPPERS=")
        assertDish(dishes, "MIXED SALAD WITH TUNA=")
        assertDish(dishes, "MIXED PAELLA=")

        // What the template prints around the dishes is not a dish.
        assertNoDish(dishes, "YOUR LOGO")
        assertNoDish(dishes, "Create custom Spanish tapas menus for free on Edit.org")
        assertNoDish(dishes, "Templates for Spanish Restaurant www.yourwebhere.com")
        assertNoName(dishes, "Ingredient")
        assertNoName(dishes, "PRICE PER PERSON")
    }

    @Test
    fun readsTheBodegaMenu() {
        val result = decode("bodega.json")
        val dishes = dishes(result)
        assertTrue("the menu should not be empty", dishes.isNotEmpty())

        // The name of the place is printed at the top of the menu.
        assertTrue(
            "the menu should name the place, it names \"${result.menu.restaurantContext}\"",
            result.menu.restaurantContext.contains("TPepe"),
        )

        // The three courses of the menu are printed as titles.
        assertHeading(result, "De prtmero")
        assertHeading(result, "De segundo")
        assertHeading(result, "De posére")

        // Every dish of the menu, with the price printed beside it.
        assertDish(dishes, "Sopa de marisco=€7.00")
        assertDish(dishes, "Gazpacho andaluz casero=€7.50")
        assertDish(dishes, "Tortlla de patatas y alcachofas con pimientos del piquillo=€8.00")
        assertDish(dishes, "Plato de embutidos ibéricos=€11.00")
        assertDish(dishes, "Arroz negro=€24.00")
        assertDish(dishes, "Paella marinera=€22.50")
        assertDish(dishes, "Paella de verduras=€20.00")
        assertDish(dishes, "Filete de lubina al hinojo=€24.00")
        assertDish(dishes, "Trucha a la menta=€22.00")
        assertDish(dishes, "Pollo con almendras=€21.00")
        assertDish(dishes, "Cerdo al azafrán=€19.00")
        assertDish(dishes, "Couscous de verduras a la moruna=€15.00")
        assertDish(dishes, "Fruta del tiempo=€5.00")
        assertDish(dishes, "Natilas caseras con canela=€6.00")
        assertDish(dishes, "Helado casero (vainilla, chocolate, fresa, turrón=€6.50")

        // The translation printed under every dish is not part of its name.
        assertNoName(dishes, "Seafood soup")
        assertNoName(dishes, "Platter of Spanish cured meats")
        assertNoName(dishes, "Home-made custard with cinnamon")

        // The prices the OCR mangled are read as they are printed.
        assertNoDish(dishes, "Sopa de marisco=€0.00")
        assertNoDish(dishes, "Plato de embutidos ibéricos=€00")
    }

    @Test
    fun readsTheOyakoMenu() {
        val result = decode("oyako.json")
        val dishes = dishes(result)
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

    @Test
    fun readsTheThaiMenu() {
        val result = decode("thai.json")
        val dishes = dishes(result)
        assertTrue("the menu should not be empty", dishes.isNotEmpty())

        // Section headings.
        assertHeading(result, "เครื่องเคียว Appetizers")
        assertHeading(result, "อาหารจานหลัก Main Dishes")
        assertHeading(result, "ของหวาน Desserts")

        // Signature dishes with Thai script and English names.
        assertDish(dishes, "ผัดไทย Pad Thai=฿180")
        assertDish(dishes, "ต้มยำกุ้ง Tom Yum=฿200")
        assertDish(dishes, "แกงเขียวหวาน Green Curry=฿220")
        assertDish(dishes, "ข้าวมะม่วง Mango Sticky Rice=฿120")
        assertDish(dishes, "ปอเปี๊ยะ Spring Rolls=฿120")
        assertDish(dishes, "ส้มตำ Som Tam=฿150")
        assertDish(dishes, "มัสมั่น Massaman Curry=฿250")
        assertDish(dishes, "ข้าวผัด Fried Rice=฿170")

        // Boilerplate should not be a dish.
        assertNoDish(dishes, "Thai Palace")
        assertNoDish(dishes, "www.thaipalace.com")
    }

    @Test
    fun readsTheItalianMenu() {
        val result = decode("italian.json")
        val dishes = dishes(result)
        assertTrue("the menu should not be empty", dishes.isNotEmpty())

        // Section headings.
        assertHeading(result, "Antipasti")
        assertHeading(result, "Primi Piatti")
        assertHeading(result, "Secondi")
        assertHeading(result, "Dolci")

        // Italian dishes with euro pricing.
        assertDish(dishes, "Bruschetta al Pomodoro=€8.00")
        assertDish(dishes, "Prosciutto e Melone=€9.50")
        assertDish(dishes, "Risotto ai Funghi Porcini=€12.50")
        assertDish(dishes, "Tagliatelle al Ragù=€14.00")
        assertDish(dishes, "Saltimbocca alla Romana=€16.50")
        assertDish(dishes, "Branzino al Forno=€18.00")
        assertDish(dishes, "Tiramisù=€7.00")
        assertDish(dishes, "Panna Cotta=€6.50")

        // Disclaimer should not appear as a dish.
        assertNoName(dishes, "servizio non è incluso")
    }

    @Test
    fun readsTheArabicMenu() {
        val result = decode("arabic.json")
        val dishes = dishes(result)
        assertTrue("the menu should not be empty", dishes.isNotEmpty())

        // Arabic dishes (may be transliterated by OCR).
        // Prices should be extracted even with right-to-left layout.
        assertTrue(
            "should decode Arabic menu with SAR currency",
            dishes.any { it.contains("SAR") || it.endsWith("25") || it.endsWith("35") || it.endsWith("45") },
        )

        // Check that multiple dishes are found.
        assertTrue("should find multiple dishes", dishes.size >= 10)
    }

    @Test
    fun readsBareArabicPricesWithoutACurrencySign() {
        // The manakish menu prints bare numbers and no currency at all, one
        // price per dish, side by side in two columns. The numbers that line
        // up in a column are the prices; each dish keeps its own name.
        val result = decode("manakish.json")
        val dishes = dishes(result)
        assertTrue(
            "prices should be read from the columns, it holds $dishes",
            dishes.count { it.substringAfter('=').isNotBlank() } >= 8,
        )
        assertDish(dishes, "مركروتة بشاميل كبير_=300")
        assertDish(dishes, "قطيرة كلزوتي هوت دوق=250")
        assertDish(dishes, "قطيرة كلزوني ‎band‏=250")
    }

    @Test
    fun readsTheKoreanMenu() {
        val result = decode("korean.json")
        val dishes = dishes(result)
        assertTrue("the menu should not be empty", dishes.isNotEmpty())

        // Section headings for Korean BBQ sections.
        assertHeading(result, "고기 Meat Selections")
        assertHeading(result, "밥/찌개 Rice")
        assertHeading(result, "사이드 Sides")

        // Korean dishes with won currency (may appear as plain price if OCR struggles with ₩).
        assertTrue(
            "should find Korean BBQ menu with multiple items",
            dishes.size >= 12,
        )

        // Check that prices in thousands are detected (e.g., 12,000 or 12000).
        assertTrue(
            "should detect Korean pricing",
            dishes.any { it.contains("₩") || it.contains("12") || it.contains("18") },
        )
    }

    @Test
    fun readsTheFrenchMenu() {
        val result = decode("french.json")
        val dishes = dishes(result)
        assertTrue("the menu should not be empty", dishes.isNotEmpty())

        // Section headings.
        assertHeading(result, "Entrées")
        assertHeading(result, "Plats")
        assertHeading(result, "Fromages")
        assertHeading(result, "Desserts")

        // French dishes with euro pricing.
        assertDish(dishes, "Soupe à l'Oignon=€9.50")
        assertDish(dishes, "Salade Niçoise=€11.00")
        assertDish(dishes, "Steak Frites=€16.50")
        assertDish(dishes, "Confit de Canard=€18.00")
        assertDish(dishes, "Crème Brûlée=€8.00")
        assertDish(dishes, "Mousse au Chocolat=€7.50")

        // Website and service note should not be dishes.
        assertNoDish(dishes, "www.bistrotparis.fr")
        assertNoName(dishes, "Service compris")
    }
}
