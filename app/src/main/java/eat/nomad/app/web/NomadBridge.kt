package eat.nomad.app.web

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.core.content.ContextCompat
import eat.nomad.app.Graph
import eat.nomad.app.MainActivity
import eat.nomad.app.ai.OnDeviceModel
import eat.nomad.app.ai.OnDeviceModelState
import eat.nomad.app.speech.Heard
import eat.nomad.app.speech.OrderSpeaker
import eat.nomad.app.util.PermissionChecks
import eat.nomad.app.visual.OverlayView
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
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

    private val scanJobs = java.util.concurrent.ConcurrentHashMap<String, Job>()

    private val json = Json { encodeDefaults = false }
    private var webViewRef: java.lang.ref.WeakReference<WebView>? = null
    private var overlayViewRef: java.lang.ref.WeakReference<OverlayView>? = null

    @Volatile
    private var modelStatusJson: String = """{"model":"Downloadable"}"""

    private var listenJob: Job? = null

    /** The TTS engine, built on the UI thread in [attach]. */
    @Volatile
    private var speaker: OrderSpeaker? = null

    /** Called by the activity once the WebView exists. */
    fun attach(webView: WebView, overlayView: OverlayView) {
        webViewRef = java.lang.ref.WeakReference(webView)
        overlayViewRef = java.lang.ref.WeakReference(overlayView)
        // TextToSpeech builds a handler, so it has to be created on the UI
        // thread. Building it on the bridge thread leaves the engine mute.
        activity.runOnUiThread { speaker = runCatching { Graph.orderSpeaker(activity) }.getOrNull() }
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
            modelStatusJson = json.encodeToString(ModelStatus(modelName(model)))
            push("model", "\"model\":\"${modelName(model)}\"")
        }
    }

    private fun modelName(state: OnDeviceModelState?): String = when (state) {
        is OnDeviceModelState.Available -> "Available"
        is OnDeviceModelState.Downloading -> "Downloading"
        is OnDeviceModelState.Downloadable -> "Downloadable"
        else -> "Unavailable"
    }

    /**
     * Starts the on-device model download. AICore owns the transfer, so the
     * page gets "Downloading" now and the real state when the flow ends: the
     * phone cannot report a percentage, and pretending to would be a lie.
     */
    @JavascriptInterface
    fun downloadModel(): String {
        push("model", "\"model\":\"Downloading\"")
        Graph.appScope.launch {
            runCatching { OnDeviceModel.download().collect { } }
            refreshModelStatusAsync()
        }
        return """{"pending":true}"""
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
        android.util.Log.d(TAG, "scan() called: id=$id kind=$kind dataUrl.length=${dataUrl.length}")
        val base64 = dataUrl.substringAfter("base64,", dataUrl)
        android.util.Log.d(TAG, "scan() base64 extracted, length=${base64.length}")
        if (base64.isBlank()) {
            return json.encodeToString(ScanPipeline.ScanError(ok = false, error = "No photo was captured — choose a photo or try again."))
        }
        if (base64.length > MAX_SCAN_BASE64_CHARS) {
            return json.encodeToString(
                ScanPipeline.ScanError(ok = false, error = "That image is too large to scan. Choose a smaller photo or crop closer to the menu."),
            )
        }
        val job = Graph.appScope.launch {
            val payload = try {
                val bytes = android.util.Base64.decode(base64, android.util.Base64.DEFAULT)
                android.util.Log.d(TAG, "scan() decoded ${bytes.size} bytes, calling pipeline.scan()")
                val result = withTimeout(SCAN_TIMEOUT_MS) { pipeline.scan(bytes) }
                android.util.Log.d(TAG, "scan() pipeline returned: ok=${result.ok}")
                
                // Wire overlay rendering on successful scan
                if (result is ScanPipeline.ScanOk) {
                    val menuDef = result.menu
                    val boxes = mutableListOf<OverlayView.OverlayBox>()
                    
                    activity.runOnUiThread {
                        val overlayView = overlayViewRef?.get()
                        if (overlayView != null && overlayView.width > 0 && overlayView.height > 0) {
                            val scaleX = overlayView.width.toFloat() / menuDef.w
                            val scaleY = overlayView.height.toFloat() / menuDef.h
                            
                            for (dish in menuDef.dishes) {
                                val box = dish.box
                                val scaledX = (box.x * scaleX).toInt()
                                val scaledY = (box.y * scaleY).toInt()
                                val scaledW = (box.w * scaleX).toInt()
                                val scaledH = (box.h * scaleY).toInt()
                                boxes.add(OverlayView.OverlayBox(
                                    text = dish.englishName,
                                    x = scaledX,
                                    y = scaledY,
                                    w = scaledW,
                                    h = scaledH
                                ))
                            }
                            android.util.Log.d(TAG, "scan() rendering ${boxes.size} overlay boxes")
                            overlayView.setBoxes(boxes)
                        }
                    }
                }
                
                json.encodeToString(result)
            } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                android.util.Log.w(TAG, "scan() timeout, clearing overlay")
                activity.runOnUiThread { overlayViewRef?.get()?.clear() }
                json.encodeToString(ScanPipeline.ScanError(ok = false, error = "Menu reading timed out. Check your connection and try again."))
            } catch (e: ScanException) {
                android.util.Log.e(TAG, "scan() ScanException: ${e.message}", e)
                activity.runOnUiThread { overlayViewRef?.get()?.clear() }
                json.encodeToString(ScanPipeline.ScanError(ok = false, error = e.message ?: "Scan failed"))
            } catch (e: Exception) {
                android.util.Log.e(TAG, "scan failed", e)
                activity.runOnUiThread { overlayViewRef?.get()?.clear() }
                json.encodeToString(ScanPipeline.ScanError(ok = false, error = scanErrorMessage(e)))
            }
            scanJobs.remove(id)
            push("scan-result", "\"id\":\"$id\",\"result\":$payload")
        }
        scanJobs[id] = job
        return """{"id":"$id","pending":true}"""
    }

    @JavascriptInterface
    fun cancelScan(id: String) {
        scanJobs.remove(id)?.cancel()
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
    fun speak(text: String, lang: String, rate: Double, pitch: Double, voice: String): String {
        val id = "tts-${System.nanoTime()}"
        val spoken = lang.ifBlank { "en" }
        android.util.Log.d("NomadBridge", "speak() called: id=$id text=\"${text.take(50)}\", lang=$lang spoken=$spoken rate=$rate voice=$voice")
        activity.runOnUiThread {
            Graph.appScope.launch {
                try {
                    val engine = resolveSpeaker()
                    android.util.Log.d("NomadBridge", "resolveSpeaker() returned: ${if (engine != null) "ready" else "null"}")
                    if (engine != null) {
                        android.util.Log.d("NomadBridge", "Calling engine.speak() for id=$id")
                    }
                    val ok = engine != null &&
                        runCatching { 
                            engine.speak(text, spoken, rate = rate.toFloat(), voiceName = voice)
                        }
                            .onSuccess { result ->
                                android.util.Log.d("NomadBridge", "engine.speak() returned: $result")
                            }
                            .onFailure { e ->
                                android.util.Log.e("NomadBridge", "engine.speak() threw exception", e)
                            }
                            .getOrDefault(false)
                    android.util.Log.d("NomadBridge", "speak() result: ok=$ok")
                    if (ok) {
                        android.util.Log.d("NomadBridge", "Pushing tts-end for id=$id")
                        push("tts-end", "\"id\":\"$id\"")
                    } else {
                        // Tell the page *why* nothing was heard, so Settings can say
                        // "no Spanish voice on this phone" instead of staying silent.
                        val reason = when {
                            engine == null -> {
                                android.util.Log.e("NomadBridge", "engine is null")
                                "engine"
                            }
                            !engine.isLanguageReady(spoken) -> {
                                android.util.Log.e("NomadBridge", "Language $spoken not ready")
                                "no-voice"
                            }
                            else -> {
                                android.util.Log.e("NomadBridge", "engine.speak() returned false for unknown reason")
                                "failed"
                            }
                        }
                        android.util.Log.d("NomadBridge", "Pushing tts-error for id=$id reason=$reason")
                        push("tts-error", "\"id\":\"$id\",\"reason\":\"$reason\"")
                    }
                } catch (e: Exception) {
                    android.util.Log.e("NomadBridge", "Unexpected exception in speak() for id=$id", e)
                    push("tts-error", "\"id\":\"$id\",\"reason\":\"exception\"")
                }
            }
        }
        return id
    }

    @JavascriptInterface
    fun stopSpeak() {
        activity.runOnUiThread {
            runCatching { speaker?.stop() }
        }
    }

    private var onboardingJob: Job? = null

    /**
     * Speaks onboarding demo segments sequentially: each segment is spoken,
     * then a "demo-segment" event fires so the UI can highlight and advance.
     * Returns immediately; the page gets "demo-start" when the first segment
     * begins, "demo-segment" after each completes, and "demo-end" when done.
     */
    @JavascriptInterface
    fun playOnboardingDemo(segmentsJson: String): String {
        android.util.Log.d("NomadBridge", "playOnboardingDemo() called with: $segmentsJson")
        onboardingJob?.cancel()
        val id = "demo-${System.nanoTime()}"
        
        val segments = try {
            json.decodeFromString<List<DemoSegment>>(segmentsJson)
        } catch (e: Exception) {
            android.util.Log.e("NomadBridge", "Failed to parse segments", e)
            push("demo-error", "\"id\":\"$id\",\"reason\":\"parse\"")
            return id
        }
        
        if (segments.isEmpty()) {
            push("demo-end", "\"id\":\"$id\"")
            return id
        }

        onboardingJob = Graph.appScope.launch {
            try {
                push("demo-start", "\"id\":\"$id\",\"count\":${segments.size}")
                val engine = resolveSpeaker()
                if (engine == null) {
                    android.util.Log.e("NomadBridge", "No TTS engine for onboarding demo")
                    push("demo-error", "\"id\":\"$id\",\"reason\":\"engine\"")
                    return@launch
                }

                for ((index, seg) in segments.withIndex()) {
                    try {
                        android.util.Log.d("NomadBridge", "Playing segment $index: ${seg.local.take(50)}")
                        // Fire demo-segment BEFORE speaking so highlighting updates while audio plays
                        push("demo-segment", "\"id\":\"$id\",\"index\":$index")

                        val lang = seg.lang.ifBlank { "en" }
                        val ok = try {
                            engine.speak(seg.local, lang, rate = 1.0f, voiceName = "")
                        } catch (e: Exception) {
                            android.util.Log.e("NomadBridge", "Exception speaking segment $index", e)
                            false
                        }

                        if (ok) {
                            android.util.Log.d("NomadBridge", "Segment $index played successfully")
                        } else {
                            android.util.Log.e("NomadBridge", "Segment $index failed to play")
                            push("demo-error", "\"id\":\"$id\",\"reason\":\"play\",\"index\":$index")
                            break
                        }
                    } catch (e: Exception) {
                        android.util.Log.e("NomadBridge", "Exception in demo loop at segment $index", e)
                        push("demo-error", "\"id\":\"$id\",\"reason\":\"exception\",\"index\":$index")
                        break
                    }
                }
                push("demo-end", "\"id\":\"$id\"")
            } catch (e: Exception) {
                android.util.Log.e("NomadBridge", "Unexpected exception in playOnboardingDemo", e)
                push("demo-error", "\"id\":\"$id\",\"reason\":\"unexpected\"")
            }
        }
        return id
    }

    @JavascriptInterface
    fun stopOnboardingDemo() {
        onboardingJob?.cancel()
        onboardingJob = null
        activity.runOnUiThread {
            runCatching { speaker?.stop() }
        }
    }

    /**
     * TextToSpeech has to be built on the UI thread, so a page call that beats
     * [attach] waits for the engine instead of creating a second, mute one.
     */
    private suspend fun resolveSpeaker(): OrderSpeaker? {
        speaker?.let { return it }
        return withTimeoutOrNull(4_000) {
            while (speaker == null) kotlinx.coroutines.delay(100)
            speaker
        }
    }

    /**
     * Whether the phone can speak a language right now: the engine is up and a
     * voice for it is installed. Settings reads this to offer the voice pack
     * install instead of quietly showing no sound.
     */
    @JavascriptInterface
    fun speechStatus(lang: String): String = try {
        val target = lang.ifBlank { "en" }
        val engine = speaker ?: throw IllegalStateException("speech engine not ready")
        val voice = engine.voices().firstOrNull { it.lang.startsWith(target.take(2), ignoreCase = true) }
        json.encodeToString(SpeechStatus(engine = true, lang = target, ready = engine.isLanguageReady(target), voice = voice?.name))
    } catch (e: Exception) {
        json.encodeToString(SpeechStatus(engine = false, lang = lang, ready = false))
    }

    /** Opens the phone's own TTS settings, where voice packs are installed. */
    @JavascriptInterface
    fun openTtsSettings() {
        activity.runOnUiThread {
            val intents = listOf(
                Intent("com.android.settings.TTS_SETTINGS"),
                Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA),
                Intent(Intent.ACTION_VIEW, Uri.parse("https://support.google.com/accessibility/android/answer/6006983")),
            )
            for (intent in intents) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (runCatching { activity.startActivity(intent) }.isSuccess) return@runOnUiThread
            }
            android.util.Log.w(TAG, "No TTS settings intent responded on this device")
        }
    }

    // ---------------- language packs ----------------

    /**
     * Fetches the translation model for one language (ML Kit, ~30 MB) so a trip
     * pack is on disk before the flight. Progress is not reported by the model
     * manager, so the page shows a pending state and waits for the event.
     */
    @JavascriptInterface
    fun downloadPack(lang: String, wifiOnly: Boolean): String {
        val target = lang.ifBlank { "en" }
        
        // If Wi-Fi only is enabled, check if we're on Wi-Fi before fetching
        if (wifiOnly) {
            val isWifi = isCurrentlyOnWifi()
            if (!isWifi) {
                // Report "waiting" to indicate the user is on cellular but Wi-Fi only is enabled
                push("pack", "\"lang\":\"$target\",\"status\":\"waiting\"")
                return """{"lang":"$target","pending":false,"waiting":true}"""
            }
        }
        
        Graph.appScope.launch {
            val ok = runCatching { Graph.phraseTranslator.translate("menu", "en", target) }.getOrNull() != null
            push("pack", "\"lang\":\"$target\",\"status\":\"${if (ok) "ready" else "failed"}\"")
        }
        return """{"lang":"$target","pending":true}"""
    }
    
    private fun isCurrentlyOnWifi(): Boolean {
        return try {
            val manager = activity.getSystemService(ConnectivityManager::class.java)
            val network = manager.activeNetwork ?: return false
            val caps = manager.getNetworkCapabilities(network) ?: return false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        } catch (e: Exception) {
            false
        }
    }

    @JavascriptInterface
    fun voices(): String = try {
        json.encodeToString((speaker?.voices() ?: emptyList()).map {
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

    // ---------------- diagnostics ----------------

    /**
     * Returns TTS engine diagnostics: package name, brand, voice counts.
     * Safe to call on any thread and never throws. Use for crash reports
     * or the debug info panel to understand device-specific TTS setup.
     */
    @JavascriptInterface
    fun ttsDiagnostics(): String = try {
        val diag = speaker?.engineDiagnostics()
        json.encodeToString(diag ?: OrderSpeaker.EngineDiagnostics(null, false, 0, 0, "unknown"))
    } catch (e: Exception) {
        json.encodeToString(OrderSpeaker.EngineDiagnostics(null, false, 0, 0, "unknown"))
    }

    /**
     * Returns permission and hardware capability status: which permissions are
     * granted, which hardware is present. Safe to call on any thread and never
     * throws. Use for the debug panel or to decide which features to show.
     */
    @JavascriptInterface
    fun capabilityStatus(): String = try {
        val status = PermissionChecks.capabilityStatus(activity)
        json.encodeToString(status)
    } catch (e: Exception) {
        json.encodeToString(PermissionChecks.CapabilityStatus(false, false, false, false, false))
    }

    // ---------------- misc ----------------

    @JavascriptInterface
    fun deleteAllMenus() {
        Graph.appScope.launch {
            try {
                Graph.menuDao.deleteAll()
                android.util.Log.i(TAG, "Deleted all menus from Room DB")
            } catch (e: Exception) {
                android.util.Log.e(TAG, "Failed to delete all menus", e)
            }
        }
    }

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
    private data class SpeechStatus(val engine: Boolean, val lang: String, val ready: Boolean, val voice: String? = null)

    @Serializable
    private data class VoiceJson(val name: String, val lang: String, val localService: Boolean)

    @Serializable
    private data class DemoSegment(val local: String, val lang: String)

    private companion object {
        const val TAG = "NomadBridge"
        const val MAX_SCAN_BASE64_CHARS = 18_000_000
        const val SCAN_TIMEOUT_MS = 90_000L

    }
}
