package eat.nomad.app.speech

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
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
    private var ttsEnginePackage: String? = null
    private val ready = MutableStateFlow(false)
    private val appContext = context.applicationContext

    val isReady: StateFlow<Boolean> = ready

    init {
        tts = createEngine()
    }

    /**
     * Creates the speech engine.
     *
     * Some OEM engines like Samsung TTS block third-party apps. The Android
     * TextToSpeech framework does NOT automatically fall back to another engine
     * when the default blocks the app—it just fails with ERROR status.
     *
     * Solution: When the default engine fails, query for TTS_SERVICE providers
     * (the actual TTS engines) and bind to the first public one (usually Google TTS).
     */
    private fun createEngine(): TextToSpeech {
        Log.d(TAG, "createEngine() starting with default engine")
        
        return TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts?.defaultEngine
                ready.value = true
                ttsEnginePackage = engine
                Log.d(TAG, "Default TTS engine ready: $engine")
            } else {
                Log.e(TAG, "Default TTS engine failed with status=$status - trying explicit fallback")
                // Default failed (likely blocked). Query for all TTS_SERVICE providers.
                val availableEngines = runCatching {
                    val ttsIntent = android.content.Intent("android.intent.action.TTS_SERVICE")
                    appContext.packageManager.queryIntentServices(
                        ttsIntent,
                        android.content.pm.PackageManager.MATCH_ALL
                    ).mapNotNull { it.serviceInfo?.packageName }.distinct()
                }.getOrNull() ?: emptyList()
                
                Log.d(TAG, "Available TTS service providers: $availableEngines")
                
                // Try Google TTS explicitly (most reliable public engine)
                val googleEngine = availableEngines.firstOrNull { it.contains("google", ignoreCase = true) }
                if (googleEngine != null) {
                    Log.d(TAG, "Attempting explicit fallback to: $googleEngine")
                    tts?.shutdown()
                    tts = createEngineWithPackage(googleEngine)
                } else {
                    Log.e(TAG, "No fallback TTS engine available. Available engines: $availableEngines")
                }
            }
        }
    }
    
    /**
     * Creates a TTS engine bound to a specific package.
     * Used when the default engine blocks the app.
     */
    private fun createEngineWithPackage(enginePackage: String): TextToSpeech {
        Log.d(TAG, "Creating TTS with explicit engine: $enginePackage")
        return TextToSpeech(appContext, { status ->
            if (status == TextToSpeech.SUCCESS) {
                ready.value = true
                ttsEnginePackage = enginePackage
                Log.d(TAG, "Explicit TTS engine ready: $enginePackage")
            } else {
                Log.e(TAG, "Explicit TTS engine $enginePackage failed with status=$status")
            }
        }, enginePackage)
    }

    /**
     * The package of an installed engine that third-party apps may bind to,
     * or null when there is none. Google TTS is the one engine every Android
     * device can install, so it is the one that is worth falling back to.
     * 
     * Note: This method is no longer used since the TextToSpeech framework
     * now handles engine selection automatically.
     */
    private fun publicEnginePackage(): String? {
        val google = "com.google.android.tts"
        if (!isPackageInstalled(google)) return null
        val private = PRIVATE_ENGINES.any { google.contains(it, ignoreCase = true) }
        return if (private) null else google
    }

    private fun isPackageInstalled(pkg: String): Boolean = runCatching {
        appContext.packageManager.getPackageInfo(pkg, 0)
        true
    }.getOrDefault(false)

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
        var engine = tts ?: return false
        Log.d(TAG, "speak() called: text=\"${text.take(50)}\", lang=$bcp47, rate=$rate, voice=$voiceName, engineReady=${ready.value}")

        // The engine boots asynchronously; speaking before it is ready silently
        // does nothing, so wait for it first (but never block the UI forever).
        if (!ready.value) {
            Log.d(TAG, "Engine not ready, waiting up to ${ENGINE_TIMEOUT_MS}ms...")
            val becameReady = withTimeoutOrNull(ENGINE_TIMEOUT_MS) { ready.first { it } }
            if (becameReady != true) {
                Log.e(TAG, "Engine boot timeout or failed; attempting fresh initialization...")
                // Try to reinitialize the engine
                try {
                    tts?.shutdown()
                    tts = createEngine()
                    engine = tts ?: return false
                    val retryReady = withTimeoutOrNull(ENGINE_TIMEOUT_MS) { ready.first { it } }
                    if (retryReady != true) {
                        Log.e(TAG, "Engine reinitialization also failed")
                        return false
                    }
                    Log.d(TAG, "Engine reinitialized successfully")
                } catch (e: Exception) {
                    Log.e(TAG, "Exception during engine reinitialization", e)
                    return false
                }
            } else {
                Log.d(TAG, "Engine became ready")
            }
        }

        val locale = Locale.forLanguageTag(bcp47)
        val languageStatus = engine.setLanguage(locale)
        Log.d(TAG, "setLanguage($bcp47) returned $languageStatus (AVAILABLE=${TextToSpeech.LANG_AVAILABLE}, COUNTRY=${TextToSpeech.LANG_COUNTRY_AVAILABLE}, VAR=${TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE})")
        if (languageStatus !in setOf(
                TextToSpeech.LANG_AVAILABLE,
                TextToSpeech.LANG_COUNTRY_AVAILABLE,
                TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE
            )
        ) {
            Log.e(TAG, "Language $bcp47 not available (status=$languageStatus)")
            return false
        }
        engine.setSpeechRate(rate)
        // The voice picker names a specific engine voice; setLanguage above can
        // reset it, so apply it after and ignore voices this engine rejects.
        if (voiceName.isNotBlank()) {
            val chosen = engine.voices?.firstOrNull { it.name == voiceName }
            Log.d(TAG, "Looking for voice '$voiceName': ${if (chosen != null) "found" else "not found"} among ${engine.voices?.size ?: 0} voices")
            if (chosen != null) runCatching { engine.voice = chosen }.onFailure { Log.e(TAG, "Failed to set voice $voiceName", it) }
        }

        val spoken = withTimeoutOrNull(UTTERANCE_TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                val id = "nomad-eat-${System.nanoTime()}"
                var settled = false
                fun settle(value: Boolean) {
                    if (!settled) {
                        settled = true
                        Log.d(TAG, "Utterance $id settled: $value")
                        cont.resume(value)
                    }
                }
                // Request audio focus so the system routes TTS audio to an audible
                // stream. Without this, Samsung routes TTS to a system stream that may
                // be muted while the music volume is non-zero.
                val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                val focusResult = audioManager?.requestAudioFocus(
                    AudioManager.OnAudioFocusChangeListener { },
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                )
                Log.d(TAG, "Audio focus request result: $focusResult")

                // Pass explicit AudioAttributes so Samsung routes output through
                // STREAM_MUSIC (speaker) rather than a private notification stream.
                val ttsParams = Bundle().apply {
                    putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
                }

                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        Log.d(TAG, "Utterance onStart: $utteranceId")
                    }
                    override fun onDone(utteranceId: String?) {
                        Log.d(TAG, "Utterance onDone: $utteranceId")
                        audioManager?.abandonAudioFocus { }
                        if (utteranceId == id) settle(true)
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        Log.e(TAG, "Utterance onError: $utteranceId")
                        audioManager?.abandonAudioFocus { }
                        if (utteranceId == id) settle(false)
                    }
                })
                val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, ttsParams, id)
                Log.d(TAG, "engine.speak() returned $result (SUCCESS=${TextToSpeech.SUCCESS})")
                if (result != TextToSpeech.SUCCESS) {
                    Log.e(TAG, "engine.speak() failed with code $result")
                    audioManager?.abandonAudioFocus { }
                    settle(false)
                }
                cont.invokeOnCancellation {
                    Log.d(TAG, "Utterance cancelled")
                    audioManager?.abandonAudioFocus { }
                    engine.stop()
                }
            }
        }
        // A timeout means the engine never reported back: treat it as "not spoken".
        if (spoken == null) {
            Log.e(TAG, "Utterance timeout after ${UTTERANCE_TIMEOUT_MS}ms")
            return false
        }
        Log.d(TAG, "speak() returning $spoken")
        return spoken
    }

    fun stop() {
        tts?.stop()
    }

    /** Voice inventory for the settings screen / Web Speech polyfill, as plain data. */
    data class VoiceInfo(val name: String, val lang: String, val needsNetwork: Boolean)

    fun voices(): List<VoiceInfo> =
        tts?.voices?.map { VoiceInfo(it.name, it.locale.toLanguageTag(), it.isNetworkConnectionRequired) } ?: emptyList()

    /**
     * Returns the package name of the engine the phone will actually speak with
     * (e.g. "com.samsung.SMT", "com.google.android.tts", "com.xiaomi.mibrain.speech").
     * Null if no engine is selected or PackageManager is unavailable.
     *
     * The system's own record of the selected engine is the source of truth:
     * querying for CHECK_TTS_DATA returns nothing on Android 16+, because
     * engines stopped publishing that activity, so the intent lookup alone
     * reports "unknown" on exactly the phones that need diagnosing.
     */
    fun defaultEnginePackage(): String? {
        val selected = runCatching {
            Settings.Secure.getString(appContext.contentResolver, Settings.Secure.TTS_DEFAULT_SYNTH)
        }.getOrNull()
        if (!selected.isNullOrBlank() && selected != "null") return selected

        // Fallback for ROMs that leave the setting unset but do publish the activity.
        return runCatching {
            val intent = Intent(TextToSpeech.Engine.ACTION_CHECK_TTS_DATA)
            appContext.packageManager
                .queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
                .firstOrNull()?.activityInfo?.packageName
        }.getOrNull()
    }

    /**
     * The engine this app is actually bound to. It differs from
     * [defaultEnginePackage] when the default is private and the app fell back
     * to a public engine, which is the case on Samsung phones.
     */
    fun boundEnginePackage(): String? = tts?.defaultEngine ?: ttsEnginePackage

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
        val systemDefaultEngine: String? = null,
        val boundEngine: String? = null,
        val usingFallbackEngine: Boolean = false,
    )

    fun engineDiagnostics(): EngineDiagnostics {
        val systemDefault = defaultEnginePackage()
        val bound = boundEnginePackage()
        val pkg = bound ?: systemDefault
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
        val usingFallback = systemDefault != null && bound != null && systemDefault != bound
        
        Log.d(TAG, "TTS diagnostics: systemDefault=$systemDefault bound=$bound brand=$brand ready=${ready.value} voices=${allVoices.size} offline=$offline usingFallback=$usingFallback")
        
        return EngineDiagnostics(
            enginePackage    = pkg,
            engineReady      = ready.value,
            voiceCount       = allVoices.size,
            offlineVoiceCount = offline,
            engineBrand      = brand,
            systemDefaultEngine = systemDefault,
            boundEngine = bound,
            usingFallbackEngine = usingFallback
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
        // OEM engines that do not allow third-party apps to bind.
        // Google TTS is explicitly excluded; it is public and bindable.
        val PRIVATE_ENGINES = listOf(
            "com.samsung.SMT",  // Samsung's private TTS engine
            "com.xiaomi.mibrain.speech",  // Xiaomi's private engine
        )
    }
}
