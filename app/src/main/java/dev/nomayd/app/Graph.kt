package dev.nomayd.app

import android.content.Context
import androidx.room.Room
import dev.nomayd.app.ai.MenuDecoder
import dev.nomayd.app.ai.OnDeviceModel
import dev.nomayd.app.ai.OrderComposer
import dev.nomayd.app.ai.ReplyInterpreter
import dev.nomayd.app.data.MenuDao
import dev.nomayd.app.data.NomaydDatabase
import dev.nomayd.app.ocr.MenuTextRecognizer
import dev.nomayd.app.speech.OrderSpeaker
import dev.nomayd.app.speech.WaiterListener
import dev.nomayd.app.translate.PhraseTranslator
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

    lateinit var menuDao: MenuDao
        private set

    val menuDecoder = MenuDecoder()
    val orderComposer = OrderComposer()
    val replyInterpreter = ReplyInterpreter()
    val ocr = MenuTextRecognizer()
    val phraseTranslator = PhraseTranslator()

    private var speaker: OrderSpeaker? = null
    private var listener: WaiterListener? = null

    fun init(context: Context) {
        appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        menuDao = Room.databaseBuilder(context, NomaydDatabase::class.java, "nomayd.db")
            .fallbackToDestructiveMigration()
            .build()
            .menuDao()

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
