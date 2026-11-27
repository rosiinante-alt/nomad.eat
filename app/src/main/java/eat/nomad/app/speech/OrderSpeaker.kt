package eat.nomad.app.speech

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.suspendCancellableCoroutine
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
    private val ready = kotlinx.coroutines.flow.MutableStateFlow(false)

    val isReady: kotlinx.coroutines.flow.StateFlow<Boolean> = ready

    init {
        tts = TextToSpeech(context) { status ->
            ready.value = status == TextToSpeech.SUCCESS
        }
    }

    /** Returns true if the engine has a voice for this BCP-47 language. */
    fun isLanguageReady(bcp47: String): Boolean {
        val locale = Locale.forLanguageTag(bcp47)
        return tts?.isLanguageAvailable(locale) ?: TextToSpeech.LANG_NOT_SUPPORTED >= TextToSpeech.LANG_AVAILABLE
    }

    /**
     * Speaks [text] in [bcp47] and suspends until playback finishes.
     * The UI shows the same text on screen while this runs.
     */
    suspend fun speak(text: String, bcp47: String): Boolean {
        val engine = tts ?: return false
        if (engine.setLanguage(Locale.forLanguageTag(bcp47)) !in setOf(
                TextToSpeech.LANG_AVAILABLE,
                TextToSpeech.LANG_COUNTRY_AVAILABLE,
                TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE
            )
        ) return false

        return suspendCancellableCoroutine { cont ->
            val id = "nomad-eat-${System.nanoTime()}"
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit
                override fun onDone(utteranceId: String?) {
                    if (utteranceId == id) cont.resume(true)
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    if (utteranceId == id) cont.resume(false)
                }
            })
            val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
            if (result != TextToSpeech.SUCCESS) cont.resume(false)
            cont.invokeOnCancellation { engine.stop() }
        }
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.shutdown()
        tts = null
    }
}
