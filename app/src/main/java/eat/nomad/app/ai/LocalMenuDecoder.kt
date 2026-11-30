package eat.nomad.app.ai

import eat.nomad.app.ai.Box
import eat.nomad.app.ai.MenuPage
import eat.nomad.app.ai.PageLine
import eat.nomad.app.ai.PageWord
import eat.nomad.app.translate.DishNameTranslator
import eat.nomad.app.translate.PhraseTranslator
import eat.nomad.app.translate.TranslationQuality
import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Offline decoder: ML Kit OCR words -> the very same DecodedMenu the AI returns.
 *
 * This is the fallback the app takes when the Firebase AI backend cannot answer
 * (App Check token not registered yet, airplane mode, model still downloading).
 * It never invents dishes: every entry is a word that was really printed on the
 * menu, the price is the price printed in the same column, and the pill box is
 * that word's own OCR box — so the overlay lands exactly on the printed text.
 *
 * This decoder is the primary scan path and requires no network connection.
 */
class LocalMenuDecoder(private val translator: PhraseTranslator) {

    /**
     * The decoded menu plus, for every dish, the OCR line it came from — the
     * offline path knows exactly which line printed which dish, so the overlay
     * box is that line, not a fuzzy re-match of the name — and whether the
     * line is a dish to order or a section title to translate in place.
     */
    data class Result(
        val menu: DecodedMenu,
        val lineIndex: List<Int>,
        val kinds: List<String>,
        /** False when the menu kept its printed names: the pair was not on the phone. */
        val translated: Boolean = true,
    )

    /** How far a word stacked under another may sit from it, in pixels. */
    private var stackGap = 46

    /** How far a dish name may sit above its price, in pixels. */
    private var priceGap = 46

    /** The height of the body text: a line printed bigger is a heading. */
    private var bodyHeight = 24

    /** The language the menu is written in. */
    private var lang = "en"

    /** Prints what the decoder reads, step by step. */
    var trace = false

    /** Android logs are useful in scans; tests can turn them off on the host JVM. */
    var loggingEnabled = true

    private fun log(priority: Int, message: String) {
        if (!loggingEnabled) return
        runCatching {
            when (priority) {
                android.util.Log.ERROR -> android.util.Log.e("LocalMenuDecoder", message)
                android.util.Log.WARN -> android.util.Log.w("LocalMenuDecoder", message)
                else -> android.util.Log.d("LocalMenuDecoder", message)
            }
        }
    }

    suspend fun decode(page: MenuPage): Result {
        // The geometry of the page comes first: the language of the menu is
        // read from the lines that stand on their own, and how close two
        // lines have to stand to be read as one is a share of the page.
        val pageHeight = page.height
        // ML Kit may return separate column text blocks in a non-reading order.
        // All downstream clustering expects stable top-to-bottom, left-to-right
        // line indices, and those same indices anchor the rendered overlay.
        val orderedLines = page.lines.sortedWith(
            compareBy<PageLine> { it.box.top }.thenBy { it.box.left },
        )
        val heights = orderedLines.flatMap { it.words }.map { it.box.height() }.sorted()
        bodyHeight = if (heights.isEmpty()) 24 else heights[heights.size / 2]
        // Stack gap: use body text height as the floor so adjacent dishes separated
        // by a small gutter are never merged into one pill on low-res scans.
        stackGap = (pageHeight * STACK_GAP_RATIO).toInt().coerceAtLeast((bodyHeight * 0.65f).toInt())
        priceGap = (pageHeight * PRICE_GAP_RATIO).toInt().coerceAtLeast(bodyHeight * 2)
        val lang = detectLanguage(page.copy(lines = orderedLines))
        this.lang = lang
        log(android.util.Log.INFO, "stage=decode-input ms=${System.currentTimeMillis()} lines=${orderedLines.size} lang=$lang")
        val entries = try {
            readEntries(orderedLines, lang)
        } catch (e: Exception) {
            runCatching { log(android.util.Log.ERROR, "readEntries crashed: ${e.message}") }
            throw e
        }
            log(android.util.Log.DEBUG, "readEntries returned ${entries.size} entries")
        log(android.util.Log.INFO, "stage=readEntries ms=${System.currentTimeMillis()} entries=${entries.size}")
        if (entries.isEmpty()) {
            log(android.util.Log.WARN, "No entries found - returning empty menu")
            return Result(
                DecodedMenu(menuLanguage = lang, restaurantContext = "", dishes = emptyList(), sections = emptyList()),
                emptyList(),
                emptyList(),
            )
        }

        // The printed title names the place; the dish list starts below it.
        val (title, titleLines) = titleBlock(entries, pageHeight)
        log(android.util.Log.DEBUG, "titleBlock: title='$title', titleLines=${titleLines.size}")
        val dishLines = entries.withIndex()
            .filter { it.index !in titleLines && it.value.name.isNotEmpty() }
            .map { it.value }
        val outputLines = dishLines
            .distinctBy { Triple(it.name, it.price, it.kind) }
            .sortedBy { it.line }
        log(android.util.Log.DEBUG, "dishLines: ${dishLines.size} dishes after filtering")

        if (dishLines.isEmpty()) {
            log(android.util.Log.WARN, "No dish lines found after title filtering")
        } else {
            dishLines.take(5).forEach {
                log(android.util.Log.DEBUG, "  dish: name='${it.name}' price='${it.price}' kind=${it.kind}")
            }
        }

        // Every printed name, headings included: "Entrée" is a word the
        // traveller needs in English ("Starters") exactly as much as a dish
        // name is, and both go through the same model.
        val names = outputLines.map { it.name }.distinct()
        // Translate with the model that is on the phone. A pair that is
        // missing is fetched now instead of never: before this, a Spanish,
        // French, German or Chinese menu showed the printed name in the
        // English box for the whole life of the app, which reads as "no
        // translation at all". The fetch is bounded (TRANSLATION_BUDGET_MS)
        // so a slow connection cannot hold the scan screen; whatever is
        // still downloading arrives in the background for the next menu.
        val translatedNames = try {
            if (!translator.supported(lang)) {
                log(android.util.Log.WARN, "no translation model exists for lang=$lang")
                null
            } else {
                translator.translateAllIfReady(names, lang, "en")
                    ?: translator.translateAllWithin(names, lang, "en", TRANSLATION_BUDGET_MS)
                        .also {
                            log(
                                android.util.Log.INFO,
                                "translation pack $lang→en fetched in-scan ready=${it != null}",
                            )
                        }
            }
        } catch (e: Exception) {
            log(android.util.Log.WARN, "translateAll failed: ${e.message}")
            null
        }
        // A Chinese dish name is not a sentence: the phrase model reads 油炸花生米
        // as "fried flowers". The vocabulary assembles these names from the
        // words they are printed from, and knows the idiomatic English of the
        // common dishes; the model is asked only for what is left.
        val composed = names.map { name ->
            runCatching { DishNameTranslator.translate(name, lang) }
                .onFailure { log(android.util.Log.WARN, "dish vocabulary failed: ${it.message}") }
                .getOrNull()
        }
        // An answer is only shown when it is a translation: different from
        // the printed name and written in the target language's letters. An
        // echo goes to the English column only when the rest of the menu
        // proves the model is translating — "Paella" really is "Paella".
        val answers = names.mapIndexed { index, name ->
            composed[index]?.let { return@mapIndexed it }
            val answer = translatedNames?.getOrNull(index) ?: return@mapIndexed null
            // On a Chinese menu the phrase model invents food when it does
            // not know the name ("Can be thin" for 可龙生細, a pinyin line
            // for a heading the camera mangled). Only a name the dish
            // vocabulary can partly read is worth the model's answer.
            if (!DishNameTranslator.recognizes(name, lang)) return@mapIndexed null
            answer.takeIf { TranslationQuality.isTranslation(name, it) }
        }
        val modelWorks = answers.any { it != null }
        val english = names.mapIndexed { index, name ->
            val answer = translatedNames?.getOrNull(index)
            when {
                composed[index] != null -> composed[index]!!
                answers[index] != null -> answers[index]!!
                // The model is demonstrably translating this menu, so a word
                // that comes back unchanged is a word both languages share.
                modelWorks && answer != null && TranslationQuality.isEcho(name, answer) -> answer
                // Nothing usable: the printed name stands, and the scan says so.
                else -> name
            }
        }.let { names.zip(it).toMap() }
        val translateNow = translatedNames != null
        log(
            android.util.Log.INFO,
            "stage=translation names=${names.size} lang=$lang composed=${composed.count { it != null }} " +
                "usable=${answers.count { it != null }} ready=$translateNow",
        )

        val kinds = outputLines.map { it.kind }
        val dishes = outputLines.map { entry ->
            DecodedDish(
                localName = entry.name,
                englishName = english[entry.name] ?: entry.name,
                romanized = if (isLatin(lang)) entry.name else "",
                description = "",
                ingredients = emptyList(),
                allergens = emptyList(),
                spiceLevel = "mild",
                dietaryTags = emptyList(),
                priceText = entry.price,
                priceValue = priceNumber(entry.price),
                variants = emptyList(),
                // OCR words are evidence, not guesses: high enough to order, low enough to be honest.
                confidence = 0.75,
            )
        }

        return Result(
            menu = DecodedMenu(
                menuLanguage = lang,
                restaurantContext = title,
                dishes = dishes,
                sections = emptyList(),
            ),
            lineIndex = outputLines.map { it.line },
            kinds = kinds,
            translated = translateNow,
        )
    }

    // ---------------- layout ----------------

    /**
     * One printed word, with what could be read from it.
     *
     * Menus print the dish in one column and the price in another, so every
     * word keeps its own box: that is what says which price belongs to which
     * dish.
     */
    private data class Token(
        val id: Int,
        val text: String,
        val box: Box,
        val line: Int,
        /** The price printed in this word, if any. */
        val price: String?,
        /** Where the price sits inside the word. */
        val priceBox: Box,
        /** The word's text without the price. */
        val rest: String,
        /** A crumb of the OCR: it is printed, but it is not part of a name. */
        val noise: Boolean = false,
    ) {
        val isPriceOnly: Boolean get() = price != null && rest.isEmpty()
        val isName: Boolean get() = price == null && !noise
    }

    /** A word that can be part of a dish name. */
    private fun Token.isWord(): Boolean = price == null && !noise && !isGarbage(text)

    /**
     * One printed entry: the dish name, the price printed with it, what it is,
     * and the OCR line the name was read from (the pill's anchor).
     */
    private class Entry(
        var name: String,
        var price: String,
        val kind: String,
        val line: Int,
        val top: Int,
        /** How big the words of the entry are printed. */
        var height: Int = 0,
    )

