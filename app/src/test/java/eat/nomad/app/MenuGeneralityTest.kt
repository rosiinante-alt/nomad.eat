package eat.nomad.app

import eat.nomad.app.ai.Box
import eat.nomad.app.ai.LocalMenuDecoder
import eat.nomad.app.ai.MenuPage
import eat.nomad.app.ai.PageLine
import eat.nomad.app.ai.PageWord
import eat.nomad.app.translate.PhraseTranslator
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The decoder is asked to read menus it has never seen.
 *
 * The three captured fixtures are menus of one place each: they prove the
 * rules work, not that they are general. This suite builds menus of its own
 * — in languages the fixtures do not use, in layouts the fixtures do not
 * have — and checks that the same rules read them the same way.
 *
 * Every menu here is written from scratch: the words are ordinary words of
 * the language, the boxes are plausible, and the prices are printed the way
 * the menus of that country print them.
 */
class MenuGeneralityTest {

    // ---------------- a page of print ----------------

    /**
     * One printed line: its text, where it starts and how big it is.
     *
     * The width of the line is not given: it is the width of its words, the
     * way a recognizer sees it — a word is as wide as it is long, and the
     * words of a name stand close to each other.
     */
    private class Print(
        val text: String,
        val left: Int,
        val top: Int,
        val height: Int = 30,
    )

    /**
     * Builds a page out of printed lines.
     *
     * The lines that stand at the same height are one printed line: that is
     * how a recognizer reads them, and it is what tells a price printed in a
     * column from a price printed under a name.
     */
    private fun page(prints: List<Print>): MenuPage {
        val rows = prints.groupBy { it.top }.toSortedMap()
        val lines = rows.map { (top, row) ->
            val words = mutableListOf<PageWord>()
            for (print in row.sortedBy { it.left }) {
                // A letter is half as wide as the line it is printed in.
                val letter = (print.height * 0.5).toInt().coerceAtLeast(8)
                // Two words of a name stand a fifth of the line apart.
                val gap = (print.height * 0.2).toInt().coerceAtLeast(4)
                var x = print.left
                for (word in print.text.split(' ').filter { it.isNotBlank() }) {
                    val width = word.length * letter
                    words += PageWord(word, Box(x, top, x + width, top + print.height))
                    x += width + gap
                }
            }
            PageLine(
                words.joinToString(" ") { it.text },
                Box(
                    words.minOf { it.box.left }, top,
                    words.maxOf { it.box.right }, top + row.maxOf { it.height },
                ),
                words,
            )
        }
        return MenuPage(lines)
    }

    private fun decode(page: MenuPage): LocalMenuDecoder.Result = runBlocking {
        val decoder = LocalMenuDecoder(PhraseTranslator()).apply { loggingEnabled = false }
        decoder.decode(page)
    }.also { result ->
        println("--- ${result.menu.restaurantContext} (${result.menu.menuLanguage}) ---")
        result.menu.dishes.forEachIndexed { index, dish ->
            println("  ${dish.localName} = ${dish.priceText} [${result.kinds.getOrNull(index)}]")
        }
    }

    /** The dishes of a menu, as "name=price". */
    private fun dishes(result: LocalMenuDecoder.Result): List<String> =
        result.menu.dishes.map { "${it.localName}=${it.priceText.replace(" ", "")}" }

