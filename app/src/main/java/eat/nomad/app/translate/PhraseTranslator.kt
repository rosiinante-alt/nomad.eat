package eat.nomad.app.translate

import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.tasks.await

/**
 * Deterministic offline translation for short UI strings (ML Kit Translate).
 *
 * This is the belt-and-suspenders layer next to the LLM: it needs no model
 * creativity, works in airplane mode, and covers 59 languages. Use it for
 * quick phrase lookups and cross-checking; use the hybrid AI for dishes and
 * conversational orders.
 *
 * First use of a language pair downloads its model (~30 MB) once; afterwards
 * it is fully offline.
 */
class PhraseTranslator {

    /** Maps BCP-47 to ML Kit's language codes. Returns null if unsupported. */
    fun mlKitLanguage(bcp47: String): String? = when (bcp47.take(2)) {
        "ar" -> TranslateLanguage.ARABIC
        "zh" -> TranslateLanguage.CHINESE
        "cs" -> TranslateLanguage.CZECH
        "da" -> TranslateLanguage.DANISH
        "nl" -> TranslateLanguage.DUTCH
        "en" -> TranslateLanguage.ENGLISH
        "fi" -> TranslateLanguage.FINNISH
        "fr" -> TranslateLanguage.FRENCH
        "de" -> TranslateLanguage.GERMAN
        "el" -> TranslateLanguage.GREEK
        "he" -> TranslateLanguage.HEBREW
        "hi" -> TranslateLanguage.HINDI
        "hu" -> TranslateLanguage.HUNGARIAN
        "id" -> TranslateLanguage.INDONESIAN
        "it" -> TranslateLanguage.ITALIAN
        "ja" -> TranslateLanguage.JAPANESE
        "ko" -> TranslateLanguage.KOREAN
        "no" -> TranslateLanguage.NORWEGIAN
        "pl" -> TranslateLanguage.POLISH
        "pt" -> TranslateLanguage.PORTUGUESE
        "ru" -> TranslateLanguage.RUSSIAN
        "es" -> TranslateLanguage.SPANISH
        "sv" -> TranslateLanguage.SWEDISH
        "th" -> TranslateLanguage.THAI
        "tr" -> TranslateLanguage.TURKISH
        "vi" -> TranslateLanguage.VIETNAMESE
        else -> null
    }

    suspend fun translate(text: String, fromBcp47: String, toBcp47: String): String? {
        val from = mlKitLanguage(fromBcp47) ?: return null
        val to = mlKitLanguage(toBcp47) ?: return null
        if (from == to) return text
        val options = TranslatorOptions.Builder()
            .setSourceLanguage(from)
            .setTargetLanguage(to)
            .build()
        val translator = Translation.getClient(options)
        return try {
            translator.downloadModelIfNeeded().await()
            translator.translate(text).await()
        } finally {
            translator.close()
        }
    }

    /**
     * Translates many strings with one model load — the offline decoder needs a
     * whole menu at once, and loading the model per line would be wasteful.
     * Returns one result per input, in order; failures fall back to the input.
     */
    suspend fun translateAll(texts: List<String>, fromBcp47: String, toBcp47: String): List<String> {
        if (texts.isEmpty()) return emptyList()
        val from = mlKitLanguage(fromBcp47) ?: return texts
        val to = mlKitLanguage(toBcp47) ?: return texts
        if (from == to) return texts
        val options = TranslatorOptions.Builder()
            .setSourceLanguage(from)
            .setTargetLanguage(to)
            .build()
        val translator = Translation.getClient(options)
        return try {
            translator.downloadModelIfNeeded().await()
            texts.map { text -> runCatching { translator.translate(text).await() }.getOrDefault(text) }
        } catch (e: Exception) {
            texts
        } finally {
            translator.close()
        }
    }
}
