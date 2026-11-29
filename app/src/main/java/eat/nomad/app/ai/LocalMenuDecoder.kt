package eat.nomad.app.ai

import eat.nomad.app.ocr.OcrResult
import eat.nomad.app.translate.PhraseTranslator

/**
 * Offline decoder: ML Kit OCR lines -> the very same DecodedMenu the AI returns.
 *
 * This is the fallback the app takes when the Firebase AI backend cannot answer
 * (App Check token not registered yet, airplane mode, model still downloading).
 * It never invents dishes: every entry is a line that was really printed on the
 * menu, the price is the price printed next to it, and the pill box is that
 * line's own OCR box — so the overlay lands exactly on the printed text.
 *
 * The AI stays the primary path (it translates, explains and groups dishes);
 * this path keeps the traveller's scan usable when the cloud is out of reach.
 */
class LocalMenuDecoder(private val translator: PhraseTranslator) {

    /**
     * The decoded menu plus, for every dish, the OCR line it came from — the
     * offline path knows exactly which line printed which dish, so the overlay
     * box is that line, not a fuzzy re-match of the name.
     */
    data class Result(val menu: DecodedMenu, val lineIndex: List<Int>)

    suspend fun decode(ocr: OcrResult): Result {
        val lang = detectLanguage(ocr)
        val parsed = ocr.lines.mapIndexedNotNull { index, line -> parse(line.text)?.let { index to it } }
        if (parsed.isEmpty()) {
            return Result(
                DecodedMenu(menuLanguage = lang, restaurantContext = "", dishes = emptyList(), sections = emptyList()),
                emptyList(),
            )
        }

        // The first printed line that reads like a title names the place, not a dish.
        val title = restaurantName(parsed.map { it.second })
        val dishLines = parsed.filter { it.second.name != title }

        val names = dishLines.map { it.second.name }.distinct()
        val english = if (lang == "en") emptyMap() else translateAll(names, lang)

        val dishes = dishLines.map { (_, entry) ->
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
                // OCR lines are evidence, not guesses: high enough to order, low enough to be honest.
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
            lineIndex = dishLines.map { it.first },
        )
    }

    // ---------------- parsing ----------------

    /** One printed line: the dish name and the price printed with it. */
    private data class Entry(val name: String, val price: String)

    private fun parse(text: String): Entry? {
        val line = text.trim()
        if (line.length < 2) return null
        if (line.any { it in "₀₁₂₃₄₅₆₇₈₉" }) return null

        val match = PRICE.find(line)
        if (match == null) {
            // No price on the line: it is a dish without a printed price, or a section title.
            if (!plausibleName(line)) return null
            return Entry(line, "")
        }

        val head = line.substring(0, match.range.first).trim().trim('-', '–', '—', '·', '|', ',', ':')
        val tail = line.substring(match.range.last + 1).trim().trim('-', '–', '—', '·', '|', ',', ':')
        val price = match.value.trim()

        // "M ¥498" — the head is a size marker, not the dish: use whatever follows the price.
        val name = when {
            head.isEmpty() -> tail
            markerOnly(head) && tail.isNotEmpty() -> tail
            else -> head
        }
        if (!plausibleName(name)) return null
        return Entry(name, price)
    }

    /** A name worth showing: real words, not a timestamp or a list of ingredients. */
    private fun plausibleName(name: String): Boolean {
        val n = name.trim()
        if (n.length < 2 || n.length > 60) return false
        if (TIME.containsMatchIn(n)) return false
        if (!n.any { it.isLetter() }) return false
        // Description lines ("Ingredient 1, Ingredient 2, Ingredient 3") are not dishes.
        val commas = n.count { it == ',' }
        if (commas >= 3 && n.split(' ').size >= 8) return false
        return true
    }

    /** "M", "L", "S", "XL" — a size or portion marker rather than a dish name. */
    private fun markerOnly(head: String): Boolean =
        head.length <= 2 && head.all { it.isLetterOrDigit() }

    /** The first printed line that reads like a restaurant or menu title. */
    private fun restaurantName(entries: List<Entry>): String =
        entries.firstOrNull { it.price.isEmpty() && it.name.length in 3..40 }?.name.orEmpty()

    // ---------------- language ----------------

    /** Best guess at the menu language: script first, then currency and keywords. */
    private fun detectLanguage(ocr: OcrResult): String {
        val text = ocr.text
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

        /** A price anywhere on the line: symbol first, symbol last, or a code. */
        val PRICE = Regex(
            """(?:\p{Sc}\s?\d[\d.,]*|\d[\d.,]*\s?\p{Sc}|\d[\d.,]*\s?(?:EGP|USD|EUR|GBP|Rs|KRW|JPY|CNY|RMB|RUB|PLN)\b)"""
        )
        val TIME = Regex("""\b\d{1,2}:\d{2}\b""")

        val LATIN_ES = listOf("entrada", "plato", "postre", "menú", "bebida", "tapas", "ración")
        val LATIN_FR = listOf("entrée", "entree", "plat", "dessert", "boisson", "carte", "formule")
        val LATIN_IT = listOf("antipasto", "primo", "secondo", "dolce", "menù", "bevanda")
        val LATIN_DE = listOf("vorspeise", "hauptgericht", "beilage", "dessert", "speisekarte", "getränk")
        val LATIN_PT = listOf("entrada", "prato", "sobremesa", "bebida", "cardápio", "menu")
        val LATIN_TR = listOf("başlangıç", "ana yemek", "tatlı", "içecek")
        val LATIN_VI = listOf("khai vị", "món chính", "món ngọt", "đồ uống")
    }
}
