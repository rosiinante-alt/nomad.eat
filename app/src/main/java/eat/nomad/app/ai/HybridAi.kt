package eat.nomad.app.ai

import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.OnDeviceConfig
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.InferenceSource
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.flow.Flow

/**
 * Single gateway to hybrid inference.
 *
 * Every request runs with InferenceMode.PREFER_ON_DEVICE: it uses the on-device
 * Gemini Nano model when the device has one (fully offline, free, private) and
 * transparently falls back to the cloud Gemini model otherwise. The response
 * tells you which backend was used, so the UI can show an offline badge.
 *
 * Usage (structured output, works on both backends):
 *   val answer = MenuDecoder.decode(...)   // or call model().generateObject(...) directly:
 *   val r = HybridAi.model().generateObject(DecodedMenu.firebaseAISchema(), prompt)
 *   val menu: DecodedMenu? = r.getObject()
 *   val usedOnDevice = r.response.inferenceSource == InferenceSource.ON_DEVICE
 */
@OptIn(PublicPreviewAPI::class)
object HybridAi {

    /** Cloud fallback model. Change here to swap (e.g. gemini-2.5-pro). */
    const val CLOUD_MODEL = "gemini-2.5-flash"

    /** Low temperature: translation/structuring tasks want determinism. */
    const val TEMPERATURE = 0.2f

    /** Competition policy: always try Gemini Nano before using Firebase cloud AI. */
    private val INFERENCE_MODE = InferenceMode.PREFER_ON_DEVICE

    /**
     * Creates a hybrid model instance. A fresh instance per call is fine — the
     * on-device runtime is shared via AICore; config is per-instance.
     */
    fun model(maxOutputTokens: Int = 1024): GenerativeModel =
        Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel(
                modelName = CLOUD_MODEL,
                generationConfig = generationConfig {
                    this.maxOutputTokens = maxOutputTokens
                    temperature = TEMPERATURE
                },
                onDeviceConfig = OnDeviceConfig(
                    mode = INFERENCE_MODE,
                    maxOutputTokens = maxOutputTokens,
                    modelOption = com.google.firebase.ai.OnDeviceModelOption.STABLE,
                )
            )

    /**
     * Builds a model that never sends inference to the cloud. Useful for the
     * airplane-mode experience and for verifying the competition's offline path.
     */
    fun offlineModel(maxOutputTokens: Int = 1024): GenerativeModel =
        Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel(
                modelName = CLOUD_MODEL,
                generationConfig = generationConfig {
                    this.maxOutputTokens = maxOutputTokens
                    temperature = TEMPERATURE
                },
                onDeviceConfig = OnDeviceConfig(
                    mode = InferenceMode.ONLY_ON_DEVICE,
                    maxOutputTokens = maxOutputTokens,
                    modelOption = com.google.firebase.ai.OnDeviceModelOption.STABLE,
                )
            )

    /** True when a response came from the offline on-device model. */
    fun isOnDevice(inferenceSource: InferenceSource?): Boolean =
        inferenceSource == InferenceSource.ON_DEVICE
}

/** Observability for the on-device model, surfaced to the UI. */
sealed interface OnDeviceModelState {
    data object Available : OnDeviceModelState
    data object Downloading : OnDeviceModelState
    data object Downloadable : OnDeviceModelState
    data object Unavailable : OnDeviceModelState
}

@OptIn(PublicPreviewAPI::class)
object OnDeviceModel {

    /** Current availability of the on-device model on this device. */
    suspend fun status(): OnDeviceModelState =
        when (com.google.firebase.ai.ondevice.FirebaseAIOnDevice.checkStatus()) {
            com.google.firebase.ai.ondevice.OnDeviceModelStatus.AVAILABLE -> OnDeviceModelState.Available
            com.google.firebase.ai.ondevice.OnDeviceModelStatus.DOWNLOADING -> OnDeviceModelState.Downloading
            com.google.firebase.ai.ondevice.OnDeviceModelStatus.DOWNLOADABLE -> OnDeviceModelState.Downloadable
            else -> OnDeviceModelState.Unavailable
        }

    /**
     * Downloads the on-device model (needs network once). AICore keeps it
     * updated afterwards. Call early in app lifecycle, not on first use.
     */
    fun download(): Flow<Any> =
        com.google.firebase.ai.ondevice.FirebaseAIOnDevice.download()

    /** Loads the model into memory to cut first-inference latency. */
    suspend fun warmUp() {
        runCatching { HybridAi.model().onDeviceExtension?.warmUp() }
    }
}
