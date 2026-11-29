package eat.nomad.app.ai

import eat.nomad.app.translate.PhraseTranslator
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
 * The AI stays the primary path (it translates, explains and groups dishes);
 * this path keeps the traveller's scan usable when the cloud is out of reach.
 */
class LocalMenuDecoder(private val translator: PhraseTranslator) {

    /**
     * The decoded menu plus, for every dish, the OCR line it came from — the
     * offline path knows exactly which line printed which dish, so the overlay
     * box is that line, not a fuzzy re-match of the name — and whether the
     * line is a dish to order or a section title to translate in place.
     */
    data class Result(val menu: DecodedMenu, val lineIndex: List<Int>, val kinds: List<String>)

    /** How far a word stacked under another may sit from it, in pixels. */
    private var stackGap = 46

    /** How far a dish name may sit above its price, in pixels. */
    private var priceGap = 46

    /** The height of the body text: a line printed bigger is a heading. */
    private var bodyHeight = 24

    /** Prints what the decoder reads, step by step. */
    var trace = false

    suspend fun decode(page: MenuPage): Result {
        val lang = detectLanguage(page)
        val pageHeight = page.height
        stackGap = (pageHeight * STACK_GAP_RATIO).toInt().coerceAtLeast(12)
        priceGap = (pageHeight * PRICE_GAP_RATIO).toInt().coerceAtLeast(36)
        val heights = page.lines.flatMap { it.words }.map { it.box.height() }.sorted()
        bodyHeight = if (heights.isEmpty()) 24 else heights[heights.size / 2]
        val entries = readEntries(page.lines)
        if (entries.isEmpty()) {
            return Result(
                DecodedMenu(menuLanguage = lang, restaurantContext = "", dishes = emptyList(), sections = emptyList()),
                emptyList(),
                emptyList(),
            )
        }

        // The printed title names the place; the dish list starts below it.
        val (title, titleLines) = titleBlock(entries, pageHeight)
        val dishLines = entries.withIndex()
            .filter { it.index !in titleLines && it.value.name.isNotEmpty() }
            .map { it.value }

        val names = dishLines.map { it.name }.distinct()
        val english = if (lang == "en") emptyMap() else translateAll(names, lang)

        val dishes = dishLines.map { entry ->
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
            lineIndex = dishLines.map { it.line },
            kinds = dishLines.map { it.kind },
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
    private class Token(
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
    ) {
        val isPriceOnly: Boolean get() = price != null && rest.isEmpty()
        val isName: Boolean get() = price == null
    }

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
    )

    /** Reads every word of the photo and works out what each one is. */
    private fun readEntries(lines: List<PageLine>): List<Entry> {
        val tokens = tokens(lines)
        if (tokens.isEmpty()) return emptyList()

        val used = HashSet<Int>()
        val entries = mutableListOf<Entry>()

        // --- printed notes are not dishes: take them out of the way first ---
        for (row in clusterRows(tokens.filter { it.isName })) {
            // The words of a printed note ("Free bigger rice and refills")
            // are not a dish: only those words go.
            noteWords(row).forEach { used += it }
        }

        // --- priced entries: a price finds the name printed above it ---
        for (row in clusterRows(tokens.filter { it.isPriceOnly })) {
            // The price printed with the tax ("¥178 ¥195 inc.tax") is the
            // same dish ten percent dearer: it is not a dish of its own.
            val prices = row.sortedBy { it.priceBox.left }.filter { !isTaxDuplicate(it, row) }
            val groups = assignNames(prices, tokens, used)
            if (trace) {
                println("price row y=${row.minOf { it.box.top }}")
                for (price in prices) {
                    val g = groups[price.id].orEmpty()
                    println("   price ${price.price} @${price.priceBox.left}-${price.priceBox.right} <- ${g.joinToString(" ") { it.text }}")
                    g.forEach { println("        ${it.text} [${it.box.left},${it.box.top},${it.box.right},${it.box.bottom}]") }
                }
            }
            for (price in prices) {
                val group = groups[price.id].orEmpty()
                if (group.isEmpty()) continue
                val name = cleanGroup(clean(group.joinToString(" ") { it.text })) ?: continue
                if (!plausibleName(name) || name.lowercase() in NOISE) continue
                // A heading is never the name of a dish, but a dish printed in
                // big letters (the signature set of the place) still is.
                if (isDisplay(group) && price.price.isNullOrEmpty()) continue
                // Only a real dish claims its words.
                group.forEach { used += it.id }
                entries += Entry(name, price.price.orEmpty(), "dish", group.first().line, group.first().box.top)
            }
        }

        // --- unpriced entries: names and section titles ---
        val free = tokens.filter { it.isName && it.id !in used && !isGarbage(it.text) }
        for (group in nameGroups(free)) {
            val raw = clean(group.joinToString(" ") { it.text })
            if (trace) {
                println("free group: $raw")
                group.forEach { println("      ${it.text} [${it.box.left},${it.box.top},${it.box.right},${it.box.bottom}] h=${it.box.height()}") }
            }
            val name = cleanGroup(raw) ?: continue
            if (!plausibleName(name)) continue
            if (name.lowercase() in NOISE) continue
            val kind = if (isSectionTitle(name) || isDisplay(group)) "heading" else "dish"
            entries += Entry(name, "", kind, group.first().line, group.first().box.top)
        }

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
            val symbol = price.takeWhile { !it.isDigit() && it != '.' && it != ',' }
            if (symbol.isEmpty()) continue
            counts[symbol] = (counts[symbol] ?: 0) + 1
        }
        return counts.maxByOrNull { it.value }?.key ?: ""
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
    private fun tokens(lines: List<PageLine>): List<Token> {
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

        // A price printed without its currency sign ("128" under a row of
        // prices): the row it stands in is a row of prices, so it is one too.
        val priceRows = clusterRows(out.filter { it.price != null })
        for (token in out.filter { it.price == null && BARE_PRICE.matches(it.text.trim()) }) {
            val band = priceRows.firstOrNull { row ->
                val box = union(row)
                verticalOverlap(box, token.box) >= 0.5 * min(box.height(), token.box.height())
            } ?: continue
            if (band.isEmpty()) continue
            val at = out.indexOf(token)
            out[at] = Token(
                token.id, token.text, token.box, token.line,
                symbol + token.text.trim(), token.box, "",
            )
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
        return out.filter { it.price != null || (it.id !in inherited && !isNoiseToken(it.rest)) }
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
        if (t.length <= 2 && t.all { it.isLetter() } && t !in SHORT_WORDS) return true
        return false
    }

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
            it.isName && it.id !in used &&
                it.box.bottom <= column.top + NAME_TOLERANCE &&
                column.top - it.box.bottom <= priceGap
        }
        val beside = tokens.filter {
            it.isName && it.id !in used &&
                it.box.right <= column.left + 2 &&
                verticalOverlap(it.box, column) >= 0.3 * min(it.box.height(), column.height())
        }
        return over + beside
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
    private fun label(price: Token, names: List<Token>, all: List<Token>, used: Set<Int>): List<Token> {
        val column = price.priceBox
        val over = names.filter {
            it.box.bottom <= column.top + NAME_TOLERANCE &&
                column.top - it.box.bottom <= priceGap
        }

        // The words printed right over the price.
        val anchor = over.filter { horizontalOverlap(it.box, column) > 0 }
        if (anchor.isNotEmpty()) {
            // The word that sits right over the price: the one that covers it
            // best and is printed closest above it.
            val word = anchor.maxByOrNull {
                horizontalOverlap(it.box, column) - verticalDistance(it.box, column)
            } ?: return emptyList()
            // The OCR makes up words now and then ("bhn"): they are not part
            // of a dish name.
            val segment = segmentOf(over, word).filter { !isGarbage(it.text) }
            if (segment.isEmpty()) return emptyList()
            if (trace) println("      anchor ${price.price}: ${word.text} ${word.box} seg=${segment.joinToString(" ") { it.text }}")
            return grow(segment, all, used)
        }

        // The words printed beside the price, on its own line.
        val beside = names.filter {
            it.box.right <= column.left + 2 &&
                verticalOverlap(it.box, column) >= 0.3 * min(it.box.height(), column.height())
        }
        if (trace) println("      beside ${price.price}: ${beside.joinToString(" ") { it.text }}")
        if (beside.isEmpty()) return emptyList()
        val block = besideBlock(beside, column)
        if (block.isEmpty()) return emptyList()
        return grow(block, all, used)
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
                val gap = hgap(union(segment), column)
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
    private fun grow(seed: List<Token>, all: List<Token>, used: Set<Int>): List<Token> {
        val out = seed.toMutableList()
        val taken = out.map { it.id }.toMutableSet()
        val names = all.filter { it.isName }
        var changed = true
        while (changed) {
            changed = false
            val span = union(out)
            for (line in names.groupBy { it.line }.values) {
                for (segment in segmentRow(line.sortedBy { it.box.left })) {
                    // The words of a dish that is already on the menu are
                    // not taken a second time.
                    if (segment.any { it.id in taken || it.id in used }) continue
                    // A segment that starts with a quantity ("2 pieces of
                    // ...") is a dish of its own, not the continuation of the
                    // name above it.
                    if (startsItem(segment)) continue
                    val words = segment.filter { !isGarbage(it.text) }
                    if (words.isEmpty()) continue
                    if (words.none { horizontalOverlap(it.box, span) > 0 }) continue
                    val block = union(segment)
                    if (verticalDistance(block, span) > stackGap) continue
                    if (horizontalOverlap(block, span) < min(block.width(), span.width()) * GROW_OVERLAP) continue
                    out += words
                    taken += words.map { it.id }
                    changed = true
                }
            }
        }
        return nameOrder(out)
    }

    /** Does this printed block start a dish of its own? "2 pieces of ...". */
    private fun startsItem(segment: List<Token>): Boolean =
        QUANTITY.containsMatchIn(segment.joinToString(" ") { it.text }.lowercase().trim())

    /**
     * A word the OCR made up: a single letter, or letters with no vowel in
     * them. "bhn" is not a dish.
     */
    private fun isGarbage(text: String): Boolean {
        val word = text.trim()
        if (word.isEmpty()) return true
        if (word == "&") return false
        if (word.length == 1) return true
        val latin = word.filter { it in 'a'..'z' || it in 'A'..'Z' }
        if (latin.isEmpty()) return false
        if (latin.length * 2 < word.length) return false
        return latin.none { it.lowercaseChar() in "aeiouy" }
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
        val groups = mutableListOf<MutableList<Token>>()
        for (row in clusterRows(names)) {
            for (segment in segmentRow(row)) {
                val box = union(segment)
                val host = groups.mapNotNull { group ->
                    val other = union(group)
                    if (verticalDistance(other, box) <= stackGap &&
                        horizontalOverlap(other, box) >= min(other.width(), box.width()) * 0.5
                    ) group.first() else null
                }.firstOrNull()
                if (host != null) {
                    groups.first { it.contains(host) }.addAll(segment)
                } else {
                    groups.add(segment.toMutableList())
                }
            }
        }
        val out = groups.map { group -> readingOrder(group) }
        return out
    }

    /** The words in the order a reader reads them: line by line, left to right. */
    private fun readingOrder(tokens: List<Token>): List<Token> =
        clusterRows(tokens).flatMap { row -> row.sortedBy { it.box.left } }

    /**
     * The words of a name in the order they are printed.
     *
     * The lines of one name are read one after the other, and the words of a
     * line stay together: a name printed on two lines is not a jumble of the
     * words of both.
     */
    private fun nameOrder(tokens: List<Token>): List<Token> =
        tokens.groupBy { it.line }
            .values
            .sortedBy { line -> line.minOf { it.box.top } }
            .flatMap { line -> line.sortedBy { it.box.left } }

    /** The box that holds every one of these words. */
    private fun union(tokens: List<Token>): Box = Box(
        tokens.minOf { it.box.left },
        tokens.minOf { it.box.top },
        tokens.maxOf { it.box.right },
        tokens.maxOf { it.box.bottom },
    )

    /** The box that holds every one of these boxes. */
    private fun unionBoxes(boxes: List<Box>): Box = Box(
        boxes.minOf { it.left },
        boxes.minOf { it.top },
        boxes.maxOf { it.right },
        boxes.maxOf { it.bottom },
    )

    /**
     * A printed line can hold several items side by side. The wide gaps
     * between them tell where one item ends and the next begins.
     */
    private fun segmentRow(row: List<Token>): List<List<Token>> {
        if (row.size <= 1) return listOf(row)
        val width = row.maxOf { it.box.right }
        val gaps = row.zipWithNext { a, b -> max(0, b.box.left - a.box.right) }.sorted()
        if (gaps.isEmpty() || gaps.all { it == 0 }) return listOf(row)
        // The words of one item sit close together; the gap between two items
        // is much wider. The small gaps tell how close two words may be.
        val close = gaps.take(gaps.size / 2 + 1)
        val median = close[close.size / 2]
        val heights = row.map { it.box.height() }.sorted()
        val rowHeight = heights[heights.size / 2]
        val threshold = maxOf(4, minOf(median * 3, (rowHeight * 0.75).toInt()))
        if (trace && row.size > 6) println("      segments: gaps=$gaps threshold=$threshold")
        val segments = mutableListOf<MutableList<Token>>()
        segments.add(mutableListOf(row.first()))
        for (i in 1 until row.size) {
            val gap = row[i].box.left - row[i - 1].box.right
            // An ampersand joins what follows it: it starts a new item.
            val joins = gap <= threshold && row[i].text.trim() != "&"
            if (!joins) segments.add(mutableListOf())
            segments.last() += row[i]
        }
        return segments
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

    /** The gap between two boxes: zero when they touch or overlap. */
    private fun verticalDistance(a: Box, b: Box): Int =
        max(0, max(b.top - a.bottom, a.top - b.bottom))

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
        if (n.length < 2 || n.length > 60) return false
        if (TIME.containsMatchIn(n)) return false
        // "1 piece of Extra Fried Chicken" is a size, not a dish to order.
        if (n.first().isDigit()) return false
        val letters = n.count { it.isLetter() }
        if (letters < 2) return false
        // Digits louder than letters: a price that the OCR mangled, not a dish.
        if (n.count { it.isDigit() } >= letters) return false
        // A digit glued inside a word ("Fo0Q") is a misread, not a dish.
        if (Regex("""\p{L}\d|\d\p{L}""").containsMatchIn(n)) return false
        // A word cut in half by the OCR ("Soft-").
        if (n.endsWith("-") || n.startsWith("-")) return false
        // Description lines ("Ingredient 1, Ingredient 2, Ingredient 3") are not dishes.
        val commas = n.count { it == ',' }
        if (commas >= 3 && n.split(' ').size >= 8) return false
        // A size marker ("M", "L", "XL") is not a dish.
        if (markerOnly(n)) return false
        return true
    }

    /** Trims the punctuation the OCR leaves around a printed name. */
    private fun clean(name: String): String =
        name.trim().trim('(', ')', '[', ']', '.', ',', ';', ':', '"', '\'', '|', '+', '-').trim()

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
        val text = segment.joinToString(" ") { it.text }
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
        text = text.split(' ').takeWhile { it.lowercase() !in NOTE_WORDS }.joinToString(" ").trim()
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
        val words = lower.split(' ', '\t', '·', '|').filter { it.isNotBlank() }
        if (words.isEmpty() || words.size > 3) return false
        return words.all { it in LATIN_SECTIONS || it in SECTION_QUALIFIERS }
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
        val picked = mutableListOf<Int>()
        for ((index, entry) in entries.withIndex()) {
            if (picked.size >= TITLE_LINES) break
            if (entry.top > limit) break
            picked += index
        }
        if (picked.isEmpty()) return "" to emptySet()
        // A first line that already carries a price is a dish, not a title:
        // it stays on the menu, and its name is the name of the place.
        if (entries[picked.first()].price.isNotEmpty()) {
            return entries[picked.first()].name to emptySet()
        }
        val name = picked.joinToString(" ") { entries[it].name }
        return name to picked.toSet()
    }

    // ---------------- language ----------------

    /** Best guess at the menu language: script first, then currency and keywords. */
    private fun detectLanguage(page: MenuPage): String {
        val text = page.text
        return when {
            text.any { it in 'ぁ'..'ゖ' || it in 'ゝ'..'ゟ' } -> "ja"
            text.any { it in '가'..'힯' } -> "ko"
            text.any { it in '一'..'鿿' } -> "zh"
            else -> latinLanguage(text)
        }
    }

    private fun latinLanguage(text: String): String {
        val lower = text.lowercase()
        return when {
            text.contains('€') && LATIN_ES.any { it in lower } -> "es"
            text.contains('€') && LATIN_FR.any { it in lower } -> "fr"
            text.contains('€') && LATIN_IT.any { it in lower } -> "it"
            text.contains('€') && LATIN_DE.any { it in lower } -> "de"
            text.contains('€') -> "es"
            text.contains('£') -> "en"
            text.contains('₹') -> "hi"
            LATIN_PT.any { it in lower } -> "pt"
            LATIN_TR.any { it in lower } -> "tr"
            LATIN_VI.any { it in lower } -> "vi"
            else -> "en"
        }
    }

    private fun isLatin(lang: String) = lang !in setOf("ja", "ko", "zh", "th", "ar", "he", "ru", "el")

    /** On-device translation of the dish names (ML Kit Translate). Best effort. */
    private suspend fun translateAll(names: List<String>, lang: String): Map<String, String> {
        val out = HashMap<String, String>()
        val todo = names.filter { it.isNotBlank() }.distinct().take(MAX_TRANSLATIONS)
        if (todo.isEmpty()) return out
        return runCatching {
            val translated = translator.translateAll(todo, lang, "en")
            todo.forEachIndexed { i, name -> out[name] = translated.getOrNull(i) ?: name }
            out
        }.getOrDefault(out)
    }

    private fun priceNumber(price: String): Double =
        price.filter { it.isDigit() || it == '.' || it == ',' }
            .replace(",", "")
            .toDoubleOrNull() ?: 0.0

    private companion object {
        const val MAX_TRANSLATIONS = 40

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
                """|(?:[MLS]\s*)?[Yy]\s?\d{3}(?=\d{3,})""" +
                """|(?:[MLS]\s*)?[Yy]\s?\d{1,5}(?!\d)""" +
                """|(?:[MLS]\s*)?[Vv]\s?\d{1,5}(?!\d)"""
        )

        /** A price printed without its currency sign: "128". */
        val BARE_PRICE = Regex("""\d{2,4}""")

        /** A price printed with a plus sign: the price of an extra ("+100"). */
        val ADDON_PRICE = Regex("""\+\d{2,5}""")

        val TIME = Regex("""\b\d{1,2}:\d{2}\b""")

        /** Opening hours and tax notes printed on the same line as a dish. */
        val HOURS = Regex("""\d{1,2}\s*[:：]\s*\d{2}\s*[~～\-–]?\s*\d{0,2}\s*[:：]?\s*\d{0,2}""")

        /** Printed words that are never a dish and never a section title. */
        val NOISE = setOf(
            "time", "hours", "open", "closed", "note", "notes", "tax", "service", "total",
            "price", "prices", "tel", "phone", "address", "welcome", "thanks", "cash",
            "allergy", "allergens", "vegetarian", "vegan", "halal",
            "limited", "limited time", "sizes", "size", "bowls",
            // The OCR read the bracket of "[can be changed]" as a letter.
            "lcan", "ican", "lall",
        )

        /**
         * Words that print a badge or a note: what is printed under them
         * belongs to them, not to the dish below.
         */
        val BADGE_WORDS = NOISE - setOf("size", "sizes")

        /** Short words that are real, even when the OCR leaves only two letters. */
        val SHORT_WORDS = setOf("ox", "bb", "pc", "al", "om", "of")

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

        /** The quantity a menu prints in front of a dish ("2 pieces of ..."). */
        val QUANTITY = Regex("""^(\d+\s+)?(pieces?|cups?|slices?|portions?|bowls?|plates?)\s+of\s+""")

        /** Section titles, in the scripts the app reads. */
        val LATIN_SECTIONS = setOf(
            "starter", "starters", "appetizer", "appetizers", "main", "mains", "dessert", "desserts",
            "sweet", "sweets", "drink", "drinks", "beverage", "beverages", "juice", "juices",
            "cocktail", "cocktails", "soup", "soups", "salad", "salads", "pasta", "pizza", "sushi",
            "breakfast", "lunch", "dinner", "brunch", "special", "specials", "side", "sides",
            "rice", "noodles", "seafood", "meat", "wine", "beer", "tea", "coffee", "water",
            "entrante", "entrantes", "entrada", "entradas", "primero", "primeros", "segundo",
            "segundos", "postre", "postres", "bebida", "bebidas",
            "entree", "entrees", "plat", "plats", "boisson", "boissons",
            "antipasto", "antipasti", "primo", "primi", "secondo", "secondi", "dolce", "dolci",
            "bevanda", "bevande", "vorspeise", "vorspeisen", "hauptgericht", "beilage", "getrank",
        )

        /** Words that make a section title: "Side orders", "Soup of the day". */
        val SECTION_QUALIFIERS = setOf(
            "orders", "order", "menu", "plates", "plate", "course", "courses", "of", "the", "day",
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
        val LATIN_PT = listOf("entrada", "prato", "sobremesa", "bebida", "cardápio", "menu")
        val LATIN_TR = listOf("başlangıç", "ana yemek", "tatlı", "içecek")
        val LATIN_VI = listOf("khai vị", "món chính", "món ngọt", "đồ uống")
    }
}
