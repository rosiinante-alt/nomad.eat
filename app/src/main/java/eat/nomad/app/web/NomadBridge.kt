package eat.nomad.app.web

import android.Manifest
import android.content.pm.PackageManager
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.core.content.ContextCompat
import eat.nomad.app.Graph
import eat.nomad.app.MainActivity
import eat.nomad.app.ai.OnDeviceModel
import eat.nomad.app.speech.Heard
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * The only door between the Lovable frontend (WebView) and the native
 * capabilities: on-device OCR + AI menu decode, platform TTS with completion
 * events, on-device speech recognition, model status and scan storage.
 *
 * Every method is called from the WebView's JavaScript bridge thread — never
 * touch the UI here without posting to the main thread.
 */
class NomadBridge(private val activity: MainActivity) {

    private val json = Json { encodeDefaults = false }
    private var webViewRef: java.lang.ref.WeakReference<WebView>? = null

    @Volatile
    private var modelStatusJson: String = """{"model":"Downloadable"}"""

    private var listenJob: Job? = null

    /** Called by the activity once the WebView exists. */
    fun attach(webView: WebView) {
        webViewRef = java.lang.ref.WeakReference(webView)
    }

    /** Pushes one event to the page; the shim routes it to speech/STT listeners. */
    fun push(event: String, payloadJson: String) {
        val webView = webViewRef?.get() ?: return
        webView.post {
            webView.evaluateJavascript("window.nomadEvent&&window.nomadEvent({t:\"$event\",$payloadJson})", null)
        }
    }

    fun refreshModelStatusAsync() {
        Graph.appScope.launch {
            val model = runCatching { OnDeviceModel.status() }.getOrNull()
            val name = when (model) {
                is eat.nomad.app.ai.OnDeviceModelState.Available -> "Available"
                is eat.nomad.app.ai.OnDeviceModelState.Downloading -> "Downloading"
                is eat.nomad.app.ai.OnDeviceModelState.Downloadable -> "Downloadable"
                else -> "Unavailable"
            }
            modelStatusJson = json.encodeToString(ModelStatus(name))
            push("model", "\"model\":\"$name\"")
        }
    }

    // ---------------- scan ----------------

    /**
     * Starts a scan and returns straight away: OCR and the AI call take
     * seconds, and a blocking bridge call would freeze the page (and the
     * "Reading dishes…" animation) for the whole time. The result comes back
     * as a "scan-result" event.
     */
    @JavascriptInterface
    fun scan(dataUrl: String, kind: String): String {
        val id = "scan-${System.nanoTime()}"
        val base64 = dataUrl.substringAfter("base64,", dataUrl)
        Graph.appScope.launch {
            val payload = try {
                val bytes = android.util.Base64.decode(base64, android.util.Base64.DEFAULT)
                val result = withTimeout(SCAN_TIMEOUT_MS) { pipeline.scan(bytes) }
                json.encodeToString(result)
            } catch (e: ScanException) {
                json.encodeToString(ScanPipeline.ScanError(ok = false, error = e.message ?: "Scan failed"))
            } catch (e: Exception) {
                android.util.Log.e(TAG, "scan failed", e)
                json.encodeToString(ScanPipeline.ScanError(ok = false, error = scanErrorMessage(e)))
            }
            push("scan-result", "\"id\":\"$id\",\"result\":$payload")
        }
        return """{"id":"$id","pending":true}"""
    }

    /**
     * AI outages (App Check, quota, no connection) deserve a real explanation;
     * anything else keeps the plain "try again" phrasing.
     */
    private fun scanErrorMessage(e: Throwable): String {
        val raw = e.message.orEmpty().lowercase()
        val aiRelated = listOf("app check", "appcheck", "401", "403", "quota", "api key", "not available", "network")
        return if (aiRelated.any { raw.contains(it) }) {
            eat.nomad.app.ai.AiErrors.friendly(e)
        } else {
            "Could not read that menu — try better light and a straighter shot."
        }
    }

    @JavascriptInterface
    fun savedMenus(): String = try {
        json.encodeToString(pipeline.savedMenus())
    } catch (e: Exception) {
        "[]"
    }

    // ---------------- speech: text to voice ----------------

    @JavascriptInterface
    fun speak(text: String, lang: String, rate: Double, pitch: Double): String {
        val speaker = Graph.orderSpeaker(activity)
        val id = "tts-${System.nanoTime()}"
        Graph.appScope.launch {
            val ok = runCatching { speaker.speak(text, lang.ifBlank { "en" }, rate = rate.toFloat()) }.getOrDefault(false)
            if (ok) push("tts-end", "\"id\":\"$id\"") else push("tts-error", "\"id\":\"$id\"")
        }
        return id
    }

    @JavascriptInterface
    fun stopSpeak() {
        runCatching { Graph.orderSpeaker(activity).stop() }
    }

    @JavascriptInterface
    fun voices(): String = try {
        json.encodeToString(Graph.orderSpeaker(activity).voices().map {
            VoiceJson(name = it.name, lang = it.lang, localService = !it.needsNetwork)
        })
    } catch (e: Exception) {
        "[]"
    }

    // ---------------- speech: voice to text ----------------

    @JavascriptInterface
    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(activity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    @JavascriptInterface
    fun requestMicPermission() {
        activity.runOnUiThread { activity.requestMicPermission { granted ->
            push("perm", "\"which\":\"mic\",\"granted\":$granted")
        } }
    }

    @JavascriptInterface
    fun startListen(lang: String): String {
        if (!Graph.waiterListener(activity).isAvailable()) return "unavailable"
        if (!hasMicPermission()) {
            requestMicPermission()
            return "pending"
        }
        listenJob?.cancel()
        listenJob = Graph.appScope.launch {
            val listener = Graph.waiterListener(activity)
            try {
                listener.listen(lang.ifBlank { "en" }).collectLatest { heard ->
                    when (heard) {
                        is Heard.Partial -> push("stt-partial", "\"text\":${json.encodeToString(heard.text)}")
                        is Heard.Final -> push("stt-final", "\"text\":${json.encodeToString(heard.text)}")
                        is Heard.Failed -> push("stt-error", "\"code\":${heard.code},\"message\":${json.encodeToString(heard.message)}")
                    }
                }
            } finally {
                push("stt-end", "\"done\":true")
            }
        }
        return "ok"
    }

    @JavascriptInterface
    fun stopListen() {
        listenJob?.cancel()
        listenJob = null
    }

    // ---------------- misc ----------------

    @JavascriptInterface
    fun modelStatus(): String = modelStatusJson

    @JavascriptInterface
    fun exit() {
        activity.runOnUiThread { activity.moveTaskToBack(true) }
    }

    @JavascriptInterface
    fun log(message: String) {
        android.util.Log.i(TAG, "[web] $message")
    }

    private val pipeline: ScanPipeline by lazy { ScanPipeline(activity.applicationContext) }

    @Serializable
    private data class ModelStatus(val model: String)

    @Serializable
    private data class VoiceJson(val name: String, val lang: String, val localService: Boolean)

    private companion object {
        const val TAG = "NomadBridge"

        /**
         * A scan reads a photo, writes it, reads the text and decodes it.
         * On a fast phone that is seconds; on a slow one it is a minute and
         * more. The timeout is only a net for a scan that will never end, so
         * it is generous: the page shows its own progress meanwhile.
         */
        const val SCAN_TIMEOUT_MS = 420_000L
    }
}
