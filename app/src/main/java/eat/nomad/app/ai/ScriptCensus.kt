package eat.nomad.app.ai

/**
 * Which writing system a page — or a single word — is really printed in.
 *
 * The first classification rule was "any kana means Japanese", with a scan of
 * the text for one character of each script. One OCR misread was then enough
 * to send a whole Chinese menu to the Japanese recognizer and the Japanese
 * translation model: the menu kept its printed names in the English column,
 * which reads as "this app does not translate".
 *
 * So a menu is classified by a census of its letters instead of by the first
 * stray glyph. A script has to be a real share of what was read — three
 * letters at the very least, and for Japanese the kana have to make up a
 * meaningful fraction of the CJK text, not one misplaced `を` among a page of
 * hanzi.
 *
 * The same census decides which characters belong to the page at all: a kana
 * word on a Chinese menu is a misread, not a dish.
 */
object ScriptCensus {

    /** How the letters of a text are distributed among writing systems. */
    data class Counts(
        val han: Int = 0,
        val hiragana: Int = 0,
        val katakana: Int = 0,
        val hangul: Int = 0,
        val thai: Int = 0,
        val arabic: Int = 0,
        val devanagari: Int = 0,
        val cyrillic: Int = 0,
        val greek: Int = 0,
        val latin: Int = 0,
    ) {
        /** Kana is the one mark that can only be Japanese. */
        val kana: Int get() = hiragana + katakana

        /** The letters read from the CJK scripts, which argue for zh/ja/ko. */
        val cjk: Int get() = han + kana + hangul

        /** Every letter read, whatever its script. */
        val letters: Int get() = cjk + thai + arabic + devanagari + cyrillic + greek + latin
    }

    /** Counts the letters of a text by the writing system they belong to. */
    fun of(text: String): Counts {
        var han = 0
        var hiragana = 0
        var katakana = 0
        var hangul = 0
        var thai = 0
        var arabic = 0
        var devanagari = 0
        var cyrillic = 0
        var greek = 0
        var latin = 0
        for (c in text) {
            when {
                c in '\u4E00'..'\u9FFF' || c in '\u3400'..'\u4DBF' || c in '\uF900'..'\uFAFF' -> han++
                c in '\u3041'..'\u309F' -> hiragana++
                c in '\u30A1'..'\u30FF' || c in '\u31F0'..'\u31FF' || c in '\uFF66'..'\uFF9D' -> katakana++
                c in '\uAC00'..'\uD7AF' || c in '\u1100'..'\u11FF' || c in '\u3130'..'\u318F' -> hangul++
                c in '\u0E00'..'\u0E7F' -> thai++
                c in '\u0600'..'\u06FF' || c in '\u0750'..'\u077F' || c in '\u08A0'..'\u08FF' ||
                    c in '\uFB50'..'\uFDFF' || c in '\uFE70'..'\uFEFF' -> arabic++
                c in '\u0900'..'\u097F' -> devanagari++
                c in '\u0400'..'\u04FF' || c in '\u0500'..'\u052F' -> cyrillic++
                c in '\u0370'..'\u03FF' || c in '\u1F00'..'\u1FFF' -> greek++
                c.isLetter() -> latin++
            }
        }
        return Counts(han, hiragana, katakana, hangul, thai, arabic, devanagari, cyrillic, greek, latin)
    }

    /**
     * The writing system one word is printed in: "han", "kana", "hangul",
     * "thai", "arabic", "devanagari", "cyrillic", "greek" or "latin".
     *
     * Returns null for a word with no letters at all ("250", "——").
     */
    fun unitOf(text: String): String? {
        val c = of(text)
        if (c.letters == 0) return null
        val units = listOf(
            "hangul" to c.hangul,
            "kana" to c.kana,
            "han" to c.han,
            "thai" to c.thai,
            "arabic" to c.arabic,
            "devanagari" to c.devanagari,
            "cyrillic" to c.cyrillic,
            "greek" to c.greek,
            "latin" to c.latin,
        )
        return units.maxByOrNull { it.second }?.first
    }

    /**
     * The language the page is written in, or "latin" when it is one of the
     * Latin-script languages the caller decides by vocabulary.
     *
     * A letter script has to be a real share of the page: three letters at
     * least, so one misread glyph cannot rename the menu's language — and the
     * script has to be what the page is mostly printed in. A menu written in
     * English with a few Japanese dish names on it is an English menu; the
     * letters that outnumber the CJK ones are the ones the page speaks.
     */
    fun language(text: String): String {
        val c = of(text)
        // Twice the letters of any other script: a menu that prints its dish
        // names in Chinese or Arabic still counts its English glosses, and
        // those must not rename the page.
        val other = maxOf(c.cjk, c.thai, c.arabic, c.devanagari, c.cyrillic, c.greek)
        val latinIsThePage = c.latin >= MIN_LETTERS && c.latin > 2 * other
        return when {
            latinIsThePage -> "latin"
            // Hangul is decisive for a Korean page, but it still has to be a
            // real share of the CJK letters: a Chinese page read by the
            // Korean recognizer returns a few hangul from noise.
            c.hangul >= MIN_LETTERS && c.hangul * KANA_SHARE >= c.cjk -> "ko"
            // Kana has to be more than a stray glyph: Japanese menus mix the
            // two scripts, a Chinese menu read by the Japanese model picks up
            // a few kana by accident.
            c.kana >= MIN_LETTERS && (c.han == 0 || c.kana * KANA_SHARE >= c.han + c.kana) -> "ja"
            c.han >= MIN_LETTERS -> "zh"
            c.thai >= MIN_LETTERS -> "th"
            c.arabic >= MIN_LETTERS -> if (looksUrdu(text)) "ur" else "ar"
            c.devanagari >= MIN_LETTERS -> "hi"
            c.cyrillic >= MIN_LETTERS -> "ru"
            c.greek >= MIN_LETTERS -> "el"
            else -> "latin"
        }
    }

    /**
     * Urdu and Arabic share a script. The letters only Urdu prints — ٹ ڈ ڑ ں
     * ے ھ ہ ک — are what tell a menu in Karachi from one in Cairo.
     */
    fun looksUrdu(text: String): Boolean =
        text.any { it in "\u0679\u0688\u0691\u06BA\u06D2\u06BE\u06C1\u06A9\u06CC" }

    /**
     * The writing systems a menu in this language prints its own words in.
     *
     * A word in another script is a gloss of the dish, a misread, or a note
     * about the menu — never the name of a dish in that language.
     */
    fun unitsOf(lang: String): Set<String> = when (lang) {
        "zh" -> setOf("han")
        "ja" -> setOf("han", "kana")
        "ko" -> setOf("hangul", "han")
        "th" -> setOf("thai")
        "ar", "ur", "fa" -> setOf("arabic")
        "hi" -> setOf("devanagari")
        "ru" -> setOf("cyrillic")
        "el" -> setOf("greek")
        // The Latin languages are told apart by their words, not their
        // letters; any Latin word can belong to any of them.
        else -> setOf("latin")
    }

    /** Three letters are enough to read a script; fewer is one misread glyph. */
    private const val MIN_LETTERS = 3

    /**
     * Kana in a CJK text: at least a tenth of the characters.
     *
     * A Japanese menu that prints dish names in kanji still labels them in
     * kana; a Chinese menu only picks up kana when the OCR misreads a glyph.
     */
    private const val KANA_SHARE = 10
}
