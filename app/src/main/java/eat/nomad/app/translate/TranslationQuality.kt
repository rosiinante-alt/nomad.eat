package eat.nomad.app.translate

import eat.nomad.app.ai.ScriptCensus

/**
 * Did the translator really translate this name?
 *
 * ML Kit answers with the input unchanged when it has no answer: a menu
 * classified as the wrong language, a model that is not on the phone, a
 * line the OCR mangled. Showing that answer in the English column puts the
 * printed word there twice, which is exactly the failure this app must not
 * have — it looks like nothing was translated at all.
 *
 * This gate is deliberately dull: it only asks whether the output is
 * *shaped* like the language the menu asked for, and whether it is more than
 * a copy of the input. It has no opinion about whether "Mapo tofu" is a
 * perfect translation of 麻婆豆腐 — only a human reviewer can judge that —
 * but it can tell a translation from an echo.
 */
object TranslationQuality {

    /** Is the output the input again, barring case, spacing and punctuation? */
    fun isEcho(source: String, translated: String): Boolean =
        normalize(source) == normalize(translated)

    /**
     * Is the output shaped like a translation into a Latin-script language?
     *
     * A menu printed in Chinese, Arabic or Korean asks for English, so its
     * answer has to be written in Latin letters. An answer still in the
     * source's own script was not translated, whatever the model said.
     * A parenthetical native name is allowed: "Mapo tofu (麻婆豆腐)" is
     * English with the printed name kept.
     *
     * For a menu that already prints Latin letters the output only has to
     * read as words: French to English can keep most of its letters.
     */
    fun isShapedLikeTranslation(source: String, translated: String): Boolean {
        val target = translated.trim()
        if (target.isEmpty()) return false
        if (!target.any { it.isLetter() }) return false
        val counts = ScriptCensus.of(target)
        if (counts.letters == 0) return false
        val latinShare = counts.latin.toFloat() / counts.letters
        val sourceUnit = ScriptCensus.unitOf(source)
        return when (sourceUnit) {
            // Any of these read as another language in Latin letters.
            "han", "kana", "hangul", "thai", "arabic", "devanagari", "cyrillic", "greek" -> latinShare >= 0.5f
            // A Latin-script menu keeps Latin letters; a stray glyph from the
            // OCR should not cost a good translation.
            else -> latinShare >= 0.5f
        }
    }

    /**
     * A real translation: different from the input and shaped like the answer
     * language. Cognates ("Paella" for "Paella") are *not* counted here —
     * they are the caller's job, because whether the same word is
     * legitimately the same in both languages depends on the rest of the menu.
     */
    fun isTranslation(source: String, translated: String): Boolean =
        !isEcho(source, translated) && isShapedLikeTranslation(source, translated)

    private fun normalize(text: String): String =
        text.lowercase()
            .map { if (it.isLetterOrDigit()) it else ' ' }
            .joinToString("")
            .split(' ')
            .filter { it.isNotEmpty() }
            .joinToString(" ")
}