    private fun assertDish(dishes: List<String>, dish: String) {
        assertTrue("the menu should hold \"$dish\", it holds $dishes", dishes.contains(dish))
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

    private fun assertLanguage(result: LocalMenuDecoder.Result, language: String) {
        assertTrue(
            "the menu should be read as \"$language\", it reads \"${result.menu.menuLanguage}\"",
            result.menu.menuLanguage == language,
        )
    }

    // ---------------- a French menu, prices in a column ----------------

    /**
     * A French menu: the dish on the left, the price in a column on the
     * right, the courses printed as titles.
     */
    private fun frenchMenu(): MenuPage = page(
        listOf(
            Print("Le Bistrot de la Gare", 250, 40, 70),
            Print("Entrées", 70, 220, 44),
            Print("Soupe à l’oignon", 70, 300),
            Print("€6,50", 980, 300),
            Print("Salade de chèvre", 70, 370),
            Print("€9,00", 980, 370),
            Print("Quiche lorraine", 70, 440),
            Print("€8,50", 980, 440),
            Print("Plats", 70, 560, 44),
            Print("Steak frites", 70, 640),
            Print("€19,50", 980, 640),
            Print("Poulet rôti", 70, 710),
            Print("€16,00", 980, 710),
            Print("Desserts", 70, 830, 44),
            Print("Tarte tatin", 70, 910),
            Print("€7,00", 980, 910),
        ),
    )

    @Test
    fun readsAFrenchMenuWithItsPricesInAColumn() {
        val result = decode(frenchMenu())
        val dishes = dishes(result)

        assertTrue("the menu should not be empty", dishes.isNotEmpty())

        // The courses of a French menu are printed as titles.
        assertHeading(result, "Entrées")
        assertHeading(result, "Plats")
        assertHeading(result, "Desserts")

        // Every dish, with the price printed in the column on the right.
        assertDish(dishes, "Soupe à l’oignon=€6,50")
        assertDish(dishes, "Salade de chèvre=€9,00")
        assertDish(dishes, "Quiche lorraine=€8,50")
        assertDish(dishes, "Steak frites=€19,50")
        assertDish(dishes, "Poulet rôti=€16,00")
        assertDish(dishes, "Tarte tatin=€7,00")

        // The name of the place is printed at the top of the menu.
        assertTrue(
            "the menu should name the place, it names \"${result.menu.restaurantContext}\"",
            result.menu.restaurantContext.contains("Bistrot"),
        )

        assertLanguage(result, "fr")
    }

    @Test
    fun doesNotJoinSeparateStackedUnpricedDishes() {
        val result = decode(page(listOf(
            Print("Chez Marcel", 350, 30, 60),
            Print("glace à la fraise", 180, 180),
            Print("mousse au chocolat", 180, 215),
            Print("tarte aux abricots", 180, 250),
            Print("Poissons", 180, 340),
            Print("truite aux amandes", 180, 375),
            Print("saumon grillé", 180, 410),
            Print("filet de sole", 180, 445),
        )))

        val names = result.menu.dishes.map { it.localName }
        assertTrue("separate dishes should each have their own entry: $names", names.containsAll(listOf(
            "glace à la fraise", "mousse au chocolat", "tarte aux abricots",
            "truite aux amandes", "saumon grillé", "filet de sole",
        )))
        assertTrue("Poissons should be a heading", result.kinds[result.menu.dishes.indexOfFirst { it.localName == "Poissons" }] == "heading")
        assertTrue("fish dishes should remain selectable: $names", names.containsAll(listOf("saumon grillé", "filet de sole")))
    }

    // ---------------- a German menu, prices beside the dishes ----------------

    /**
     * A German menu: the price printed on the same line as the dish, at the
     * end of it.
     */
    private fun germanMenu(): MenuPage = page(
        listOf(
            Print("Gasthaus Zur Alten Brücke", 240, 40, 70),
            Print("Vorspeisen", 70, 210, 44),
            Print("Kartoffelsalat", 70, 290),
            Print("7,90 €", 900, 290),
            Print("Rote Bete Suppe", 70, 360),
            Print("5,50 €", 900, 360),
            Print("Hauptgerichte", 70, 470, 44),
            Print("Schnitzel mit Bratkartoffeln", 70, 550),
            Print("14,50 €", 900, 550),
            Print("Zander mit Spargel", 70, 620),
            Print("21,00 €", 900, 620),
            Print("Beilagen", 70, 730, 44),
            Print("Spätzle", 70, 810),
            Print("4,50 €", 900, 810),
        ),
    )

    @Test
    fun readsAGermanMenuWithItsPricesBesideTheDishes() {
        val result = decode(germanMenu())
        val dishes = dishes(result)

        assertTrue("the menu should not be empty", dishes.isNotEmpty())

        assertHeading(result, "Vorspeisen")
        assertHeading(result, "Hauptgerichte")
        assertHeading(result, "Beilagen")

        assertDish(dishes, "Kartoffelsalat=7,90€")
        assertDish(dishes, "Rote Bete Suppe=5,50€")
        assertDish(dishes, "Schnitzel mit Bratkartoffeln=14,50€")
        assertDish(dishes, "Zander mit Spargel=21,00€")
        assertDish(dishes, "Spätzle=4,50€")

        assertTrue(
            "the menu should name the place, it names \"${result.menu.restaurantContext}\"",
            result.menu.restaurantContext.contains("Gasthaus"),
        )

        assertLanguage(result, "de")
    }

    // ---------------- an Italian menu, prices under the dishes ----------------

    /**
     * An Italian menu: the price printed under the dish it belongs to.
     */
    private fun italianMenu(): MenuPage = page(
        listOf(
            Print("Trattoria Da Nino", 380, 40, 80),
            Print("Antipasti", 70, 210, 44),
            Print("Bruschetta al Pomodoro", 70, 300),
            Print("€6,00", 70, 345),
            Print("Carpaccio di Manzo", 70, 430),
            Print("€9,50", 70, 475),
            Print("Primi", 70, 580, 44),
            Print("Tagliatelle al Ragù", 70, 670),
            Print("€13,00", 70, 715),
            Print("Risotto ai Funghi", 70, 800),
            Print("€12,50", 70, 845),
            Print("Dolci", 70, 950, 44),
            Print("Tiramisù", 70, 1040),
            Print("€5,50", 70, 1085),
        ),
    )

    @Test
    fun readsAnItalianMenuWithItsPricesUnderTheDishes() {
        val result = decode(italianMenu())
        val dishes = dishes(result)

        assertTrue("the menu should not be empty", dishes.isNotEmpty())

        assertHeading(result, "Antipasti")
        assertHeading(result, "Primi")
        assertHeading(result, "Dolci")

        assertDish(dishes, "Bruschetta al Pomodoro=€6,00")
        assertDish(dishes, "Carpaccio di Manzo=€9,50")
        assertDish(dishes, "Tagliatelle al Ragù=€13,00")
        assertDish(dishes, "Risotto ai Funghi=€12,50")
        assertDish(dishes, "Tiramisù=€5,50")

        assertTrue(
            "the menu should name the place, it names \"${result.menu.restaurantContext}\"",
            result.menu.restaurantContext.contains("Trattoria"),
        )

        assertLanguage(result, "it")
    }

    // ---------------- an English menu in two columns ----------------

    /**
     * An English menu printed in two columns, without prices.
     */
    private fun englishMenu(): MenuPage = page(
        listOf(
            Print("THE CORNER CAFE", 330, 40, 76),
            Print("Breakfast", 70, 220, 44),
            Print("Shakshuka", 70, 300),
            Print("Smoked Salmon Bagel", 560, 300),
            Print("Full English", 70, 370),
            Print("Avocado Toast", 560, 370),
            Print("Lunch", 70, 490, 44),
            Print("Soup of the Day", 70, 570),
            Print("Grilled Cheese", 560, 570),
        ),
    )

    @Test
    fun readsAnEnglishMenuPrintedInTwoColumns() {
        val result = decode(englishMenu())
        val dishes = dishes(result)

        assertTrue("the menu should not be empty", dishes.isNotEmpty())

        assertHeading(result, "Breakfast")
        assertHeading(result, "Lunch")

        assertDish(dishes, "Shakshuka=")
        assertDish(dishes, "Smoked Salmon Bagel=")
        assertDish(dishes, "Full English=")
        assertDish(dishes, "Avocado Toast=")
        assertDish(dishes, "Soup of the Day=")
        assertDish(dishes, "Grilled Cheese=")

        // The name of the place is printed at the top of the menu.
        assertTrue(
            "the menu should name the place, it names \"${result.menu.restaurantContext}\"",
            result.menu.restaurantContext.contains("CORNER CAFE"),
        )

        assertLanguage(result, "en")
    }

    // ---------------- a Spanish menu with a translation under every dish ----------------

    /**
     * A Spanish menu that prints the English name of every dish under it.
     *
     * The translation is not part of the name of the dish: the name is the
     * Spanish line.
     */
    private fun spanishMenu(): MenuPage = page(
        listOf(
            Print("Casa del Vino", 400, 40, 80),
            Print("Para compartir", 70, 220, 44),
            Print("Patatas bravas", 70, 300),
            Print("Fried potatoes", 70, 330),
            Print("Croquetas de jamón", 70, 420),
            Print("Ham croquettes", 70, 450),
            Print("Chorizo al vino", 70, 540),
            Print("Sausage in red wine", 70, 570),
            Print("Principales", 70, 690, 44),
            Print("Lubina a la bilbaína", 70, 770),
            Print("Sea bass in sauce", 70, 800),
            Print("Arroz con verduras", 70, 890),
            Print("Rice with vegetables", 70, 920),
        ),
    )

    @Test
    fun readsTheSpanishNameOfADishAndNotItsTranslation() {
        val result = decode(spanishMenu())
        val dishes = dishes(result)

        assertTrue("the menu should not be empty", dishes.isNotEmpty())

        assertDish(dishes, "Patatas bravas=")
        assertDish(dishes, "Croquetas de jamón=")
        assertDish(dishes, "Chorizo al vino=")
        assertDish(dishes, "Lubina a la bilbaína=")
        assertDish(dishes, "Arroz con verduras=")

        // The English line printed under a dish is its translation.
        assertNoName(dishes, "Fried potatoes")
        assertNoName(dishes, "Ham croquettes")
        assertNoName(dishes, "Sausage in red wine")
        assertNoName(dishes, "Sea bass in sauce")
        assertNoName(dishes, "Rice with vegetables")

        assertLanguage(result, "es")
    }

    // ---------------- a Portuguese menu ----------------

    /**
     * A Portuguese menu: the dishes on the left, the prices in a column.
     */
    private fun portugueseMenu(): MenuPage = page(
        listOf(
            Print("Casa do Mar", 380, 40, 76),
            Print("Entradas", 70, 210, 44),
            Print("Bacalhau à Brás", 70, 290),
            Print("€12,50", 900, 290),
            Print("Sopa de legumes", 70, 360),
            Print("€4,00", 900, 360),
            Print("Pratos", 70, 470, 44),
            Print("Frango assado", 70, 550),
            Print("€11,00", 900, 550),
            Print("Bife à cavaco", 70, 620),
            Print("€18,00", 900, 620),
        ),
    )

    @Test
    fun readsAPortugueseMenu() {
        val result = decode(portugueseMenu())
        val dishes = dishes(result)

        assertTrue("the menu should not be empty", dishes.isNotEmpty())

        assertHeading(result, "Entradas")
        assertHeading(result, "Pratos")

        assertDish(dishes, "Bacalhau à Brás=€12,50")
        assertDish(dishes, "Sopa de legumes=€4,00")
        assertDish(dishes, "Frango assado=€11,00")
        assertDish(dishes, "Bife à cavaco=€18,00")

        assertLanguage(result, "pt")
    }

    // ---------------- a dish printed on two lines ----------------

    /**
     * A French menu that prints the name of a dish on two lines: the two
     * lines are one dish.
     */
    private fun twoLineMenu(): MenuPage = page(
        listOf(
            Print("Chez Marcel", 400, 40, 70),
            Print("Plats", 70, 220, 44),
            Print("Steak frites", 70, 300),
            Print("€19,50", 980, 300),
            Print("sauce béarnaise", 70, 330),
            Print("Poulet rôti", 70, 400),
            Print("€16,00", 980, 400),
        ),
    )

    @Test
    fun readsADishThatIsPrintedOnTwoLinesAsOneDish() {
        val result = decode(twoLineMenu())
        val dishes = dishes(result)

        assertDish(dishes, "Steak frites sauce béarnaise=€19,50")
        assertDish(dishes, "Poulet rôti=€16,00")
    }

    // ---------------- a menu that keeps a dish of another language ----------------

    /**
     * A Spanish menu that prints one dish in French: a dish, not a
     * translation. It stays on the menu.
     */
    private fun mixedLanguageMenu(): MenuPage = page(
        listOf(
            Print("La Taberna del Puerto", 340, 40, 80),
            Print("Principales", 70, 220, 44),
            Print("Paella de gambas", 70, 300),
            Print("Tierra de nadie", 70, 370),
            Print("Sopa de ajo", 70, 440),
        ),
    )

    @Test
    fun keepsTheDishThatIsWrittenInAnotherLanguage() {
        val result = decode(mixedLanguageMenu())
        val dishes = dishes(result)

        assertDish(dishes, "Paella de gambas=")
        assertDish(dishes, "Tierra de nadie=")
        assertDish(dishes, "Sopa de ajo=")
    }
}
