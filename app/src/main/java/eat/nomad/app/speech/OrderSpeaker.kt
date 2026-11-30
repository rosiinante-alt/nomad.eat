package eat.nomad.app.speech

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import java.util.Locale
import kotlin.coroutines.resume

/**
 * Text-to-speech for speaking the composed order aloud.
 *
 * Uses the platform TTS engine. Offline playback works once the user has the
 * target language's offline voice installed (Settings > Accessibility or
 * Google TTS > Offline speech). The UI should check [isLanguageReady].
 */
class OrderSpeaker(context: Context) {

    private var tts: TextToSpeech? = null
    private val ready = MutableStateFlow(false)
    private val appContext = context.applicationContext

    val isReady: StateFlow<Boolean> = ready

    init {
        tts = TextToSpeech(appContext) { status ->
            ready.value = status == TextToSpeech.SUCCESS
        }
    }

    /** Returns true if the engine has a voice for this BCP-47 language. */
    fun isLanguageReady(bcp47: String): Boolean {
        val locale = Locale.forLanguageTag(bcp47)
        val status = tts?.isLanguageAvailable(locale) ?: TextToSpeech.LANG_NOT_SUPPORTED
        return status >= TextToSpeech.LANG_AVAILABLE
    }

    /**
     * Speaks [text] in [bcp47] and suspends until playback finishes.
     * The UI shows the same text on screen while this runs.
     *
     * Returns false when the text could not be spoken (no engine, no voice for
     * the language, or the engine never finished) so the caller can fall back
     * to showing the line on screen.
     */
    suspend fun speak(text: String, bcp47: String, rate: Float = 1.0f, voiceName: String = ""): Boolean {
        val engine = tts ?: return false

        // The engine boots asynchronously; speaking before it is ready silently
        // does nothing, so wait for it first (but never block the UI forever).
        if (!ready.value) {
            val becameReady = withTimeoutOrNull(ENGINE_TIMEOUT_MS) { ready.first { it } }
            if (becameReady != true) return false
        }

        val locale = Locale.forLanguageTag(bcp47)
        val languageStatus = engine.setLanguage(locale)
        if (languageStatus !in setOf(
                TextToSpeech.LANG_AVAILABLE,
                TextToSpeech.LANG_COUNTRY_AVAILABLE,
                TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE
            )
        ) return false
        engine.setSpeechRate(rate)
        // The voice picker names a specific engine voice; setLanguage above can
        // reset it, so apply it after and ignore voices this engine rejects.
        if (voiceName.isNotBlank()) {
            val chosen = engine.voices?.firstOrNull { it.name == voiceName }
            if (chosen != null) runCatching { engine.voice = chosen }
        }

        val spoken = withTimeoutOrNull(UTTERANCE_TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                val id = "nomad-eat-${System.nanoTime()}"
                var settled = false
                fun settle(value: Boolean) {
                    if (!settled) {
                        settled = true
                        cont.resume(value)
                    }
                }
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit
                    override fun onDone(utteranceId: String?) {
                        if (utteranceId == id) settle(true)
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        if (utteranceId == id) settle(false)
                    }
                })
                val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
                if (result != TextToSpeech.SUCCESS) settle(false)
                cont.invokeOnCancellation { engine.stop() }
            }
        }
        // A timeout means the engine never reported back: treat it as "not spoken".
        return spoken ?: false
    }

    fun stop() {
        tts?.stop()
    }

    /** Voice inventory for the settings screen / Web Speech polyfill, as plain data. */
    data class VoiceInfo(val name: String, val lang: String, val needsNetwork: Boolean)

    fun voices(): List<VoiceInfo> =
        tts?.voices?.map { VoiceInfo(it.name, it.locale.toLanguageTag(), it.isNetworkConnectionRequired) } ?: emptyList()

    /**
     * Returns the package name of the engine that responded to
     * ACTION_CHECK_TTS_DATA (e.g. "com.google.android.tts",
     * "com.samsung.SMT", "com.xiaomi.mibrain.speech"). Null if no engine
     * replied or PackageManager is unavailable.
     */
    fun defaultEnginePackage(): String? = runCatching {
        val intent = Intent(TextToSpeech.Engine.ACTION_CHECK_TTS_DATA)
        appContext.packageManager
            .queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            .firstOrNull()?.activityInfo?.packageName
    }.getOrNull()

    /**
     * Returns a plain-data snapshot for crash reports and the debug info panel.
     * Nothing here throws — callers may log it freely.
     */
    @Serializable
    data class EngineDiagnostics(
        val enginePackage: String?,
        val engineReady: Boolean,
        val voiceCount: Int,
        val offlineVoiceCount: Int,
        val engineBrand: String,
    )

    fun engineDiagnostics(): EngineDiagnostics {
        val pkg = defaultEnginePackage()
        val brand = when {
            pkg == null                             -> "unknown"
            pkg.contains("google", ignoreCase = true)   -> "google"
            pkg.contains("samsung", ignoreCase = true)  -> "samsung"
            pkg.contains("xiaomi", ignoreCase = true) ||
            pkg.contains("mibrain", ignoreCase = true)  -> "xiaomi"
            pkg.contains("oneplus", ignoreCase = true) ||
            pkg.contains("oppo", ignoreCase = true)     -> "oneplus"
            pkg.contains("amazon", ignoreCase = true)   -> "amazon"
            else                                        -> "other"
        }
        val allVoices  = tts?.voices ?: emptySet()
        val offline    = allVoices.count { !it.isNetworkConnectionRequired }
        Log.d(TAG, "TTS engine=$pkg brand=$brand ready=${ready.value} voices=${allVoices.size} offline=$offline")
        return EngineDiagnostics(
            enginePackage    = pkg,
            engineReady      = ready.value,
            voiceCount       = allVoices.size,
            offlineVoiceCount = offline,
            engineBrand      = brand,
        )
    }

    fun shutdown() {
        tts?.shutdown()
        tts = null
        ready.value = false
    }

    private companion object {
        const val TAG = "OrderSpeaker"
        const val ENGINE_TIMEOUT_MS = 5_000L
        const val UTTERANCE_TIMEOUT_MS = 30_000L
    }
}
