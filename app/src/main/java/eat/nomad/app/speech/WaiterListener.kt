package eat.nomad.app.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.Locale

/** Events emitted while listening for the waiter's reply. */
sealed interface Heard {
    /** Live partial transcript — show it greyed out. */
    data class Partial(val text: String) : Heard

    /** Final transcript — feed this to ReplyInterpreter. */
    data class Final(val text: String) : Heard

    /** Recognition failed (no speech, mic denied, engine busy...). */
    data class Failed(val code: Int, val message: String) : Heard
}

/**
 * On-device speech recognition for hearing the waiter's reply.
 *
 * Uses the platform SpeechRecognizer with EXTRA_PREFER_OFFLINE and the
 * on-device recognizer where available, so it works without connectivity.
 * The transcript goes to ReplyInterpreter (hybrid AI) for translation.
 */
class WaiterListener(private val context: Context) {

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    /**
     * Starts one listening session in [bcp47] and completes when a final
     * transcript or error arrives. Call from a UI with mic permission granted.
     */
    fun listen(bcp47: String): Flow<Heard> = callbackFlow {
        val recognizer = try {
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else {
                SpeechRecognizer.createSpeechRecognizer(context)
            }
        } catch (error: Throwable) {
            trySend(Heard.Failed(-1, "On-device speech recognition is not available on this phone."))
            close()
            return@callbackFlow
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, bcp47)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onError(error: Int) {
                trySend(Heard.Failed(error, speechErrorText(error, bcp47)))
                close()
            }

            override fun onResults(results: Bundle?) {
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                if (!text.isNullOrBlank()) trySend(Heard.Final(text))
                close()
            }

            override fun onPartialResults(partialResults: Bundle?) {
                partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.let { trySend(Heard.Partial(it)) }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        recognizer.startListening(intent)

        awaitClose {
            recognizer.destroy()
        }
    }

    private fun speechErrorText(code: Int, bcp47: String): String {
        val language = Locale.forLanguageTag(bcp47).displayLanguage.ifBlank { bcp47 }
        return when (code) {
            SpeechRecognizer.ERROR_NO_MATCH -> "I didn't catch that — try again."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is needed to hear the waiter."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "The recogniser is busy — try again in a moment."
            SpeechRecognizer.ERROR_TOO_MANY_REQUESTS -> "Too many requests — try again in a moment."
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                "Speech recognition needs a connection right now."
            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                "The $language speech pack isn't downloaded on this phone yet."
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ->
                "This phone can't recognise $language speech."
            SpeechRecognizer.ERROR_CANNOT_CHECK_SUPPORT ->
                "No speech recognition service is available on this phone."
            ERROR_CANNOT_LISTEN_TO_DOWNLOADED_MODEL ->
                "Download the offline speech model in Settings › Google voice typing."
            else -> "Speech recognition failed (error $code)."
        }
    }

    private companion object {
        /** On-device recognizer: the downloaded model cannot be used. */
        const val ERROR_CANNOT_LISTEN_TO_DOWNLOADED_MODEL = 15
    }
}
