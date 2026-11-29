package eat.nomad.app.ai

import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.OnDeviceConfig
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.InferenceSource
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.RequestOptions
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.flow.Flow
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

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
    const val CLOUD_MODEL = CloudModelPolicy.CURRENT

    /**
     * The cloud models, in the order they are tried.
     *
     * Google retires models, and a retired model answers with an error
     * instead of a menu. The next name on the list is then the one that
     * answers, so a menu is never lost to a change of the model catalogue.
     */
    val CLOUD_MODELS: List<String> get() = CloudModelPolicy.NAMES

    /** Low temperature: translation/structuring tasks want determinism. */
    const val TEMPERATURE = 0.2f

    /**
     * The most the on-device model is asked to write.
     *
     * The on-device model has a small window of its own; the cloud has a
     * large one. A long menu is written by the cloud, a short one by the
     * phone, and neither is asked for more than it can hold.
     */
    const val ON_DEVICE_MAX_TOKENS = 3072

    /**
     * The most the cloud model is asked to write.
     *
     * A menu of fifteen dishes, each with a name, a description and an
     * English translation, is more text than 3k tokens hold — the model
     * stops mid-menu and the answer is lost. The cloud has room, so it is
     * asked for the room the answer needs.
     */
    const val CLOUD_MAX_TOKENS = 8192

    /**
     * The room asked for when even that was not enough.
     *
     * A very long menu — a wall of dishes, each with its own description —
     * can need more than 8k tokens. The same question with a wider window
     * answers, so the window is widened once before the scan gives up.
     */
    const val CLOUD_RETRY_MAX_TOKENS = 16384

    /**
     * How long the cloud may take to answer.
     *
     * The SDK gives a request three minutes by default, which a long menu
     * on a slow phone can use up. The scan waits longer than that on
     * purpose: the page tells the traveller that the menu is being read, and
     * a menu that arrives late is worth more than a menu that never does.
     */
    val REQUEST_TIMEOUT: Duration = 300.seconds

    /** Competition policy: always try Gemini Nano before using Firebase cloud AI. */
    private val INFERENCE_MODE = InferenceMode.PREFER_ON_DEVICE

    /**
     * Creates a hybrid model instance. A fresh instance per call is fine — the
     * on-device runtime is shared via AICore; config is per-instance.
     */
    fun model(maxOutputTokens: Int = 1024): GenerativeModel =
        model(CLOUD_MODEL, maxOutputTokens)

    /** A model of a given name — the catalogue moves, the menu must not. */
    fun model(modelName: String, maxOutputTokens: Int = 1024): GenerativeModel =
        Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel(
                modelName = modelName,
                generationConfig = generationConfig {
                    this.maxOutputTokens = maxOutputTokens
                    temperature = TEMPERATURE
                },
                requestOptions = RequestOptions(timeoutInMillis = REQUEST_TIMEOUT.inWholeMilliseconds),
                onDeviceConfig = OnDeviceConfig(
                    mode = INFERENCE_MODE,
                    maxOutputTokens = maxOutputTokens.coerceAtMost(ON_DEVICE_MAX_TOKENS),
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