    /** Reads every word of the photo and works out what each one is. */
    private fun readEntries(lines: List<PageLine>, lang: String): List<Entry> {
        log(android.util.Log.DEBUG, "readEntries: START with ${lines.size} lines")
        val startMs = System.currentTimeMillis()

        val tokens = tokens(lines, lang)
        log(android.util.Log.INFO, "stage=tokens ms=${System.currentTimeMillis() - startMs} tokens=${tokens.size}")
        if (tokens.isEmpty()) return emptyList()

        val tokensByType = tokens.groupingBy { 
            when {
                it.isPriceOnly -> "priceOnly"
                it.noise -> "noise"
                it.price != null -> "priced"
                else -> "unpriced"
            }
        }.eachCount()
        log(android.util.Log.DEBUG, "readEntries: grouped tokens by type in ${System.currentTimeMillis() - startMs}ms: $tokensByType")

        val used = HashSet<Int>()
        val entries = mutableListOf<Entry>()

        // --- printed notes are not dishes: take them out of the way first ---
        for (row in clusterRows(tokens.filter { it.price == null })) {
            // The words of a printed note ("Free bigger rice and refills")
            // are not a dish: only those words go.
            val noteBefore = used.size
            noteWords(row).forEach { used += it }
            val noteAfter = used.size
            if (noteAfter > noteBefore) {
                log(android.util.Log.DEBUG, "  removed ${noteAfter - noteBefore} note words")
            }
        }
        log(android.util.Log.DEBUG, "  after note removal: used=${used.size} tokens")

        // --- priced entries: a price finds the name printed above it ---
        var pricedBefore = entries.size
        for (row in clusterRows(tokens.filter { it.isPriceOnly })) {
            // The price printed with the tax ("¥178 ¥195 inc.tax") is the
            // same dish ten percent dearer: it is not a dish of its own.
            val prices = row.sortedBy { it.priceBox.left }.filter { !isTaxDuplicate(it, row) }
            val groups = assignNames(prices, tokens, used)
            if (trace) {
                println("price row y=${row.minOfOrNull { it.box.top }}")
                for (price in prices) {
                    val g = groups[price.id].orEmpty()
                    println("   price ${price.price} @${price.priceBox.left}-${price.priceBox.right} <- ${g.joinToString(" ") { it.text }}")
                    g.forEach { println("        ${it.text} [${it.box.left},${it.box.top},${it.box.right},${it.box.bottom}]") }
                }
            }
            for (price in prices) {
                val group = groups[price.id].orEmpty()
                if (group.isEmpty()) continue
                val cleaned = clean(textOf(group))
                val name = cleanGroup(cleaned) ?: continue
                if (isSectionTitle(name)) {
                    // This price is aligned with a heading above the actual
                    // dish row. Leave it available for the next line's name.
                    val headingName = name
                    val heading = Entry(headingName, "", "heading", group.first().line, group.first().box.top,
                        group.maxOfOrNull { it.box.height() } ?: 16)
                    val existingHeading = entries.indexOfFirst { it.kind == "heading" && it.name == heading.name }
                    if (existingHeading >= 0) entries.removeAt(existingHeading)
                    entries += heading
                    val nextLine = tokens.filter { token ->
                        token.price == null && token.id !in used && token.line != heading.line &&
                            token.box.top >= heading.top && !token.noise
                    }.groupBy { it.line }.values
                        .minByOrNull { line -> line.minOf { it.box.top } }
                        .orEmpty()
                    val dishName = cleanGroup(clean(nextLine.sortedBy { it.box.left }.joinToString(" ") { it.text }))
                    if (dishName != null && plausibleName(dishName) && !isSectionTitle(dishName)) {
                        nextLine.forEach { used += it.id }
                        entries += Entry(dishName, price.price.orEmpty(), "dish", nextLine.first().line,
                            nextLine.minOf { it.box.top }, nextLine.maxOf { it.box.height() })
                    }
                    continue
                }
                if (!plausibleName(name)) {
                    log(android.util.Log.DEBUG, "  REJECTED priced: plausibleName failed on '$name'")
                    continue
                }
                if (name.lowercase() in NOISE) {
                    log(android.util.Log.DEBUG, "  REJECTED priced: name in NOISE '$name'")
                    continue
                }
                // Keep section labels even when OCR groups them beside a price.
                group.forEach { used += it.id }
                val kind = "dish"
                entries += Entry(
                    name, price.price.orEmpty(), kind, group.first().line, group.first().box.top,
                    group.maxOfOrNull { it.box.height() } ?: 16,
                )
                log(android.util.Log.DEBUG, "  ACCEPTED priced: '$name' price='${price.price}'")
            }
        }

        // Many Chinese menus print a dish and its price on the same baseline,
        // with generous horizontal spacing between the name and price. The
        // sideWords heuristic is designed for nearby labels and can miss these
        // rows. When script detection identifies a CJK menu, pair each price
        // with the closest unused same-row name to its left, constrained by
        // the midpoint to adjacent prices.
        if (lang in setOf("zh", "ja", "ko")) {
            val cjkPrices = tokens.filter { it.isPriceOnly }
            for (row in clusterRows(cjkPrices)) {
                val prices = row.sortedBy { it.priceBox.left }
                for ((priceIndex, price) in prices.withIndex()) {
                    if (entries.any { it.price == price.price && it.top == price.box.top }) continue
                    val leftBound = if (priceIndex == 0) Int.MIN_VALUE else midpoint(prices[priceIndex - 1], price)
                    val rightBound = if (priceIndex == prices.lastIndex) Int.MAX_VALUE else midpoint(price, prices[priceIndex + 1])
                    val candidates = tokens.filter { name ->
                        name.price == null && name.id !in used && !name.noise &&
                            name.box.centerX() in leftBound until rightBound &&
                            verticalOverlap(name.box, price.priceBox) >= 0.3 * min(name.box.height(), price.priceBox.height()) &&
                            name.box.right <= price.priceBox.left
                    }
                    val group = candidates.groupBy { it.line }.values
                        .maxByOrNull { line -> line.sumOf { it.box.width() } }
                        .orEmpty().sortedBy { it.box.left }
                    val name = cleanGroup(clean(textOf(group))) ?: continue
                    if (!plausibleName(name) || name.lowercase() in NOISE) continue
                    if (isSectionTitle(name)) {
                        val heading = textOf(group)
                        entries += Entry(heading, "", "heading", group.first().line, group.first().box.top,
                            group.maxOfOrNull { it.box.height() } ?: 16)
                        group.forEach { used += it.id }
                        continue
                    }
                    group.forEach { used += it.id }
                    val kind = if (isSectionTitle(name)) "heading" else "dish"
                    entries += Entry(name, if (kind == "heading") "" else price.price.orEmpty(), kind, group.first().line, group.first().box.top,
                        group.maxOfOrNull { it.box.height() } ?: 16)
                    log(android.util.Log.DEBUG, "  CJK row match: '$name' price='${price.price}'")
                }
            }
        }
        log(android.util.Log.DEBUG, "  priced entries: added ${entries.size - pricedBefore} dishes")

        // --- unpriced entries: names and section titles ---
        val free = tokens.filter { it.price == null && it.id !in used }
        log(android.util.Log.DEBUG, "  unpriced: ${free.size} tokens available")
        var unpricedBefore = entries.size
        val groups = nameGroups(free)
        log(android.util.Log.DEBUG, "  nameGroups: ${groups.size} groups from $${free.size} free tokens")
        for ((gi, group) in groups.withIndex()) {
            // The crumbs of the OCR are printed on the page, but they are
            // not part of what it says.
            var words = group.filter { it.isWord() }
            if (words.isEmpty()) {
                log(android.util.Log.DEBUG, "    group[$gi]: no words after isWord() filter")
                continue
            }
            // A group that mixes the size of the type: the big words are the
            // title of the menu, the small ones are the note printed around
            // it.
            val biggest = words.maxOfOrNull { it.box.height() } ?: 16
            val middle = words.map { it.box.height() }.sorted()[words.size / 2]
            if (biggest >= middle * MIXED_TYPE) {
                words = words.filter { it.box.height() >= biggest * TITLE_TYPE }
                if (words.isEmpty()) {
                    log(android.util.Log.DEBUG, "    group[$gi]: no words after MIXED_TYPE filter")
                    continue
                }
            }
            val raw = clean(textOf(words))
            if (trace) {
                println("free group: $raw")
                words.forEach { println("      ${it.text} [${it.box.left},${it.box.top},${it.box.right},${it.box.bottom}] h=${it.box.height()}") }
            }
            // The address of the site the menu was printed with is not a
            // dish.
            if (WEB_ADDRESS.containsMatchIn(raw)) {
                log(android.util.Log.DEBUG, "    group[$gi]: rejected WEB_ADDRESS match '$raw'")
                continue
            }
            // One-word section labels may be positioned beside a priced row
            // and accidentally consumed by its name matcher. Keep an explicit
            // heading candidate even when it has already been claimed there.
            val name = cleanGroup(raw) ?: run {
                log(android.util.Log.DEBUG, "    group[$gi]: cleanGroup returned null for '$raw'")
                null as String?
            }
            if (name == null) continue
            if (!plausibleName(name)) {
                log(android.util.Log.DEBUG, "    group[$gi]: rejected plausibleName failed on '$name'")
                continue
            }
            if (name.lowercase() in NOISE) {
                log(android.util.Log.DEBUG, "    group[$gi]: rejected name in NOISE '$name'")
                continue
            }
            val kind = if (isSectionTitle(name) || isDisplay(words) ||
                (words.any { it.text.lowercase() in LATIN_SECTIONS } && name.split(' ').size <= 3)
            ) "heading" else "dish"
            entries += Entry(
                name, "", kind, words.first().line, words.first().box.top,
                words.maxOfOrNull { it.box.height() } ?: 16,
            )
            log(android.util.Log.DEBUG, "    group[$gi]: ACCEPTED '$name' kind=$kind")
        }
        log(android.util.Log.DEBUG, "  unpriced entries: added ${entries.size - unpricedBefore} items")

        return entries.sortedBy { it.line }
    }

    /**
     * Is this price the same dish with the tax on it?
     *
     * A menu prints "¥178" and, right next to it, "¥195 inc.tax": the second
     * number is the first one with ten percent tax. It is not a dish.
     */
    private fun isTaxDuplicate(price: Token, row: List<Token>): Boolean {
        val value = priceNumber(price.price ?: return false)
        if (value <= 0) return false
        for (other in row) {
            if (other.id == price.id) continue
            val otherValue = priceNumber(other.price ?: continue)
            if (otherValue <= 0) continue
            if (abs(otherValue * 1.1 - value) <= max(0.5, otherValue * 0.005)) return true
        }
        return false
    }

    /**
     * The currency this menu prints its prices in.
     *
     * The prices of one menu are all printed in the same currency: the one
     * that is printed most often is the one of the menu.
     */
    private fun pageSymbol(tokens: List<Token>): String {
        val counts = HashMap<String, Int>()
        for (token in tokens) {
            val price = token.price ?: continue
            // The sign is printed before the number ("€6,50") or after it
            // ("7,90 €"): both are the sign of the same price.
            val head = price.takeWhile { !it.isDigit() && it != '.' && it != ',' }
            val tail = price.takeLastWhile { !it.isDigit() && it != '.' && it != ',' }
            val symbol = if (head.isNotEmpty()) head else tail
            if (symbol.isEmpty()) continue
            counts[symbol] = (counts[symbol] ?: 0) + 1
        }
        return counts.maxByOrNull { it.value }?.key ?: ""
    }

    /**
     * The letters the OCR prints instead of a currency sign.
     *
     * A euro sign is read as an "E" or a "C" now and then, a dollar sign as
     * an "S". The sign the menu is printed in is the one that is printed most
     * often; the letters are read as that sign.
     */
    private fun symbolVariants(symbol: String): Set<String> = when (symbol) {
        "€" -> setOf("€", "E", "e", "C", "c")
        "$" -> setOf("$", "S", "s")
        "£" -> setOf("£", "L")
        "¥" -> setOf("¥", "Y", "y")
        else -> setOf(symbol)
    }

    /**
     * "4120" — the OCR read the yen sign of "¥120" as a four.
     *
     * Only for the small add-on prices: a menu prints those without a comma
     * and the yen sign of an add-on is easily read as a four.
     */
    private fun fixLeadingFour(digits: String): String =
        if (digits.length == 4 && digits[0] == '4') digits.substring(1) else digits

