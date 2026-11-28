package eat.nomad.app.order

import eat.nomad.app.ai.DecodedDish

/**
 * Deterministic, 100% offline order composition — ported from the frontend's
 * data.ts composeOrder(). For supported languages (Japanese first) the order
 * is built from templates with native counters: instant, free, private, and it
 * works on devices without an on-device LLM. The hybrid AI path
 * (ai/OrderComposer) covers every other language.
 */

enum class OrderStyle { POLITE, JUST_DISHES }

data class Segment(val local: String, val romanized: String, val english: String)

/** Japanese generic counters: hitotsu, futatsu, mittsu... (capped at 5, like the frontend). */
private val JP_COUNTERS = listOf("", "ひとつ", "ふたつ", "みっつ", "よっつ", "いつつ")
private val JP_COUNTERS_ROMAN = listOf("", "hitotsu", "futatsu", "mittsu", "yottsu", "itsutsu")

/** Polite Japanese order, split into spoken segments (one per dish). */
fun composeOffline(languageCode: String, items: List<Pair<DecodedDish, Int>>): List<Segment>? {
    if (items.isEmpty()) return null
    return when (languageCode.take(2)) {
        "ja" -> japaneseSegments(items)
        else -> null // no template for this language -> caller uses the hybrid AI path
    }
}

/**
 * Order style applied at the segment level so it works identically for the
 * offline templates and the hybrid AI utterances: "just the dishes" drops the
 * greeting and the closing line (mirrors the frontend's slice(1, -1)).
 */
fun applyStyle(segments: List<Segment>, style: OrderStyle): List<Segment> = when (style) {
    OrderStyle.POLITE -> segments
    OrderStyle.JUST_DISHES ->
        if (segments.size > 2) segments.subList(1, segments.size - 1) else segments
}

private fun japaneseSegments(items: List<Pair<DecodedDish, Int>>): List<Segment> {
    val segments = mutableListOf(
        Segment(
            "すみません、注文をお願いします。",
            "Sumimasen, chūmon o onegai shimasu.",
            "Excuse me, I'd like to order."
        )
    )
    items.forEachIndexed { index, (dish, qty) ->
        val counterIndex = qty.coerceIn(1, 5)
        val last = index == items.lastIndex
        segments += Segment(
            local = "${dish.localName}を${JP_COUNTERS[counterIndex]}${if (last) "。" else "、"}",
            romanized = "${dish.romanized} o ${JP_COUNTERS_ROMAN[counterIndex]}${if (last) "." else ","}",
            english = "$qty × ${dish.englishName}${if (last) "." else ","}"
        )
    }
    segments += Segment("以上でお願いします。", "Ijō de onegai shimasu.", "That's all, thank you.")
    return segments
}

/**
 * Splits an AI-composed utterance into sentence segments so the Speak screen
 * can highlight line-by-line while TTS reads it. Used for languages without
 * offline templates. Falls back to one segment when nothing splits.
 */
fun splitIntoSegments(local: String, romanized: String, english: String): List<Segment> {
    val parts = local.split("(?<=[。．.!？?！])\\s*".toRegex())
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    if (parts.size <= 1) return listOf(Segment(local.trim(), romanized.trim(), english.trim()))
    val romans = splitBySentenceCount(romanized, parts.size)
    val englishes = splitBySentenceCount(english, parts.size)
    return parts.mapIndexed { i, p -> Segment(p, romans[i], englishes[i]) }
}

private fun splitBySentenceCount(text: String, count: Int): List<String> {
    if (count <= 1) return listOf(text.trim())
    val words = text.split(" ").filter { it.isNotBlank() }
    if (words.size < count) return List(count) { if (it == 0) text.trim() else "" }
    val per = words.size / count
    var index = 0
    return List(count) { i ->
        val take = if (i == count - 1) words.size - index else per
        val chunk = words.subList(index, index + take).joinToString(" ")
        index += take
        chunk
    }
}

/**
 * Sum of printed prices, formatted like the menu prints them — ported from
 * order.ts orderTotal(). Null when no item has a plain parseable price.
 */
fun orderTotal(items: List<Pair<DecodedDish, Int>>): String? {
    var sum = 0.0
    var prefix = ""
    var suffix = ""
    var decimal = false
    var any = false
    for ((dish, qty) in items) {
        val text = dish.priceText.trim()
        if (Regex("for", RegexOption.IGNORE_CASE).containsMatchIn(text)) continue
        val match = Regex("^([^\\d]*?)(\\d+(?:[.,]\\d+)?)(.*)$").find(text) ?: continue
        val number = match.groupValues[2].replace(",", ".").toDoubleOrNull() ?: continue
        if (number <= 0.0) continue
        if (!any) {
            prefix = match.groupValues[1].replace("+", "").trim()
            suffix = match.groupValues[3].trim()
        }
        if (match.groupValues[2].contains(".") || match.groupValues[2].contains(",")) decimal = true
        sum += number * qty
        any = true
    }
    if (!any) return null
    val num = if (decimal) {
        String.format(java.util.Locale.US, "%.2f", sum)
    } else {
        Math.round(sum).toString()
    }
    return if (suffix.isBlank()) "$prefix$num" else "$prefix$num $suffix"
}
