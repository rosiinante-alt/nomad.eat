package eat.nomad.app.translate

import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.tasks.await

/**
 * Wraps ML Kit Translate for offline phrase-level translation.
 * Prioritizes ML Kit offline; Gemini Nano upgrade deferred to future phase.
 */
class PhraseTranslator {

    // Lazy-load translators per language pair; cache them
    private val translators = mutableMapOf<String, Translator>()

    /**
     * Translate a single phrase from source language to English.
     * Returns translated text or the original if translation fails.
     */
    suspend fun translatePhrase(text: String, sourceLanguage: String): String {
        if (text.isBlank()) return text

        val sourceLangCode = sourceLanguageToMlkit(sourceLanguage) ?: return text

        return try {
            val translator = getOrCreateTranslator(sourceLangCode, "en")
            translator.translate(text).await()
        } catch (e: Exception) {
            text
        }
    }

    private fun getOrCreateTranslator(srcLangCode: String, tgtLangCode: String): Translator {
        val key = "$srcLangCode->$tgtLangCode"
        return translators.getOrPut(key) {
            val options = TranslatorOptions.Builder()
                .setSourceLanguage(srcLangCode)
                .setTargetLanguage(tgtLangCode)
                .build()
            Translation.getClient(options)
        }
    }

    private fun sourceLanguageToMlkit(scriptHint: String): String? {
        return when (scriptHint.lowercase()) {
            "latin" -> "es"
            "cyrillic" -> "ru"
            "greek" -> "el"
            "arabic" -> "ar"
            "hebrew" -> "he"
            "devanagari" -> "hi"
            "cjk", "han", "zh" -> "zh"
            "hiragana", "katakana", "ja" -> "ja"
            "hangul", "ko" -> "ko"
            else -> null
        }
    }

    fun close() {
        translators.values.forEach { it.close() }
        translators.clear()
    }
}