    /** Every recognized word, with the price split out of it. */
    private fun tokens(lines: List<PageLine>, lang: String): List<Token> {
        val out = mutableListOf<Token>()
        lines.forEachIndexed { index, line ->
            val words = line.words.filter { it.text.isNotBlank() && it.box.width() > 0 && it.box.height() > 0 }
            if (words.isEmpty()) {
                val text = line.text.trim()
                if (text.isNotEmpty()) out += token(text, line.box, index, out.size)
                return@forEachIndexed
            }
            words.forEach { out += token(it.text.trim(), it.box, index, out.size) }
        }
        // The gloss of a dish is printed in another language than the menu:
        // it describes the dish, it is not the name of it.
        val gloss = glossLines(lines, lang)
        if (gloss.isNotEmpty()) {
            out.removeAll { it.price == null && it.line in gloss }
        }
        // A word printed in a CJK script the menu does not use is a gloss, a
        // note or a misread — never the name of a dish printed in the menu's
        // language. One kana glyph misread on a Chinese page used to bring a
        // whole garbage "Japanese" line into the English column.
        //
        // Latin words on the same line are kept: Korean menus print the
        // English name beside the printed one, and that line is useful. A
        // line written only in Latin letters is a different case: it is the
        // English gloss of the dish above it, not a dish of its own.
        if (lang in CJK_LANGUAGES) {
            val own = ScriptCensus.unitsOf(lang)
            val ownWords = out.count { token ->
                token.price == null && ScriptCensus.unitOf(token.text)?.let { it in own } == true
            }
            // Filter only a page whose own script really is the page: a
            // census misread must not empty the menu.
            if (ownWords >= MIN_OWN_WORDS) {
                out.removeAll { token ->
                    token.price == null &&
                        ScriptCensus.unitOf(token.text)
                            ?.let { it in FOREIGN_CJK_UNITS && it !in own } == true
                }
                val latinLines = out.filter { it.price == null }.groupBy { it.line }
                    .filterValues { words ->
                        words.isNotEmpty() && words.all { word ->
                            ScriptCensus.unitOf(word.text)?.let { it == "latin" } != false
                        }
                    }
                    .keys
                out.removeAll { it.price == null && it.line in latinLines }
            }
        }
        // The currency this menu prints its prices in.
        val symbol = pageSymbol(out)

        // A price printed with a plus sign ("+¥100") is the price of an
        // extra: it is a price all the same.
        for (token in out.filter { it.price == null && ADDON_PRICE.matches(it.text.trim()) }) {
            val at = out.indexOf(token)
            val digits = token.text.trim().removePrefix("+")
            out[at] = Token(
                token.id, token.text, token.box, token.line,
                symbol + fixLeadingFour(digits), token.box, "",
            )
        }

        // The OCR prints the currency sign as a letter now and then ("E7.00").
        val variants = symbolVariants(symbol)
        for (token in out.filter { it.price == null }) {
            val match = LEADING_LETTER_PRICE.matchEntire(token.text.trim()) ?: continue
            val letter = match.groupValues[1]
            if (letter !in variants) continue
            val at = out.indexOf(token)
            out[at] = Token(
                token.id, token.text, token.box, token.line,
                symbol + match.groupValues[2], token.box, "",
            )
        }

        // "€11 00" — the OCR split the price at the decimal point.
        val merged = HashMap<Int, Token>()
        val mergedAway = HashSet<Int>()
        for (line in out.groupBy { it.line }.values) {
            val ordered = line.sortedBy { it.box.left }
            for (index in 0 until ordered.size - 1) {
                val first = ordered[index]
                val second = ordered[index + 1]
                if (first.price == null || second.price != null) continue
                if (first.id in mergedAway || second.id in mergedAway) continue
                val price = first.price ?: continue
                if (price.contains('.') || price.contains(',')) continue
                val digits = second.text.trim()
                if (!DECIMAL_PART.matches(digits)) continue
                // The two halves of one price are printed against each other.
                if (second.box.left - first.box.right > 3) continue
                mergedAway += second.id
                merged[first.id] = Token(
                    first.id, first.text + " " + digits,
                    Box(first.box.left, first.box.top, second.box.right, second.box.bottom),
                    first.line, price + "." + digits,
                    Box(first.box.left, first.box.top, second.box.right, second.box.bottom), "",
                )
            }
        }
        if (merged.isNotEmpty()) {
            for ((index, token) in out.withIndex()) {
                merged[token.id]?.let { out[index] = it }
            }
            out.removeAll { it.id in mergedAway }
        }

        // "7,90" and "€" printed apart: the price is the two of them.
        val signed = HashMap<Int, Token>()
        val signedAway = HashSet<Int>()
        for (line in out.groupBy { it.line }.values) {
            val ordered = line.sortedBy { it.box.left }
            for (index in 0 until ordered.size - 1) {
                val first = ordered[index]
                val second = ordered[index + 1]
                if (first.price != null || second.price != null) continue
                if (first.id in signedAway || second.id in signedAway) continue
                // The sign stands right next to the number it belongs to.
                if (second.box.left - first.box.right > PRICE_SIGN_GAP) continue
                val head = first.text.trim()
                val tail = second.text.trim()
                // The sign before the number ("€ 6,50") always belongs to it.
                // The sign after the number ("7,90 €") belongs to it when the
                // number is a price and not a quantity.
                val together = (CURRENCY_SIGN.matches(head) && PRICE_NUMBER.matches(tail)) ||
                    (CURRENCY_SIGN.matches(tail) && DECIMAL_PRICE.matches(head))
                if (!together) continue
                signedAway += second.id
                signed[first.id] = Token(
                    first.id, "$head $tail",
                    Box(first.box.left, first.box.top, second.box.right, second.box.bottom),
                    first.line, normalizePrice("$head $tail"),
                    Box(first.box.left, first.box.top, second.box.right, second.box.bottom), "",
                )
            }
        }
        if (signed.isNotEmpty()) {
            for ((index, token) in out.withIndex()) {
                signed[token.id]?.let { out[index] = it }
            }
            out.removeAll { it.id in signedAway }
        }

        // A price printed without its currency sign ("128" under a row of
        // prices): the row it stands in is a row of prices, so it is one too.
        val priceRows = clusterRows(out.filter { it.price != null })
        for (token in out.filter { it.price == null && BARE_PRICE.matches(it.text.trim()) }) {
            val band = priceRows.firstOrNull { row ->
                val box = union(row) ?: return@firstOrNull false
                verticalOverlap(box, token.box) >= 0.5 * min(box.height(), token.box.height())
            } ?: continue
            if (band.isEmpty()) continue
            val at = out.indexOf(token)
            out[at] = Token(
                token.id, token.text, token.box, token.line,
                symbol + token.text.trim(), token.box, "",
            )
        }

        if (priceRows.isEmpty() && symbol.isEmpty()) {
            // A menu can be printed with bare numbers and no currency sign at
            // all (Arabic and Urdu menus often are). The prices are then the
            // numbers that line up in a column, one per dish.
            promoteBarePriceColumns(out, symbol)
        }

        // A word printed under a word that is not a dish ("time") is part of
        // that word, not a dish of its own.
        val inherited = HashSet<Int>()
        for (word in out) {
            if (word.price != null) continue
            if (clean(word.rest).lowercase() !in BADGE_WORDS) continue
            for (other in out) {
                if (other.id == word.id || other.price != null) continue
                if (verticalDistance(word.box, other.box) > stackGap) continue
                // Only the words printed *under* the badge belong to it. A
                // price's tax note sits under the name, not over it.
                if (other.box.top < word.box.top - 2) continue
                val narrower = min(word.box.width(), other.box.width())
                if (narrower <= 0) continue
                if (horizontalOverlap(word.box, other.box) < narrower * 0.5) continue
                if (trace) println("   INHERIT ${other.text} <- badge ${word.text} ${word.box}")
                inherited += other.id
            }
        }
        if (trace) {
            out.filter { it.id in inherited }.forEach { println("   DROP inherited: ${it.text} ${it.box}") }
            out.filter { it.price == null && isNoiseToken(it.rest) }.forEach { println("   DROP noise: ${it.text} ${it.box}") }
        }
        // The crumbs stay on the page: a crumb printed between two words of
        // one name does not split that name.
        return out.map { token ->
            if (token.price != null) token
            else if (token.id in inherited || isNoiseToken(token.rest)) token.copy(noise = true)
            else token
        }
    }

    /** Words that are never part of a dish name: tax notes, stray digits, stamps. */
    private fun isNoiseToken(text: String): Boolean {
        val t = clean(text).lowercase()
        if (t.isEmpty()) return true
        if (t == "&") return false                       // the word joining two dishes
        if (!t.any { it.isLetter() }) return true
        if (t.contains("inc") && t.contains("tax")) return true
        if (t.contains("inc")) return true                       // "inc.tax", "inc"
        if (t.contains("tax")) return true                       // "(v635 inc.tax)"
        // Digits in a name are a misread price or a tax note.
        if (t.any { it.isDigit() }) return true
        // OCR crumbs left by a broken line ("nc", "v", "ne").
        // For CJK languages, short tokens are valid dish names, not crumbs.
        if (t.length <= 2 && t.all { it.isLetter() } && t !in SHORT_WORDS && t !in funcWords()) return false
        return false
    }

    /** The short words of the language the menu is written in. */
    private fun funcWords(): Set<String> = FUNC_WORDS[lang] ?: emptySet()

    /** A one-letter word of the language the menu is written in. */
    private fun isShortWord(word: String): Boolean =
        lang != "en" && word.lowercase() in funcWords()

    /**
     * The prices one printed word holds.
     *
     * A menu often prints several prices in one line ("¥138 ¥128 ¥168"), and
     * the OCR keeps them in one word: each price is found on its own.
     */
    private fun priceMatches(text: String): List<MatchResult> {
        val out = mutableListOf<MatchResult>()
        for (match in PRICE_ANY.findAll(text)) {
            // A price in brackets is the price with tax, not the price of a dish.
            val before = text.substring(0, match.range.first)
            if (before.count { it == '(' } > before.count { it == ')' }) break
            out += match
            // The tax note behind a price ("¥178 ¥195 inc.tax") is not a price.
            val after = text.substring(match.range.last + 1)
            if (after.contains("tax", true) || after.contains("inc", true)) break
        }
        return out
    }

    /** Splits one word into the prices it prints and the text around them. */
    private fun token(raw: String, box: Box, line: Int, id: Int): List<Token> {
        val text = raw.trim()
        val matches = priceMatches(text)
        if (matches.isEmpty()) {
            return listOf(Token(id, text, box, line, null, Box(0, 0, 0, 0), text))
        }
        val out = mutableListOf<Token>()
        var cursor = 0
        for ((index, match) in matches.withIndex()) {
            val before = text.substring(cursor, match.range.first)
            // Text printed with the price is a name, unless it is a size marker.
            if (before.isNotBlank() && !markerOnly(before.trim())) {
                val name = clean(stripHours(before))
                if (name.isNotEmpty() && !name.contains('(')) {
                    out += Token(
                        id + out.size, name, slice(box, text, cursor, match.range.first),
                        line, null, Box(0, 0, 0, 0), name,
                    )
                }
            }
            val price = normalizePrice(match.value)
            val pbox = slice(box, text, match.range.first, match.range.last + 1)
            out += Token(id + out.size, text, box, line, price, pbox, "")
            cursor = match.range.last + 1
            if (index + 1 < matches.size) {
                val between = text.substring(cursor, matches[index + 1].range.first)
                if (between.isNotBlank() && !markerOnly(between.trim())) {
                    val name = clean(stripHours(between))
                    if (name.isNotEmpty() && !name.contains('(')) {
                        out += Token(
                            id + out.size, name, slice(box, text, cursor, matches[index + 1].range.first),
                            line, null, Box(0, 0, 0, 0), name,
                        )
                    }
                }
            }
        }
        return out
    }

    /** The pixel position of a piece of text inside its word. */
    private fun slice(box: Box, text: String, start: Int, end: Int): Box {
        val n = text.length.coerceAtLeast(1)
        val left = box.left + box.width() * start / n
        val right = box.left + box.width() * end / n
        return Box(left, box.top, right.coerceAtLeast(left + 1), box.bottom)
    }

    /**
     * Numbers that line up in a column are the prices of a menu printed
     * without a currency sign. Only a column of at least three numbers is
     * trusted, so a lone "10 pieces" stays a quantity, not a price.
     */
    private fun promoteBarePriceColumns(tokens: MutableList<Token>, symbol: String) {
        val numbers = tokens.filter { it.price == null && BARE_PRICE.matches(it.text.trim()) }
        if (numbers.size < 3) return
        val median = numbers.map { it.box.height() }.sorted().let { it[it.size / 2] }
        val tol = max(16, (median * 0.8f).toInt())
        val buckets = mutableListOf<MutableList<Token>>()
        for (number in numbers.sortedBy { it.box.left }) {
            val bucket = buckets.firstOrNull { b ->
                Math.abs(b.first().box.left - number.box.left) <= tol
            }
            if (bucket != null) bucket += number else buckets += mutableListOf(number)
        }
        val columns = buckets.filter { it.size >= 3 }.map { it.first().box.left }
        if (columns.isEmpty()) return
        for (token in numbers) {
            if (columns.none { Math.abs(it - token.box.left) <= tol }) continue
            val at = tokens.indexOf(token)
            tokens[at] = Token(
                token.id, token.text, token.box, token.line,
                symbol + token.text.trim(), token.box, "",
            )
        }
    }

    /** Arabic script reads right to left; the rightmost word is the first. */
    private fun isRtl(lang: String) = lang in setOf("ar", "ur", "fa", "he")

    /** One entry's text, joined in the order the menu reads. */
    private fun textOf(tokens: List<Token>): String =
        if (isRtl(lang)) readingOrder(tokens).joinToString(" ") { it.text }
        else tokens.joinToString(" ") { it.text }

