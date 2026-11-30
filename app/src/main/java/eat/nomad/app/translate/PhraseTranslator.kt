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

    private fun sourceLanguageToMlkit(langCode: String): String? {
        // Input is already a language code (en, es, ja, ko, zh, ru, etc.)
        // ML Kit Translate accepts string language codes directly
        return when (langCode.lowercase()) {
            // Map detected language codes to ML Kit language codes
            "en" -> "en"
            "es" -> "es"
            "fr" -> "fr"
            "de" -> "de"
            "it" -> "it"
            "pt" -> "pt"
            "ru" -> "ru"
            "el" -> "el"
            "ar" -> "ar"
            "he" -> "he"
            "hi" -> "hi"
            "ja" -> "ja"
            "ko" -> "ko"
            "zh" -> "zh"
            "th" -> "th"
            "vi" -> "vi"
            else -> null
        }
    }

    fun close() {
        translators.values.forEach { it.close() }
        translators.clear()
    }
}
