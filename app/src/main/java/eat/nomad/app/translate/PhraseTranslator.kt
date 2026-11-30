package eat.nomad.app.translate

import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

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

    /**
     * Is this language pair already on the phone?
     *
     * A menu scan asks this first: downloading a model mid-scan turns a
     * two-second wait into a minute of nothing, and a traveller standing at a
     * table reads that as a broken app. When the answer is no the scan shows
     * the printed names and the model arrives in the background for next time.
     */
    suspend fun isReady(fromBcp47: String, toBcp47: String): Boolean {
        val from = mlKitLanguage(fromBcp47) ?: return false
        val to = mlKitLanguage(toBcp47) ?: return false
        if (from == to) return true
        return runCatching {
            val model = TranslateRemoteModel.Builder(from).build()
            RemoteModelManager.getInstance().isModelDownloaded(model).await()
        }.getOrDefault(false)
    }

    /**
     * True when ML Kit can translate this language at all.
     *
     * Urdu, Farsi and a few others have no ML Kit dictionary: a menu in one of
     * those languages can never be translated offline, so the caller must keep
     * the printed names and say so instead of pretending.
     */
    fun supported(bcp47: String): Boolean = mlKitLanguage(bcp47) != null

    /**
     * Translates a menu, fetching the pair on the way when it is missing.
     *
     * The first scan in a new language pays for the model (about 30 MB), so
     * every later scan in that language reads in English instantly. [budgetMs]
     * bounds that payment: a slow connection must not hold the scan screen,
     * and a scan that runs out of time keeps its printed names and lets the
     * download finish in the background.
     *
     * Returns null when the pair could not be readied inside the budget.
     */
    suspend fun translateAllWithin(
        texts: List<String>,
        fromBcp47: String,
        toBcp47: String,
        budgetMs: Long,
    ): List<String>? {
        if (texts.isEmpty()) return emptyList()
        val from = mlKitLanguage(fromBcp47) ?: return null
        val to = mlKitLanguage(toBcp47) ?: return null
        if (from == to) return texts
        val options = TranslatorOptions.Builder()
            .setSourceLanguage(from)
            .setTargetLanguage(to)
            .build()
        // No ML Kit context at all (a host JVM, a stripped device): answer
        // "not translated" instead of throwing into the scan.
        val translator = runCatching { Translation.getClient(options) }.getOrNull() ?: return null
        return try {
            withTimeoutOrNull(budgetMs) {
                translator.downloadModelIfNeeded().await()
                texts.map { text -> runCatching { translator.translate(text).await() }.getOrDefault(text) }
            }
        } catch (e: Exception) {
            null
        } finally {
            translator.close()
        }
    }

    /**
     * Fetches a language model for later, outside any waiting traveller.
     *
     * Returns true when the pair is ready afterwards. Called after a scan that
     * had to show untranslated names, so the next menu in that language reads
     * in English.
     */
    suspend fun prepare(fromBcp47: String, toBcp47: String): Boolean {
        val from = mlKitLanguage(fromBcp47) ?: return false
        val to = mlKitLanguage(toBcp47) ?: return false
        if (from == to) return true
        val options = TranslatorOptions.Builder()
            .setSourceLanguage(from)
            .setTargetLanguage(to)
            .build()
        val translator = Translation.getClient(options)
        return try {
            translator.downloadModelIfNeeded().await()
            true
        } catch (e: Exception) {
            false
        } finally {
            translator.close()
        }
    }

    /**
     * Translates a whole menu with a model that is already on the phone.
     *
     * Returns null when the pair is not ready — the caller keeps the printed
     * names rather than waiting for a download it did not ask for.
     */
    suspend fun translateAllIfReady(texts: List<String>, fromBcp47: String, toBcp47: String): List<String>? {
        if (texts.isEmpty()) return emptyList()
        if (!isReady(fromBcp47, toBcp47)) return null
        val from = mlKitLanguage(fromBcp47) ?: return null
        val to = mlKitLanguage(toBcp47) ?: return null
        if (from == to) return texts
        val options = TranslatorOptions.Builder()
            .setSourceLanguage(from)
            .setTargetLanguage(to)
            .build()
        val translator = Translation.getClient(options)
        return try {
            // No download call here: the model is on the phone, or the scan
            // would still be waiting.
            texts.map { text -> runCatching { translator.translate(text).await() }.getOrDefault(text) }
        } finally {
            translator.close()
        }
    }
}