    /** Groups words that sit on the same printed line. */
    private fun clusterRows(tokens: List<Token>): List<List<Token>> {
        val sorted = tokens.sortedBy { it.box.top }
        val rows = mutableListOf<MutableList<Token>>()
        val bands = mutableListOf<Box>()
        for (token in sorted) {
            val band = bands.lastOrNull()
            val joins = band != null &&
                verticalOverlap(band, token.box) >= 0.4 * min(band.height(), token.box.height())
            if (joins && band != null) {
                rows.last() += token
                bands[bands.lastIndex] = Box(
                    min(band.left, token.box.left), min(band.top, token.box.top),
                    max(band.right, token.box.right), max(band.bottom, token.box.bottom),
                )
            } else {
                rows.add(mutableListOf(token))
                bands += Box(token.box.left, token.box.top, token.box.right, token.box.bottom)
            }
        }
        return rows.map { row -> row.sortedBy { it.box.left } }
    }

    /**
     * The words that can name a row of prices: the line printed above them,
     * and the words printed beside them on their own line.
     */
    /**
     * The words that can name a price: the ones printed over it and the ones
     * printed beside it.
     */
    private fun candidates(
        price: Token,
        tokens: List<Token>,
        used: Set<Int>,
    ): List<Token> {
        val column = price.priceBox
        val over = tokens.filter {
            it.price == null && it.id !in used &&
                it.box.bottom <= column.top + NAME_TOLERANCE &&
                column.top - it.box.bottom <= priceGap &&
                verticalDistance(it.box, column) <= priceGap
        }
        val beside = tokens.filter {
            it.price == null && it.id !in used &&
                it.box.right <= column.left + 2 &&
                verticalOverlap(it.box, column) >= 0.3 * min(it.box.height(), column.height())
        }
        // Arabic and Urdu read right to left: the name is printed to the
        // *right* of its price, the way a Latin name is printed to the left.
        val rightBeside = if (isRtl(lang)) tokens.filter {
            it.price == null && it.id !in used &&
                it.box.left >= column.right - 2 &&
                verticalOverlap(it.box, column) >= 0.3 * min(it.box.height(), column.height()) &&
                hgap(it.box, column) <= priceGap
        } else emptyList()
        // The price column stands at the side of the menu: the name is
        // printed on the line that stands at the height of the price, to its
        // left. It does not always touch the price.
        val side = sideWords(price, tokens, used)
        return (over + beside + rightBeside + side).distinctBy { it.id }
    }

    /**
     * The words printed on the line that stands at the height of a price.
     *
     * A menu that prints its prices in a column at the side of the page
     * prints the name of the dish on the line the price stands at — the two
     * do not have to touch.
     */
    private fun sideWords(price: Token, tokens: List<Token>, used: Set<Int>): List<Token> {
        val column = price.priceBox
        val left = tokens.filter {
            it.price == null && it.id !in used && it.box.right < column.left
        }
        if (left.isEmpty()) return emptyList()
        val lines = left.groupBy { it.line }
            .mapValues { (_, words) -> union(words) }
            .filterValues { it != null } // Safety: remove nulls
            .mapValues { (_, box) -> box!! }
            .filter { (_, box) -> verticalDistance(box, column) <= priceGap }
        if (lines.isEmpty()) return emptyList()
        // The name is the line that stands at the height of the price. When
        // two lines stand as high as that, the one in the column of the
        // price is the name: the menu prints its dishes in columns.
        val distances = lines.values.map { verticalDistance(it, column) }
        if (distances.isEmpty()) return emptyList()
        val closest = distances.minOrNull() ?: return emptyList()
        val line = lines.entries
            .filter { (_, box) -> verticalDistance(box, column) <= closest + SIDE_TIE }
            .minByOrNull { (_, box) -> hgap(box, column) }
            ?: return emptyList()
        return left.filter { it.line == line.key }
    }

    /**
     * Splits a line of names between the prices printed under it.
     *
     * One price takes the names that sit in its column. Several prices split
     * the line at the midpoints between them, the way the eye does.
     */
    private fun assignNames(prices: List<Token>, all: List<Token>, used: Set<Int>): Map<Int, List<Token>> {
        val out = HashMap<Int, List<Token>>()
        for (price in prices.sortedBy { it.priceBox.left }) {
            val names = candidates(price, all, used)
            if (names.isEmpty()) continue
            val block = label(price, names, all, used)
            if (trace) println("   block for ${price.price}: ${block.joinToString(" ") { it.text }}")
            if (block.isEmpty()) continue
            out[price.id] = block
        }
        return out
    }

    /** The price a printed word belongs to: the one nearest to it. */
    private fun nearestPrice(word: Token, prices: List<Token>): Token? {
        var best: Token? = null
        var bestDistance = Int.MAX_VALUE
        for (price in prices) {
            val distance = min(hgap(word.box, price.priceBox), hgap(word.box, price.box))
            if (distance < bestDistance) {
                bestDistance = distance
                best = price
            }
        }
        return best
    }

    /** Halfway between two prices: the edge of the column of the first one. */
    private fun midpoint(a: Token, b: Token): Int =
        (a.priceBox.right + b.priceBox.left) / 2

    /**
     * The printed name of a price: the block of words printed above it, in
     * its own column.
     *
     * A menu prints "Potato Salad Set" above "¥218" — the name is the block
     * that sits over the price, not the whole line of names.
     */
    /**
     * The printed name of a price: the words printed above it, in the column
     * the price owns.
     *
     * A menu prints "Potato Salad Set" above the price below it: the name is
     * the block that sits over the price, not the whole line of names.
     */
    /**
     * The printed name of a price: the words printed over it, or beside it.
     *
     * A menu prints "Potato Salad Set" above the price below it: the name is
     * the block that sits over the price, not the whole line of names.
     */
    /**
     * The name of a right-to-left price: the words printed on its own line,
     * to its right, up to the next column's price. Two dishes are often
     * printed side by side, each with its price on the outer edge.
     */
    private fun rtlName(price: Token, all: List<Token>, used: Set<Int>): List<Token> {
        val column = price.priceBox
        val nextPrice = all.filter {
            it.isPriceOnly && it.id != price.id &&
                it.priceBox.left >= column.right &&
                verticalOverlap(it.priceBox, column) >= 0.3 * min(it.priceBox.height(), column.height())
        }.minOfOrNull { it.priceBox.left } ?: Int.MAX_VALUE
        val words = all.filter {
            it.price == null && !it.noise && it.id !in used &&
                it.box.left >= column.right - 2 && it.box.left < nextPrice &&
                verticalOverlap(it.box, column) >= 0.3 * min(it.box.height(), column.height())
        }
        if (words.isEmpty()) return emptyList()
        return nameOrder(words).filter { it.isWord() }
    }

    private fun label(price: Token, names: List<Token>, all: List<Token>, used: Set<Int>): List<Token> {
        val column = price.priceBox

        // A right-to-left menu prints the name on the price's own line, to
        // its right. Every word up to the next column's price belongs to it.
        if (isRtl(lang)) {
            val block = rtlName(price, all, used)
            if (block.isNotEmpty()) return block
        }

        val over = names.filter {
            it.box.bottom <= column.top + NAME_TOLERANCE &&
                column.top - it.box.bottom <= priceGap
        }

        // The words printed right over the price.
        val anchor = over.filter { horizontalOverlap(it.box, column) > 0 && !it.noise }
            .sortedByDescending { horizontalOverlap(it.box, column) - verticalDistance(it.box, column) }
        for (word in anchor) {
            // The word that sits right over the price: the one that covers it
            // best and is printed closest above it.
            // The OCR makes up words now and then ("bhn"): they are not part
            // of a dish name.
            val segment = segmentOf(over, word).filter { it.isWord() }
            if (segment.isEmpty()) continue
            if (trace) println("      anchor ${price.price}: ${word.text} ${word.box} seg=${segment.joinToString(" ") { it.text }}")
            // A section title printed over a price ("Main Dishes" with the
            // first dish and its price under it) is not the name of the dish:
            // read the next word over the price, or the name beside it.
            if (isSectionTitle(clean(textOf(segment)))) {
                if (trace) println("      anchor ${price.price}: '${word.text}' is a section title, reading on")
                continue
            }
            return grow(segment, all, used, column)
        }

        // The words printed beside the price, on its own line.
        val beside = names.filter {
            it.isWord() &&
                it.box.right <= column.left + 2 &&
                verticalOverlap(it.box, column) >= 0.3 * min(it.box.height(), column.height())
        }
        if (trace) println("      beside ${price.price}: ${beside.joinToString(" ") { it.text }}")
        if (beside.isNotEmpty()) {
            val block = besideBlock(beside, column)
            if (block.isNotEmpty()) return grow(block, all, used, column)
        }

        // The price column stands at the side of the menu: the name is
        // printed on the line that stands at the height of the price, to its
        // left.
        val side = sideWords(price, all, used)
        if (side.isNotEmpty()) {
            if (trace) println("      side ${price.price}: ${side.joinToString(" ") { it.text }}")
            val block = besideBlock(side, column)
            if (block.isNotEmpty()) return grow(block, all, used, column)
        }
        return emptyList()
    }

    /**
     * The printed item a word belongs to: the words printed on its own line,
     * around it.
     */
    private fun segmentOf(over: List<Token>, word: Token): List<Token> {
        val line = over.filter { it.line == word.line }
        val segment = segmentRow(line.sortedBy { it.box.left }).firstOrNull { seg ->
            seg.any { it.id == word.id }
        }
        return segment ?: listOf(word)
    }

    /**
     * The printed block beside a price: the words printed to its left, on the
     * lines that stand at its height.
     */
    private fun besideBlock(beside: List<Token>, column: Box): List<Token> {
        // The name printed beside a price is the one right next to it: the
        // words further away belong to another dish. The words of one name
        // are read line by line; the lines that follow it are added later.
        var best: List<Token> = emptyList()
        var bestGap = Int.MAX_VALUE
        for (line in beside.groupBy { it.line }.values) {
            for (segment in segmentRow(line.sortedBy { it.box.left })) {
                val segmentBox = union(segment) ?: continue // Safety
                val gap = hgap(segmentBox, column)
                if (gap < bestGap) {
                    bestGap = gap
                    best = segment
                }
            }
        }
        return nameOrder(best)
    }

    /**
     * A dish name can be printed on two lines ("Fried Chicken" / "Bowl"). The
     * lines stacked over the name belong to it.
     */
    private fun grow(seed: List<Token>, all: List<Token>, used: Set<Int>, column: Box): List<Token> {
        val t0 = System.currentTimeMillis()
        log(android.util.Log.INFO, "stage=grow-start ms=0 seed=${seed.size}")
        val out = seed.filter { it.isWord() }.toMutableList()
        if (out.isEmpty()) return emptyList()
        val taken = seed.map { it.id }.toMutableSet()
        val names = all.filter { it.price == null }
        // The prices and the names are read as separate lines even when they
        // are printed on the same line: the row a name stands in is what says
        // which price belongs to it.
        val priceBands = all.filter { it.isPriceOnly }.map { it.priceBox }
        var changed = true
        var iterations = 0
        while (changed) {
            iterations++
            changed = false
            val span = union(out) ?: break
            for (line in names.groupBy { it.line }.values) {
                for (segment in segmentRow(line.sortedBy { it.box.left })) {
                    if (segment.any { it.id in taken || it.id in used }) continue
                    if (startsItem(segment)) continue
                    val words = segment.filter { it.isWord() }
                    if (words.isEmpty() || words.none { horizontalOverlap(it.box, span) > 0 }) continue
                    val block = union(words) ?: continue
                    // Wrapped names are close; a full baseline step is another item.
                   val tightGap = (bodyHeight * 1.2f).toInt()
                    if (verticalDistance(block, span) > tightGap) continue
                    if (horizontalOverlap(block, span) < min(block.width(), span.width()) * GROW_OVERLAP) continue
                    // A section title printed above the dish is not part of
                    // it. A section word printed right under the name is
                    // the tail of that name ("Miso" / "Soup"): the closeness
                    // and the alignment above are what tells them apart.
                    if (isSectionTitle(clean(textOf(segment))) && block.top <= span.top) continue
                    // A close, aligned line can be the rest of a wrapped name.
                    // The price of a dish is printed beside its name, in the
                    // column the prices stand in: a name that stands in the
                    // row of a price of its own column is a dish of its own,
                    // not the tail of the name above it. A price printed in
                    // another column says nothing about this dish.
                    if (ownsAPriceOfItsOwn(block, priceBands, column)) continue
                    out += words
                    taken += words.map { it.id }
                    changed = true
                }
            }
        }
        log(android.util.Log.INFO, "stage=grow-end ms=${System.currentTimeMillis() - t0} iterations=$iterations result=${out.size}")
        return nameOrder(out)
    }

