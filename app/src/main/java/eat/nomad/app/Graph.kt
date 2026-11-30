package eat.nomad.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.room.Room
import eat.nomad.app.ai.MenuDecoder
import eat.nomad.app.ai.OnDeviceModel
import eat.nomad.app.ai.OrderComposer
import eat.nomad.app.ai.ReplyInterpreter
import eat.nomad.app.data.MenuDao
import eat.nomad.app.data.NomadEatDatabase
import eat.nomad.app.ocr.ArabicTextRecognizer
import eat.nomad.app.ocr.MenuTextRecognizer
import eat.nomad.app.speech.OrderSpeaker
import eat.nomad.app.speech.WaiterListener
import eat.nomad.app.translate.PhraseTranslator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Minimal dependency container. Swap for Hilt/Koin if the project outgrows it.
 *
 * On construction it kicks off the on-device model check/download in the
 * background (Day-2 rule: get the model ready before first use, not on it).
 */
object Graph {

    lateinit var appScope: CoroutineScope
        private set

    /** Built lazily so Application.onCreate stays cheap and the app shows up fast. */
    val menuDao: MenuDao by lazy {
        Room.databaseBuilder(appContext, NomadEatDatabase::class.java, "nomad_eat.db")
            .fallbackToDestructiveMigration()
            .build()
            .menuDao()
    }

    val menuDecoder = MenuDecoder()
    val orderComposer = OrderComposer()
    val replyInterpreter = ReplyInterpreter()
    val ocr = MenuTextRecognizer()
    val phraseTranslator = PhraseTranslator()

    /** Arabic-script OCR (Tesseract) — ML Kit has no Arabic model. */
    val arabicOcr: ArabicTextRecognizer by lazy { ArabicTextRecognizer(appContext) }

    private var speaker: OrderSpeaker? = null
    private var listener: WaiterListener? = null

    private lateinit var appContext: Context

    fun hasValidatedInternet(): Boolean = runCatching {
        val manager = appContext.getSystemService(ConnectivityManager::class.java)
        val network = manager.activeNetwork ?: return false
        val caps = manager.getNetworkCapabilities(network) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }.getOrDefault(false)

    fun init(context: Context) {
        appContext = context.applicationContext
        appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        // Prepare the on-device model early so offline mode is ready on arrival.
        appScope.launch {
            runCatching { OnDeviceModel.warmUp() }
        }
    }

    fun orderSpeaker(context: Context): OrderSpeaker {
        if (speaker == null) speaker = OrderSpeaker(context.applicationContext)
        return speaker!!
    }

    fun waiterListener(context: Context): WaiterListener {
        if (listener == null) listener = WaiterListener(context.applicationContext)
        return listener!!
    }
}
