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

    private fun decode(name: String): LocalMenuDecoder.Result = runBlocking {
        val decoder = LocalMenuDecoder(PhraseTranslator())
        decoder.trace = true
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
        assertTrue("the menu should hold the heading \"$name\", it holds $headings", name in headings)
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
}