    /** Does this printed block start a dish of its own? "2 pieces of ...". */
    private fun startsItem(segment: List<Token>): Boolean =
        QUANTITY.containsMatchIn(textOf(segment).lowercase().trim())

    /**
     * A word the OCR made up: a single letter, or letters with no vowel in
     * them. "bhn" is not a dish.
     */
    private fun isGarbage(text: String): Boolean {
        val word = text.trim()
        if (word.isEmpty()) return true
        if (word == "&") return false
        // A one-letter word of the language is a word: "y" and "a" in
        // Spanish ("patatas y alcachofas", "verduras a la moruna").
        if (word.length == 1) return !isShortWord(word)
        // A short word of the language is a word: "IN", "ON", "DE".
        if (word.length <= 2 && word.lowercase() in funcWords()) return false
        // Every letter counts, accent or not: "Brás" is a word, not a crumb.
        val letters = word.filter { it.isLetter() }
        if (letters.isEmpty()) return false
        if (letters.length * 2 < word.length) return false
        // The vowel heuristic is useful for rejecting Latin OCR crumbs such
        // as "bhn", but it rejects every Chinese, Japanese, Korean, Arabic,
        // Thai, etc. word because those scripts do not use Latin vowels.
        // Apply it only when the token is entirely Latin; script-aware OCR
        // text in other writing systems is valid even without a Latin vowel.
        val latin = letters.filter { it in 'A'..'Z' || it in 'a'..'z' }
        if (latin.isEmpty() || latin.length != letters.length) return false
        return latin.none { isVowel(it) }
    }

    /** Script-aware word-noise predicate exposed for regression tests. */
    internal fun isNoiseWordForTest(text: String): Boolean = isNoiseToken(text) || isGarbage(text)

    /**
     * Is this letter a vowel? An accented one is too: "á" is an "a".
     */
    private fun isVowel(letter: Char): Boolean {
        val lower = letter.lowercaseChar()
        if (lower in 'a'..'z') return lower in "aeiouy"
        val plain = Normalizer.normalize(letter.toString(), Normalizer.Form.NFD)
            .firstOrNull { it !in '\u0300'..'\u036f' }
            ?: return false
        return plain.lowercaseChar() in "aeiouy"
    }

    /**
     * A dish name can be printed on two lines ("Fried Chicken" / "Bowl"). The
     * lines stacked over the name belong to it.
     */


    /** The printed blocks of a set of words: a line split by its wide gaps. */
    private fun blocksOf(names: List<Token>): List<List<Token>> =
        clusterRows(names).flatMap { row -> segmentRow(row) }


    /** Is this a name a dish can be called by? */
    private fun isName(words: List<Token>): Boolean {
        if (words.isEmpty()) return false
        if (words.size >= 2) return true
        val word = words.first().text.trim()
        return word.length >= 4 && word.lowercase() !in MODIFIER_WORDS
    }

    /**
     * The words that were not claimed by a price, grouped into printed items:
     * words on the same line, and words stacked under each other, belong to
     * the same item.
     */
    private fun nameGroups(names: List<Token>): List<List<Token>> {
        val t0 = System.currentTimeMillis()
        log(android.util.Log.INFO, "stage=nameGroups-start ms=0 names=${names.size}")
        val groups = mutableListOf<MutableList<Token>>()
        val rows = clusterRows(names)
        log(android.util.Log.INFO, "stage=nameGroups-rows ms=${System.currentTimeMillis() - t0} rows=${rows.size}")
        var rowIdx = 0
        for (row in rows) {
            rowIdx++
            val segments = segmentRow(row)
            if (rowIdx % 10 == 0) {
                log(android.util.Log.INFO, "stage=nameGroups-progress ms=${System.currentTimeMillis() - t0} row=$rowIdx/${rows.size}")
            }
            for (segment in segments) {
                if (union(segment) == null) continue
                groups.add(segment.toMutableList())
            }
        }
        log(android.util.Log.INFO, "stage=nameGroups-end ms=${System.currentTimeMillis() - t0} groups=${groups.size}")
        return groups.map { group -> readingOrder(group) }
    }

    /** The words in the order a reader reads them: line by line, right to left for RTL. */
    private fun readingOrder(tokens: List<Token>): List<Token> =
        clusterRows(tokens).flatMap { row ->
            if (isRtl(lang)) row.sortedWith(compareByDescending<Token> { it.box.left }.thenBy { it.box.top })
            else row.sortedBy { it.box.left }
        }

    /**
     * The words of a name in the order they are printed.
     *
     * The lines of one name are read one after the other, and the words of a
     * line stay together: a name printed on two lines is not a jumble of the
     * words of both.
     */
    private fun nameOrder(tokens: List<Token>): List<Token> {
        if (tokens.isEmpty()) return emptyList()
        return tokens.groupBy { it.line }
            .values
            .sortedBy { line -> line.minOfOrNull { it.box.top } ?: 0 }
            .flatMap { line -> line.sortedBy { it.box.left } }
    }

    /** The box that holds every one of these words. Returns null if empty. */
    private fun union(tokens: List<Token>): Box? {
        if (tokens.isEmpty()) return null
        return Box(
            tokens.minOf { it.box.left },
            tokens.minOf { it.box.top },
            tokens.maxOf { it.box.right },
            tokens.maxOf { it.box.bottom },
        )
    }

    /** The box that holds every one of these boxes. Returns null if empty. */
    private fun unionBoxes(boxes: List<Box>): Box? {
        if (boxes.isEmpty()) return null
        return Box(
            boxes.minOf { it.left },
            boxes.minOf { it.top },
            boxes.maxOf { it.right },
            boxes.maxOf { it.bottom },
        )
    }

    /**
     * A printed line can hold several items side by side. The wide gaps
     * between them tell where one item ends and the next begins.
     */
    private fun segmentRow(row: List<Token>): List<List<Token>> {
        val kept = row.filter { !it.noise }
        if (kept.isEmpty()) return emptyList()
        if (kept.size == 1) return listOf(kept)
        val gaps = kept.zipWithNext { a, b -> max(0, b.box.left - a.box.right) }.sorted()
        if (gaps.isEmpty() || gaps.all { it == 0 }) return listOf(kept)
        // The words of one item sit close together; the gap between two items
        // is much wider. The small gaps tell how close two words may be.
        val close = gaps.take(gaps.size / 2 + 1)
        val median = close[close.size / 2]
        val heights = kept.map { it.box.height() }.sorted()
        val rowHeight = heights[heights.size / 2]
        val threshold = maxOf(4, minOf(median * 3, (rowHeight * 0.75).toInt()))
        if (trace && kept.size > 6) println("      segments: gaps=$gaps threshold=$threshold")
        val segments = mutableListOf<MutableList<Token>>()
        segments.add(mutableListOf())
        var crumbs = 0
        for (token in row) {
            if (token.noise) {
                crumbs++
                continue
            }
            val previous = segments.last().lastOrNull()
            if (previous != null) {
                // A crumb printed between two words does not open a gap
                // between them: the name stays one name.
                val gap = if (crumbs > 0) 0 else token.box.left - previous.box.right
                val joins = gap <= threshold && token.text.trim() != "&"
                if (!joins) segments.add(mutableListOf())
            }
            segments.last() += token
            crumbs = 0
        }
        return segments.filter { it.isNotEmpty() }
    }

    // ---------------- geometry ----------------

    /** The printed height two boxes share. */
    private fun verticalOverlap(a: Box, b: Box): Int {
        val top = max(a.top, b.top)
        val bottom = min(a.bottom, b.bottom)
        return (bottom - top).coerceAtLeast(0)
    }

    /** The printed width two boxes share. */
    private fun horizontalOverlap(a: Box, b: Box): Int {
        val left = max(a.left, b.left)
        val right = min(a.right, b.right)
        return (right - left).coerceAtLeast(0)
    }

    /**
     * Does this printed block stand in the row of a price of its own?
     *
     * A menu prints its prices in a column at the side of the page: the name
     * that stands in the row of a price is that price's dish. It is not the
     * second line of the name printed above it.
     *
     * Only the prices of the column the dish is priced in are read: a price
     * of another column of the page says nothing about this one.
     */
    private fun ownsAPriceOfItsOwn(block: Box, priceBands: List<Box>, column: Box): Boolean =
        priceBands.any { band ->
            // The price that labels this name is not another dish's price:
            // a wrapped line printed in the row of its own price still
            // belongs to the name being read.
            band != column &&
                // The price stands in the column of this dish's price.
                horizontalOverlap(band, column) > 0 &&
                // On the printed row of this block.
                rowOverlap(band, block) > 0 &&
                // Beside the name, not inside it.
                (band.left >= block.right || band.right <= block.left)
        }

    /** The gap between two boxes: zero when they touch or overlap. */
    private fun verticalDistance(a: Box, b: Box): Int =
        max(0, max(b.top - a.bottom, a.top - b.bottom))

    /**
     * Do two boxes stand on the same printed line?
     *
     * A menu prints the price of a dish beside its name, on one line of the
     * page: the two are read as separate lines of text but they share the row
     * they are printed in. This is how much height the two share.
     */
    private fun rowOverlap(a: Box, b: Box): Int =
        verticalOverlap(a, b)

    /** The empty space between two boxes, side by side. */
    private fun hgap(a: Box, b: Box): Int =
        max(0, max(a.left - b.right, b.left - a.right))

    /** The distance between the middles of two boxes. */
    private fun distance(a: Box, b: Box): Int =
        kotlin.math.abs(a.centerX() - b.centerX())

    // ---------------- reading ----------------

    /** A name worth showing: real words, not a timestamp or a list of ingredients. */
    private fun plausibleName(name: String): Boolean {
        val n = name.trim()
        // For CJK languages, single characters are valid dish names; for others, minimum 2 chars.
        val minLen = if (lang in setOf("zh", "ja", "ko")) 1 else 2
        if (n.length < minLen || n.length > 60) return false
        if (TIME.containsMatchIn(n)) return false
        // "1 piece of Extra Fried Chicken" is a size, not a dish to order.
        if (n.first().isDigit()) return false
        val letters = n.count { it.isLetter() }
        // For CJK, count characters instead of just letters (Chinese chars may not pass isLetter())
        val letterCount = if (lang in setOf("zh", "ja", "ko")) {
            n.count { it.isLetter() || it.code in 0x4E00..0x9FFF || it.code in 0x3040..0x309F || it.code in 0xAC00..0xD7AF }
        } else letters
        if (letterCount < minLen) {
            if (trace) log(android.util.Log.DEBUG, "    plausibleName REJECT '$n': letterCount=$letterCount < minLen=$minLen")
            return false
        }
        // Digits louder than letters: a price that the OCR mangled, not a dish.
        if (n.count { it.isDigit() } >= letterCount) return false
        // A digit glued inside a word ("Fo0Q") is a misread, not a dish.
        if (Regex("""\p{L}\d|\d\p{L}""").containsMatchIn(n)) return false
        // A word cut in half by the OCR ("Soft-").
        if (n.endsWith("-") || n.startsWith("-")) return false
        // Description lines ("Ingredient 1, Ingredient 2, Ingredient 3") are not dishes.
        val commas = n.count { it == ',' }
        if (commas >= 3 && n.split(' ').size >= 8) return false
        // A size marker ("M", "L", "XL") is not a dish.
        if (markerOnly(n)) return false
        // A CJK menu that prints a name only in Latin letters prints a gloss
        // or a romanization, not the name the traveller is looking at. The
        // English column is built from the translated printed name.
        if (lang in CJK_LANGUAGES) {
            val counts = ScriptCensus.of(n)
            val own = when (lang) {
                "zh" -> counts.han
                "ja" -> counts.han + counts.kana
                else -> counts.hangul + counts.han
            }
            if (own == 0) return false
        }
        return true
    }

