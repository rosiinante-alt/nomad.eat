package eat.nomad.app.translate

/**
 * The English of common names on a Japanese menu.
 *
 * Japanese is still translated by the on-device phrase model, but that model
 * does not know restaurant shorthand: かっぱ巻 came back as "Pound", 鉄火巻 as
 * "Fuselage" and うなぎ as "Navel". A sushi counter prints the same thirty
 * names on every menu, so the ones that carry meaning are listed here and
 * answered directly; everything the list does not cover still goes to the
 * model.
 *
 * Matching is on the letters of the name, not on words: katakana is folded to
 * hiragana, the long-vowel mark and punctuation are dropped, and the longest
 * listed name inside the printed cells wins. A cell that prints only the
 * checkbox words of an order form (入り, 抜き, あり, なし) is not a dish and
 * has no English at all.
 */
object JapaneseDishes {

    /** Sushi-counter and izakaya names, in the order a menu prints them. */
    private val dishes: List<Pair<String, String>> = listOf(
        "まぐろ" to "Tuna",
        "本鮪" to "Bluefin tuna",
        "中トロ" to "Medium-fatty tuna",
        "大トロ" to "Fatty tuna belly",
        "赤身" to "Lean tuna",
        "サーモン" to "Salmon",
        "イクラ" to "Salmon roe",
        "ウニ" to "Sea urchin",
        "ホタテ" to "Scallop",
        "つぶ貝" to "Whelk",
        "アナゴ" to "Conger eel",
        "うなぎ" to "Eel",
        "蒸しエビ" to "Steamed shrimp",
        "赤エビ" to "Red shrimp",
        "エビ" to "Shrimp",
        "いか" to "Squid",
        "たこ" to "Octopus",
        "カンパチ" to "Amberjack",
        "あじ" to "Horse mackerel",
        "さば" to "Mackerel",
        "たい" to "Sea bream",
        "ひらめ" to "Flounder",
        "かつお" to "Bonito",
        "しらす" to "Baby sardines",
        "たまご" to "Egg",
        "とびこ" to "Flying fish roe",
        "かっぱ巻" to "Cucumber roll",
        "鉄火巻" to "Tuna roll",
        "納豆巻" to "Natto roll",
        "梅しそ巻" to "Plum and shiso roll",
        "山ごぼう巻" to "Burdock roll",
        "お新香巻" to "Pickled radish roll",
        "ネギトロ巻" to "Negitoro roll",
        "トロタク巻" to "Fatty tuna and pickled radish roll",
        "かんぴょう巻" to "Kanpyo gourd roll",
        "太巻き" to "Futomaki thick roll",
        "ワサビ" to "Wasabi",
    )

    /** The words an order form prints beside a box, not a dish. */
    private val formWords = listOf(
        "あり", "なし", "入り", "抜き", "ぬき", "注文", "単品",
        "記入", "ください", "お願いします", "します", "の",
    )

    private val byName: Map<String, String> = dishes.associate { normalize(it.first) to it.second }

    /** The longest listed name, in characters, after normalizing. */
    private val maxName = byName.keys.maxOf { it.length }

    /**
     * The English of [name], or null when the list does not cover it and the
     * phrase model should be asked instead.
     */
    fun translate(name: String): String? {
        val text = normalize(name)
        if (text.length < 2) return null
        byName[text]?.let { return it }
        // A printed cell can hold more than one name ("本鮪 赤身") and the
        // order-form words after them; read the names left to right.
        val words = mutableListOf<String>()
        var covered = 0
        var index = 0
        while (index < text.length) {
            val hit = longestNameAt(text, index)
            if (hit == null) {
                index++
                continue
            }
            words += hit.second
            covered += hit.first.length
            index += hit.first.length
        }
        if (words.isEmpty()) return null
        // Half the printed letters have to be names the list knows; below
        // that the model still has the better answer.
        if (covered.toFloat() / text.length < MIN_COVERED) return null
        return words.distinct().joinToString(", ").replaceFirstChar { it.uppercase() }
    }

    /**
     * Is this line a dish at all?
     *
     * A Japanese dish name is always printed in something more than the words
     * of a checkbox; "あり/なし" and "入り|抜き" are the form's labels.
     */
    fun isFormOnly(name: String): Boolean {
        var text = normalize(name)
        if (text.length < 2) return true
        for (word in formWords.map { normalize(it) }.filter { it.isNotEmpty() }) {
            text = text.replace(word, "")
        }
        return text.length < 2
    }

    /** [text] in the letters the list is written in. */
    private fun normalize(text: String): String = buildString {
        for (c in text) {
            when {
                c in '\u30A1'..'\u30F6' -> append(c - 0x60)
                c == '\u30FC' -> Unit // the long-vowel mark: サーモン is さもん here
                c in '\u3041'..'\u3096' || c in '\u4E00'..'\u9FFF' ||
                    c in '\u3400'..'\u4DBF' -> append(c)
            }
        }
    }

    /** The longest listed name that starts at [index]. */
    private fun longestNameAt(text: String, index: Int): Pair<String, String>? {
        val max = minOf(maxName, text.length - index)
        for (length in max downTo 2) {
            val window = text.substring(index, index + length)
            byName[window]?.let { return window to it }
        }
        return null
    }

    /** Share of the printed letters the list must name before answering. */
    private const val MIN_COVERED = 0.5f
}