    /** Trims the punctuation the OCR leaves around a printed name. */
    private fun clean(name: String): String =
        name.split(' ').joinToString(" ") { stripTick(it) }
            .trim().trim('(', ')', '[', ']', '.', ',', ';', ':', '"', '\'', '|', '+', '-').trim()

    /**
     * "verdurasV" — the OCR read the tick a menu prints next to a dish as a
     * letter. The tick is not part of the name.
     */
    private fun stripTick(word: String): String {
        if (word.length < 4) return word
        if (!word.endsWith("V")) return word
        val head = word.dropLast(1)
        if (head.any { it.isUpperCase() }) return word
        return head
    }

    /** The price as it is shown: "¥188", "¥668". */
    private fun normalizePrice(raw: String): String {
        var text = raw.replace(" ", "").trim().trimStart('+').trim()
        // "MY478" — the OCR read the yen sign as a "Y" and kept the size marker.
        if (text.length > 2 && text[0] in "MLS" && text[1] == 'Y' && text[2].isDigit()) {
            text = "¥" + text.substring(2)
        } else if (text.length > 1 && text[0] in "YyVv" && text[1].isDigit()) {
            text = "¥" + text.substring(1)
        }
        // "M¥478" — the size marker is not part of the price.
        if (text.length > 2 && text[0] in "MLS" && text[1] == '¥') text = text.substring(1)
        return text
    }

    /**
     * "Fried Chicken Meal & Bowl11:00~23:00" — the opening hours were read as
     * part of the dish name. They are not: drop them.
     */
    private fun stripHours(text: String): String {
        val without = HOURS.replace(text, " ")
        return without.trim().trim('-', '–', '—', '·', '|', ',', ':').trim()
    }

    /** "M", "L", "S", "XL" — a size or portion marker rather than a dish name. */
    private fun markerOnly(head: String): Boolean {
        val h = head.trim().trim('.', ':')
        if (h.isEmpty() || h.length > 2) return false
        return h.all { it.isLetterOrDigit() }
    }

    /** Printed notes that are not dishes: "can be changed", "free refills". */
    private fun looksLikeNote(name: String): Boolean {
        val lower = name.lowercase()
        return NOTE_PHRASES.any { lower.contains(it) }
    }

    /**
     * The words of a printed line that belong to a printed note.
     *
     * "Free bigger rice and refills" is a note, not a dish: the words that
     * the note is made of are taken out, the words printed beside it stay.
     */
    private fun noteWords(segment: List<Token>): Set<Int> {
        val text = textOf(segment)
        val lower = text.lowercase()
        val spans = mutableListOf<IntRange>()
        for (phrase in NOTE_PHRASES) {
            var at = lower.indexOf(phrase)
            while (at >= 0) {
                spans += at until (at + phrase.length)
                at = lower.indexOf(phrase, at + 1)
            }
        }
        if (spans.isEmpty()) return emptySet()
        val out = HashSet<Int>()
        var at = 0
        for (word in segment) {
            val from = at
            val to = at + word.text.length
            at = to + 1
            val covered = spans.sumOf { span ->
                (min(span.last + 1, to) - max(span.first, from)).coerceAtLeast(0)
            }
            if (covered * 2 >= to - from) out += word.id
        }
        return out
    }

    /**
     * The name of a printed item, without the words that are not part of it.
     *
     * "Size of bowls can be changed" is a note, "Side orders" is a section,
     * "Limited time only" is a badge: the printed words that carry no dish
     * are dropped, and what is left is what the traveller can order.
     * Returns null when nothing of the item is a dish.
     */
    private fun cleanGroup(raw: String): String? {
        // Everything from a printed note onwards is not part of the name.
        var text = raw
        for (phrase in NOTE_PHRASES) {
            val at = text.lowercase().indexOf(phrase)
            if (at >= 0) text = text.substring(0, at).trim()
        }
        // "2 pieces of Extra Fried Chicken" is an extra dish, not a quantity.
        text = text.replace(QUANTITY, "").trim()
        text = text.split(' ').takeWhile { it.lowercase().trimEnd(':') !in NOTE_WORDS }.joinToString(" ").trim()
        val words = text.split(' ').filter { it.isNotBlank() }
        val kept = words.filter { word ->
            val lower = word.lowercase()
            lower !in NOISE || lower in SECTION_WORDS
        }
        if (kept.isEmpty()) return null
        // Only noise was printed here ("Limited time", "size of").
        if (kept.size < words.size && kept.size < 2) return null
        val trimmed = kept.toMutableList()
        // A size marker ("L", "XL") is not part of the name.
        while (trimmed.isNotEmpty() && trimmed.last().lowercase() in SIZE_MARKERS) trimmed.removeAt(trimmed.size - 1)
        while (trimmed.isNotEmpty() && trimmed.first().lowercase() in SIZE_MARKERS) trimmed.removeAt(0)
        if (trimmed.isEmpty()) return null
        // "Extra" on its own is a word, not a dish.
        if (trimmed.size == 1 && trimmed.first().lowercase() in MODIFIER_WORDS) return null
        return trimmed.joinToString(" ")
    }

    /**
     * A printed section title ("Starters", "Drinks", "定食"): every word of it
     * is a word a menu uses for sections. "Miso Soup" is a dish, not a soup
     * section, so one word is not enough.
     */    private fun isSectionTitle(name: String): Boolean {
        if (name.length > 30) return false
        if (name.contains('&')) return false
        if (name.any { it.isDigit() }) return false
        val lower = name.lowercase()
        if (CJK_SECTIONS.any { it in lower }) return true
        // A title made of two words is printed as one entry ("Primi Piatti").
        if (lower in LATIN_SECTIONS) return true
        // Multilingual headings often have a translated English label after
        // the native-script label (e.g. 고기 Meat Selections, 主食 Main).
        if (name.any { it.code in 0x0E00..0x0E7F || it.code in 0xAC00..0xD7AF || it.code in 0x1100..0x11FF }) {
            val latinWords = lower.split(' ', '\t', '·', '|').filter { it.any(Char::isLetter) && it.all { c -> c in 'a'..'z' } }
            val sectionWords = LATIN_SECTIONS + setOf("selections", "stew", "stews", "appetizers", "dishes", "desserts", "main")
            if (latinWords.isNotEmpty() && latinWords.all { it in sectionWords || it in SECTION_QUALIFIERS }) return true
        }
        val words = lower.split(' ', '\t', '·', '|').filter { it.isNotBlank() }
        if (words.isEmpty() || words.size > 3) return false
        return words.all { isSectionWord(it) } ||
            (words.size <= 3 && words.any { it in LATIN_SECTIONS } && words.all { it in LATIN_SECTIONS || it in SECTION_QUALIFIERS })
    }

    /**
     * Is this word a word a menu uses for its sections?
     *
     * The OCR reads them now and then: "prtmero" is "primero". A word that
     * is one letter away from a section word is one too.
     */
    private fun isSectionWord(word: String): Boolean {
        if (word in LATIN_SECTIONS || word in SECTION_QUALIFIERS) return true
        if (word.length < 5) return false
        return SECTION_WORDS.any { candidate ->
            candidate.length >= 5 && editDistance(word, candidate) <= 1
        }
    }

    /** How many letters must be changed to turn one word into another. */
    private fun editDistance(a: String, b: String): Int {
        var previous = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val current = IntArray(b.length + 1)
            current[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                current[j] = minOf(current[j - 1] + 1, previous[j] + 1, previous[j - 1] + cost)
            }
            previous = current
        }
        return previous[b.length]
    }

    /**
     * A line printed bigger than the body text is a heading, not a dish.
     *
     * Menus print their section titles in a larger type: "Fried Chicken Meal
     * & Bowl" is a heading, the dishes under it are printed smaller.
     */
    private fun isDisplay(group: List<Token>): Boolean {
        if (group.isEmpty() || bodyHeight <= 0) return false
        return group.all { it.box.height() >= bodyHeight * DISPLAY_RATIO }
    }

    /**
     * The printed title: the first lines of the menu, before any dish.
     *
     * A menu puts the name of the place at the top, sometimes over two or
     * three lines ("Oyako" / "only Chicken" / "Bowl"). Those lines are the
     * title, not dishes.
     */
    private fun titleBlock(entries: List<Entry>, pageHeight: Int): Pair<String, Set<Int>> {
        if (entries.isEmpty()) return "" to emptySet()
        val limit = pageHeight * TITLE_BAND
        val top = entries.withIndex().filter { it.value.top <= limit }.toList()
        if (top.isEmpty()) return "" to emptySet()
        // A first line that already carries a price is a dish, not a title:
        // it stays on the menu, and its name is the name of the place.
        if (top.first().value.price.isNotEmpty() || top.first().value.kind == "heading") {
            return top.first().value.name to emptySet()
        }
        // The name of the place is printed in the biggest type of the page:
        // the notes printed around it are smaller.
        val biggest = top.maxOfOrNull { it.value.height } ?: return "" to emptySet()
        val picked = top.filter { it.value.height >= biggest * TITLE_TYPE }.map { it.index }
        if (picked.isEmpty()) return "" to emptySet()
        val name = picked.joinToString(" ") { entries[it].name }
        return name to picked.toSet()
    }

    // ---------------- language ----------------

    /**
     * Best guess at the menu language: a census of its letters first, then
     * the words a Latin-script page uses.
     *
     * Script detection used to be "a single kana renames the page Japanese".
     * One misread glyph was then enough to hand a Chinese menu to the
     * Japanese recognizer and the Japanese model, so its English column
     * stayed printed in hanzi. The census asks a script to be a real share of
     * the page before it decides the language.
     */
    private fun detectLanguage(page: MenuPage): String =
        when (val script = ScriptCensus.language(page.text)) {
            "latin" -> latinLanguage(page)
            else -> script
        }

    private fun latinLanguage(page: MenuPage): String {
        val lower = page.text.lowercase()
        // The names of the dishes are printed on the top lines of the page:
        // a line printed under another one is the translation of it.
        val tops = topLines(page.lines).joinToString(" ") { it.text }.lowercase()
        val words = wordsOf(tops)
        // A menu printed in euros is written in one of the languages of the
        // euro zone: the words of the menu tell which one it is.
        val inEuro = page.text.contains('€') || page.text.contains("EUR", true)
        val languages = if (inEuro) EURO_LANGUAGES else LANG_WORDS.keys.toList()
        val best = bestLanguage(words, languages)
        // The words of the menu have to say something: a page of names that
        // tell no language is left to the signs it is printed with.
        if (best != null && languageScore(words, best) >= LANGUAGE_SCORE) return best
        return when {
            inEuro -> "en"
            page.text.contains('£') -> "en"
            page.text.contains('₹') -> "hi"
            LATIN_PT.any { it in lower } -> "pt"
            LATIN_TR.any { it in lower } -> "tr"
            LATIN_VI.any { it in lower } -> "vi"
            else -> "en"
        }
    }

    /** The lines of the page that are not printed under another line. */
    private fun topLines(lines: List<PageLine>): List<PageLine> =
        lines.filterIndexed { index, line -> !stackedUnder(line, lines, index) }

    /** The words of a text, ready to be read against the marker tables. */
    private fun wordsOf(text: String): List<String> =
        text.split(' ', '\n', '\t', ',', '.', '(', ')', ':', ';', '!', '?', '"', '\'')
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }

    /** How strongly a word is printed in the language that owns it. */
    private val OWN_WORD = 3

    /** How strongly a word is printed in a language it only resembles. */
    private val OWN_PREFIX = 2

    /** How strongly a word is printed in a language it shares with its family. */
    private val COMMON_WORD = 1

    /**
     * The languages a word is printed in, and how strongly each of them does.
     *
     * A word that is printed exactly as one language owns it belongs to that
     * language and to no other: "salade" is French even though English knows
     * "salad" too. Only a word no language owns exactly is read against the
     * tables more loosely: "champinones" is the Spanish "champiñón" without
     * its accent.
     */
    private fun wordPoints(word: String): Map<String, Int> {
        val out = HashMap<String, Int>()
        for ((language, markers) in LANG_WORDS) {
            if (word in markers.own) {
                out[language] = OWN_WORD
            }
        }
        if (out.isNotEmpty()) return out
        for ((language, markers) in LANG_WORDS) {
            if (word in markers.common) {
                out[language] = COMMON_WORD
            }
        }
        if (out.isNotEmpty()) return out
        for ((language, markers) in LANG_WORDS) {
            for (marker in markers.own) {
                if (near(word, marker)) {
                    out[language] = OWN_PREFIX
                    break
                }
            }
        }
        if (out.isNotEmpty()) return out
        for ((language, markers) in LANG_WORDS) {
            for (marker in markers.common) {
                if (near(word, marker)) {
                    out[language] = COMMON_WORD
                    break
                }
            }
        }
        return out
    }

    /** Is this word the marker with an ending, or the marker without one? */
    private fun near(word: String, marker: String): Boolean {
        if (marker.length < 5) return false
        val difference = word.length - marker.length
        if (difference in 1..2) return word.startsWith(marker)
        if (difference in -2..-1) return marker.startsWith(word)
        return false
    }

    /**
     * How much of a text is written in one language.
     *
     * The words the language owns count more than the ones it shares with
     * the languages of its family: "gazpacho" says Spanish, "de" only says
     * the menu is written in a Romance language.
     */
    private fun languageScore(words: List<String>, language: String): Int {
        var score = 0
        for (word in words) score += wordPoints(word)[language] ?: 0
        return score
    }

    /** How many words of the text the language owns. */
    private fun ownCount(words: List<String>, language: String): Int {
        var count = 0
        for (word in words) {
            val points = wordPoints(word)[language] ?: 0
            if (points >= OWN_PREFIX) count++
        }
        return count
    }

    /**
     * The language a text is written in, when its words give it away.
     *
     * When two languages score the same, the one that owns more of the
     * words wins: a menu that says "gazpacho" is Spanish, not Portuguese.
     */
    private fun bestLanguage(words: List<String>, languages: List<String>): String? {
        var best: String? = null
        var bestScore = 0
        var bestOwn = 0
        for (language in languages) {
            val score = languageScore(words, language)
            if (score == 0) continue
            val own = ownCount(words, language)
            if (score > bestScore || (score == bestScore && own > bestOwn)) {
                bestScore = score
                bestOwn = own
                best = language
            }
        }
        return best
    }

    /**
     * The lines that are printed in another language than the menu.
     *
     * A menu that prints the name of a dish in Spanish and its translation in
     * English underneath: the English line describes the dish, it is not the
     * name of it. The name of a dish is printed in the language of the menu.
     */
    private fun glossLines(lines: List<PageLine>, lang: String): Set<Int> {
        val out = HashSet<Int>()
        if (!isLatin(lang)) return out
        // The language of every printed line.
        val lineLang = HashMap<Int, String>()
        var inLanguage = 0
        for ((index, line) in lines.withIndex()) {
            val words = line.words.map { it.text }.filter { it.isNotBlank() }
            if (words.isEmpty()) continue
            val language = bestLanguage(words.map { it.trim().lowercase() }, LANG_WORDS.keys.toList())
            if (language == null) continue
            lineLang[index] = language
            if (language == lang) inLanguage++
        }
        // Without enough of the menu in its own language, nothing is a gloss.
        if (inLanguage < GLOSS_LINES) return out
        // The line printed right under every line of the menu.
        val below = HashMap<Int, Int>()
        for ((index, line) in lines.withIndex()) {
            var best: Int? = null
            var bestTop = Int.MAX_VALUE
            for ((other, otherLine) in lines.withIndex()) {
                if (other == index) continue
                // The line has to start below the line it is printed under.
                if (otherLine.box.top < line.box.top) continue
                if (horizontalOverlap(otherLine.box, line.box) <= 0) continue
                // The closest one below is the one it stands on: the printed
                // lines of a dish share their top, the translation of it
                // starts a little lower.
                if (otherLine.box.top < bestTop) {
                    bestTop = otherLine.box.top
                    best = other
                }
            }
            if (best != null) below[index] = best
        }
        // A menu that prints the translation of every dish under it does it
        // with every dish: a dish written in another language now and then is
        // a dish, not a translation.
        var pairs = 0
        var foreign = 0
        for ((index, other) in below) {
            if (lineLang[index] != lang) continue
            pairs++
            val language = lineLang[other] ?: continue
            if (language == lang) continue
            foreign++
            out += other
        }
        if (foreign < GLOSS_LINES || foreign * 2 < pairs) out.clear()
        return out
    }

    /** Is this line printed right under another line of the page? */
    private fun stackedUnder(line: PageLine, lines: List<PageLine>, index: Int): Boolean {
        for ((other, otherLine) in lines.withIndex()) {
            if (other == index) continue
            if (otherLine.box.bottom > line.box.top + STACK_OVERLAP) continue
            if (line.box.top - otherLine.box.bottom > stackGap) continue
            if (horizontalOverlap(otherLine.box, line.box) <= 0) continue
            return true
        }
        return false
    }

    private fun isLatin(lang: String) =
        lang !in setOf("ja", "ko", "zh", "th", "ar", "ur", "he", "ru", "el")

    /**
     * The value of a price, as a number.
     *
     * A menu of the continent writes its prices with a comma: "6,50" is six
     * euros and fifty, not six hundred and fifty. When both separators are
     * printed, the last one is the decimal one.
     */
    private fun priceNumber(price: String): Double {
        val digits = price.filter { it.isDigit() || it == '.' || it == ',' }
        val comma = digits.lastIndexOf(',')
        val dot = digits.lastIndexOf('.')
        val text = when {
            comma >= 0 && dot >= 0 ->
                if (comma > dot) digits.replace(".", "").replace(',', '.')
                else digits.replace(",", "")
            // "1,234" is a thousand and something, "6,50" is six fifty.
            comma >= 0 && digits.length - comma - 1 == 3 -> digits.replace(",", "")
            comma >= 0 -> digits.replace(',', '.')
            else -> digits
        }
        return text.toDoubleOrNull() ?: 0.0
    }

    private companion object {
        const val MAX_TRANSLATIONS = 40

        /** The languages whose pages are written in CJK scripts. */
        val CJK_LANGUAGES = setOf("zh", "ja", "ko")

        /** The units that belong to one CJK language and no other. */
        val FOREIGN_CJK_UNITS = setOf("han", "kana", "hangul")

        /**
         * How many words of the menu's own script it takes before words in
         * another script can be read as glosses and misreads.
         */
        const val MIN_OWN_WORDS = 4

        /**
         * How long one scan may wait for a translation pack it does not have.
         *
         * The first scan in a new language downloads a ~30 MB model; a
         * half-minute covers that on an ordinary connection, while a slower
         * one leaves the printed names on screen and finishes the download
         * in the background — the journal entry is re-translated the moment
         * the pack lands.
         */
        const val TRANSLATION_BUDGET_MS = 30_000L

        /** How far a name and its price may sit apart, in pixels. */
        const val MAX_PRICE_GAP_PX = 46

        /** A word stacked under another, as a share of the page height. */
        const val STACK_GAP_RATIO = 0.008

        /** A name above its price, as a share of the page height. */
        const val PRICE_GAP_RATIO = 0.06

        /** A gap this wide (a share of the page) splits two items on one line. */
        const val SEGMENT_GAP_RATIO = 0.008

        /** The title band: a share of the page height where the name is printed. */
        const val TITLE_BAND = 0.14

        /** How many printed lines the title may take. */
        const val TITLE_LINES = 3

        /** How close to the biggest type the title is printed. */
        const val TITLE_TYPE = 0.75

        /** How much bigger a title has to be to tell it from a note. */
        const val MIXED_TYPE = 1.3

        /** How much bigger than the body text a heading is printed. */
        const val DISPLAY_RATIO = 1.25

        /** How close a name may be printed to the price beside it. */
        const val BESIDE_GAP_RATIO = 2.5

        /** How close a word may be printed to the name above it. */
        const val COLUMN_GAP_RATIO = 1.0

        /** How far a name may reach past the top of its price. */
        const val NAME_TOLERANCE = 6

        /**
         * How much of a printed line the name above a price has to cover
         * before the line is read as part of that name.
         */
        const val GROW_OVERLAP = 0.7

        /**
         * Every price a printed word can hold.
         *
         * A price with its currency symbol, a price whose yen sign the OCR read
         * as a letter ("MY478", "v128"), and a price the OCR glued to the tax
         * note ("MY4986547." is "¥498" with "¥547 inc.tax" behind it).
         */
        val PRICE_ANY = Regex(
            """\p{Sc}\s?\d{1,5}(?:[.,]\d{1,2})?(?!\d)""" +
                """|\d{1,5}(?:[.,]\d{1,2})?\s?\p{Sc}(?!\d)""" +
                """|\d{1,5}(?:[.,]\d{1,2})?\s?(?:EGP|USD|EUR|GBP|Rs|KRW|JPY|CNY|RMB|RUB|PLN|INR|THB|AED)\b""" +
                """|\d{1,5}(?:[.,]\d{1,2})?\s?[元圆圓]""" +
                """|(?:[MLS]\s*)?[Yy]\s?\d{3}(?=\d{3,})""" +
                """|(?:[MLS]\s*)?[Yy]\s?\d{1,5}(?!\d)""" +
                """|(?:[MLS]\s*)?[Vv]\s?\d{1,5}(?!\d)"""
        )

        /** A price printed without its currency sign: "128". */
        val BARE_PRICE = Regex("""\d{2,4}""")

        /** A price printed with a plus sign: the price of an extra ("+100"). */
        val ADDON_PRICE = Regex("""\+\d{2,5}""")

        /** A price whose currency sign the OCR read as a letter ("E7.00"). */
        val LEADING_LETTER_PRICE = Regex("""([A-Za-z])\s?(\d{1,5}(?:[.,]\d{1,2})?)""")

        /** The sign of a currency, printed on its own. */
        val CURRENCY_SIGN = Regex("""^\p{Sc}$""")

        /** A price with its decimal part: "7,90", "6.50". */
        val DECIMAL_PRICE = Regex("""^\d{1,5}[.,]\d{1,2}$""")

        /** A number that can be a price: "7,90", "12". */
        val PRICE_NUMBER = Regex("""^\d{1,5}(?:[.,]\d{1,2})?$""")

        /** How far a currency sign may stand from the number it belongs to. */
        const val PRICE_SIGN_GAP = 24

        /** The half of a price that lost its decimal point ("€11" + "00"). */
        val DECIMAL_PART = Regex("""\d{2}""")

        val TIME = Regex("""\b\d{1,2}:\d{2}\b""")

        /** Opening hours and tax notes printed on the same line as a dish. */
        val HOURS = Regex("""\d{1,2}\s*[:：]\s*\d{2}\s*[~～\-–]?\s*\d{0,2}\s*[:：]?\s*\d{0,2}""")

        /** Printed words that are never a dish and never a section title. */
        val NOISE = setOf(
            "time", "hours", "open", "closed", "daily", "call", "note", "notes", "tax", "service", "total",
            "price", "prices", "tel", "phone", "address", "welcome", "thanks", "cash",
            "allergy", "allergens", "vegetarian", "vegan", "halal",
            "limited", "limited time", "sizes", "size", "bowls",
            // The OCR read the bracket of "[can be changed]" as a letter.
            "lcan", "ican", "lall",
            // What a printed menu template fills in: the placeholders.
            "ingredient", "ingredients", "minimum", "maximum", "logo", "your", "aperto", "aperte",
            "person", "people", "per", "template", "templates",
        )

        /**
         * Words that print a badge or a note: what is printed under them
         * belongs to them, not to the dish below.
         */
        val BADGE_WORDS = NOISE - setOf("size", "sizes")

        /** Short words that are real, even when the OCR leaves only two letters. */
        val SHORT_WORDS = setOf("ox", "bb", "pc", "al", "om", "of", "de", "la", "el", "en")

        /** Printed phrases that are notes about the menu, not dishes. */
        val NOTE_PHRASES = listOf(
            "can be changed", "can be chang", "can changed", "can change", "can be substitut",
            "with sea lettuce", "with sea", "lettuce", "lehce", "not included", "free bigger", "refill",
            "free bigger rice", "rice and refills", "and refills",
            "extra rice", "tax included", "all prices", "subject to", "while stocks", "ask for",
            "available upon", "meal plates", "size of", "bowls can", "per person",
        )

        /** Printed words that are notes about the menu, not dishes. */
        val NOTE_WORDS = setOf("piece", "pieces", "changed", "change", "changes", "included")

        /** The address of a web site printed on a menu. */
        val WEB_ADDRESS = Regex("""(www\.|\.com|\.org|\.net|\.es\b)""", RegexOption.IGNORE_CASE)

        /** The quantity a menu prints in front of a dish ("2 pieces of ..."). */
        val QUANTITY = Regex("""^(\d+\s+)?(pieces?|cups?|slices?|portions?|bowls?|plates?)\s+of\s+""")

        /**
         * The words that give a language away.
         *
         * `own` are the words the language uses the way no other menu
         * language uses them: "gazpacho" is Spanish, "platter" is English.
         * They are what tells the name of a dish apart from the translation
         * printed under it.
         *
         * `common` are the words the languages of a family share: they show
         * the family a menu is written in, not the language itself.
         */
        data class LangWords(val own: Set<String>, val common: Set<String> = emptySet())

        val LANG_WORDS: Map<String, LangWords> = mapOf(
            "en" to LangWords(
                own = setOf(
                    "with", "and", "the", "served", "fresh", "home-made", "homemade", "platter",
                    "cooked", "cured", "custard", "cinnamon", "cream", "ice", "style", "fried",
                    "grilled", "roasted", "boiled", "steamed", "vegetables", "lemon", "garlic",
                    "olive", "herbs", "baked", "starter", "dessert", "includes", "choice",
                    "liter", "beer", "wine", "sangria", "coffee", "water", "sandwich", "burger",
                    "fries", "broth", "stew", "noodles", "toast", "juice", "soup", "chicken",
                    "pork", "beef", "lamb", "fish", "shrimp", "salad", "tomato", "cucumber",
                    "mushroom", "seafood", "meats", "meat", "rice", "trout", "bass", "mint",
                    "egg", "cheese", "miso", "vegetable", "sauce", "ham", "bacon", "onion",
                    "potato", "pepper", "lentil", "tofu", "bowl", "roll", "gratin", "risotto",
                    "gnocchi", "omelette", "omelet", "pancake", "waffle", "tart", "fillet",
                    "mushrooms", "peas", "beans", "carrot", "cucumber", "aubergine", "courgette",
                ),
                common = setOf("of", "a", "an", "in", "on", "or", "to", "for", "per"),
            ),
            "es" to LangWords(
                own = setOf(
                    "sopa", "carne", "pescado", "pollo", "ternera", "cordero", "huevo", "huevos",
                    "queso", "vino", "agua", "comida", "cena", "menú", "ración", "plato",
                    "carta", "entrante", "principio", "principales", "principal", "primero",
                    "segundo", "postre", "para", "compartir",
                    "bebida", "bebidas", "marisco", "almejas", "lubina", "trucha", "cazuela",
                    "guiso", "verdura", "verduras", "patatas", "alcachofas", "piquillo",
                    "azafrán", "almendras", "moruna", "natillas", "canela", "helado",
                    "vainilla", "fresa", "turrón", "embutidos", "ibéricos", "fruta", "menta",
                    "hinojo", "arroz", "paella", "gazpacho", "tortilla", "pulpo", "calamares",
                    "gambas", "bacalao", "jamón", "chorizo", "salchicha", "ensalada", "potaje",
                    "crema", "puré", "tomate", "patata", "zanahoria", "berenjena", "pimiento",
                    "calabacín", "champiñón", "setas", "cordero", "costilla", "pulpo",
                    "espinacas", "caldo", "rebozo", "mariscos", "salmorejo", "gazpacho",
                ),
                common = setOf(
                    "de", "la", "el", "los", "las", "un", "una", "y", "a", "al", "en", "con",
                    "sin", "por", "para", "su", "lo", "del", "e", "a", "o",
                ),
            ),
            "fr" to LangWords(
                own = setOf(
                    "fromage", "poulet", "bœuf", "salade", "soupe", "pâtes", "frites", "gratin",
                    "rôti", "vinaigrette", "steak", "tarte", "crêpe", "beurre", "oignon", "ail",
                    "épinard", "poisson", "viande", "gigot", "carte", "formule", "entrée",
                    "plat", "boisson", "dessert", "agneau", "volaille", "marinade", "purée",
                    "potage", "quenelle", "bouillon", "salade", "médaille", "côte", "entrecôte",
                    "à la", "du chef", "crêpes", "parmesan", "mozzarella", "chocolat",
                ),
                common = setOf(
                    "de", "la", "le", "les", "un", "une", "et", "à", "au", "du", "des", "en",
                    "avec", "sur", "son", "sa", "ses", "ne", "d'", "au",
                ),
            ),
            "de" to LangWords(
                own = setOf(
                    "gemüse", "hähnchen", "kartoffeln", "bratwurst", "nudeln", "käse", "wurst",
                    "schnitzel", "knödel", "spätzle", "kraut", "rotkohl", "jägersuppe",
                    "gebraten", "frikadelle", "sauerbraten", "gebackene", "vorspeise",
                    "hauptgericht", "beilage", "speisekarte", "rind", "schwein", "kalb",
                    "lachs", "garnele", "suppe", "salat", "kuchen", "gerichte", "portion",
                    "zutat", "beilage", "kartoffel", "zwiebel", "knoblauch", "petersilie",
                ),
                common = setOf(
                    "der", "die", "das", "im", "in", "an", "zu", "mit", "auf", "um", "es",
                    "er", "ein", "eine", "ohne", "von", "und", "oder", "für",
                ),
            ),
            "it" to LangWords(
                own = setOf(
                    "riso", "pasta", "sugo", "insalata", "pesce", "patate", "formaggio",
                    "verdura", "antipasti", "risotto", "pesto", "tiramisù", "gelato", "ragù",
                    "ciabatta", "bruschetta", "gnocchi", "affettato", "salumi", "tagliatelle",
                    "lasagne", "funghi", "porcini", "tartufo", "zuppa", "manico", "pane",
                    "vino", "acqua", "cena", "menù", "primi", "secondi", "dolce", "bibita",
                    "grigliato", "forno", "fritto", "mozzarella", "parmigiano", "prosciutto",
                    "melanzane", "zucchine", "gamberi", "calamari", "branzino", "vitello",
                ),
                common = setOf(
                    "di", "il", "lo", "la", "le", "del", "dei", "e", "a", "con", "per", "su",
                    "gli", "una", "nel", "alla", "della", "delle", "alla",
                ),
            ),
            "pt" to LangWords(
                own = setOf(
                    "frango", "molho", "legumes", "bife", "bacalhau", "pastel", "pudim",
                    "brigadeiro", "tapioca", "castanha", "camarão", "carne", "peixe", "arroz",
                    "feijão", "batata", "tomate", "salada", "sopa", "vinho", "água", "jantar",
                    "almoco", "prato", "sobremesa", "entrada", "bebida", "porção", "costela",
                    "picanha", "feijoada", "moqueca", "cachaça", "coxinha", "pastel",
                ),
                common = setOf(
                    "de", "da", "do", "e", "o", "a", "em", "no", "na", "um", "uma", "com",
                    "sem", "para", "por", "as", "os", "ao", "à", "dos", "das",
                ),
            ),
        )

        /** The languages a menu printed in euros is written in. */
        val EURO_LANGUAGES = listOf("en", "es", "fr", "de", "it", "pt")

        /** How many lines of one language make it a language of the page. */
        const val GLOSS_LINES = 3

        /** How much of a page has to be written in a language to read it as one. */
        const val LANGUAGE_SCORE = 3

        /** How far a line may reach over the line above it, in pixels. */
        const val STACK_OVERLAP = 8

        /** How close two lines have to stand to be read as one row. */
        const val SIDE_TIE = 4

        /**
         * The short words of a language: they are printed like any other word.
         *
         * A word of two letters is usually a crumb of the OCR ("nc"), but
         * "de" or "la" are real words of a menu written in Spanish.
         */
        val FUNC_WORDS: Map<String, Set<String>> = mapOf(
            "en" to setOf("of", "a", "an", "as", "at", "by", "do", "go", "he", "if",
                "in", "is", "it", "me", "my", "no", "on", "or", "so", "to", "up", "us", "we"),
            "es" to setOf("de", "la", "el", "los", "las", "un", "una", "y", "a", "al",
                "en", "con", "sin", "por", "para", "su", "lo", "es", "del", "e"),
            "fr" to setOf("de", "la", "le", "les", "un", "une", "et", "à", "au", "du",
                "des", "en", "avec", "sur", "son", "et", "au", "sa", "ses", "ne"),
            "de" to setOf("der", "die", "das", "im", "in", "an", "zu", "mit", "auf", "um",
                "es", "er", "ein", "eine", "ohne", "von"),
            "it" to setOf("di", "il", "lo", "la", "le", "del", "della", "delle", "dei",
                "degli", "e", "ed", "a", "ai", "al", "alla", "alle", "agli", "con", "coi",
                "col", "da", "dal", "dalla", "per", "su", "sul", "sulla", "gli", "una",
                "uno", "un", "nel", "nella", "ne", "no", "non", "o", "ma", "che", "piu"),
            "pt" to setOf("de", "da", "do", "e", "o", "a", "em", "no", "na", "um",
                "uma", "com", "sem", "para", "por", "à", "as", "os", "no"),
        )

        /** Section titles, in the scripts the app reads. */
        val LATIN_SECTIONS = setOf(
            "starter", "starters", "appetizer", "appetizers", "main", "mains", "dessert", "desserts",
            "sweet", "sweets", "drink", "drinks", "beverage", "beverages", "juice", "juices",
            "cocktail", "cocktails", "soup", "soups", "salad", "salads", "pasta", "pizza", "sushi",
            "breakfast", "lunch", "dinner", "brunch", "special", "specials", "side", "sides",
            "rice", "noodles", "seafood", "meat", "wine", "beer", "tea", "coffee", "water",
            "entrante", "entrantes", "entrada", "entradas", "primero", "primeros", "segundo",
            "segundos", "postre", "postres", "bebida", "bebidas",
            "entree", "entrees", "plat", "plats", "boisson", "boissons", "fromage", "fromages",
            "antipasto", "antipasti", "primo", "primi", "secondo", "secondi", "dolce", "dolci",
            "bevanda", "bevande", "vorspeise", "vorspeisen", "hauptgericht",
            "hauptgerichte", "beilage", "beilagen", "getrank", "getranke", "primi piatti",
            "prato", "pratos", "sobremesa", "sobremesas", "petisco", "petiscos", "vinho", "vinhos",
            "cerveja", "cervejas", "sopa", "sopas", "salada", "saladas", "principais", "couvert",
        )

        /** Words that make a section title: "Side orders", "Soup of the day". */
        val SECTION_QUALIFIERS = setOf(
            "orders", "order", "menu", "plates", "plate", "course", "courses", "of", "the", "day",
            "de",
        )

        /** Every word a section title is made of. */
        val SECTION_WORDS = LATIN_SECTIONS + SECTION_QUALIFIERS

        /** Size markers printed next to a dish name. */
        val SIZE_MARKERS = setOf("m", "l", "s", "xl", "ll", "ms", "reg", "regular")

        /** Words that only modify a dish, never name one. */
        val MODIFIER_WORDS = setOf(
            "extra", "free", "size", "large", "small", "hot", "cold", "spicy", "half", "double",
            "single", "double", "plain", "only", "big", "mini",
        )
        val CJK_SECTIONS = listOf(
            "前菜", "単品", "定食", "丼", "揚物", "串焼", "刺身", "煮物", "鍋物", "麺類", "冷製", "温製",
            "凉拌", "热菜", "汤类", "主食", "甜点", "饮料", "特色", "菜单",
            "مقبلات", "حلويات", "مشروبات",
        )

        val LATIN_ES = listOf("entrada", "plato", "postre", "menú", "bebida", "tapas", "ración")
        val LATIN_FR = listOf("entrée", "entree", "plat", "dessert", "boisson", "carte", "formule")
        val LATIN_IT = listOf("antipasto", "primo", "secondo", "dolce", "menù", "bevanda")
        val LATIN_DE = listOf("vorspeise", "hauptgericht", "beilage", "dessert", "speisekarte", "getränk")
        val LATIN_PT = listOf("entrada", "prato", "sobremesa", "bebida", "cardápio")
        val LATIN_TR = listOf("başlangıç", "ana yemek", "tatlı", "içecek")
        val LATIN_VI = listOf("khai vị", "món chính", "món ngọt", "đồ uống")

        /** The Arabic script block: Arabic, Persian and Urdu menus all live here. */
        val ARABIC_BLOCK = 0x0600..0x06FF
    }
}
