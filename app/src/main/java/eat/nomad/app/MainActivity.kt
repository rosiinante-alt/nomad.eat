@file:OptIn(ExperimentalMaterial3Api::class)

package eat.nomad.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import eat.nomad.app.ai.AiErrors
import eat.nomad.app.ai.AiSource
import eat.nomad.app.ai.DecodedMenu
import eat.nomad.app.ai.OnDeviceModel
import eat.nomad.app.ai.OnDeviceModelState
import eat.nomad.app.ai.OrderComposer
import eat.nomad.app.ai.PoliteOrder
import eat.nomad.app.data.MenuRecord
import eat.nomad.app.data.demoMenu
import eat.nomad.app.order.OrderStyle
import eat.nomad.app.order.Segment
import eat.nomad.app.order.applyStyle
import eat.nomad.app.order.composeOffline
import eat.nomad.app.order.orderTotal
import eat.nomad.app.order.splitIntoSegments
import eat.nomad.app.ui.ConnectionLabels
import eat.nomad.app.ui.ConnectionMode
import eat.nomad.app.ui.ConnectionStatus
import eat.nomad.app.ui.HomeScreen
import eat.nomad.app.ui.ListenScreen
import eat.nomad.app.ui.MenuScreen
import eat.nomad.app.ui.NetworkWatcher
import eat.nomad.app.ui.OrderScreen
import eat.nomad.app.ui.Screen
import eat.nomad.app.ui.ShowToWaiterScreen
import eat.nomad.app.ui.SpeakScreen
import eat.nomad.app.ui.SpeakUiState
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NomadEatTheme { AppContent() } }
    }
}

@Composable
private fun AppContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val history by Graph.menuDao.observeAll().collectAsState(emptyList())
    val watcher = remember { NetworkWatcher(context) }
    val online by watcher.online.collectAsState()
    val pushedConnection by ConnectionStatus.state.collectAsState()

    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    var menu by remember { mutableStateOf<DecodedMenu?>(null) }
    var answerSource by remember { mutableStateOf<AiSource?>(null) }
    var segments by remember { mutableStateOf<List<Segment>>(emptyList()) }
    var aiOrder by remember { mutableStateOf<PoliteOrder?>(null) }
    var style by remember { mutableStateOf(OrderStyle.POLITE) }
    var selected by remember { mutableStateOf(setOf<Int>()) }
    var quantities by remember { mutableStateOf(mapOf<Int, Int>()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var modelState by remember { mutableStateOf<OnDeviceModelState>(OnDeviceModelState.Unavailable) }
    var languageHint by remember { mutableStateOf("ja") }
    val speakState = remember { SpeakUiState() }

    LaunchedEffect(watcher) {
        watcher.start()
        try {
            kotlinx.coroutines.awaitCancellation()
        } finally {
            watcher.stop()
        }
    }

    LaunchedEffect(Unit) {
        modelState = runCatching { OnDeviceModel.status() }.getOrDefault(OnDeviceModelState.Unavailable)
    }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap: Bitmap? ->
        if (bitmap == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            error = null
            runCatching {
                val text = Graph.ocr.recognize(bitmap, languageHint)
                Graph.menuDecoder.decode(text, languageHint)
            }.onSuccess { result ->
                menu = result.value
                answerSource = result.source
                selected = emptySet()
                quantities = emptyMap()
                segments = emptyList()
                aiOrder = null
                screen = Screen.MENU
                Graph.menuDao.insert(
                    MenuRecord(
                        menuLanguage = result.value.menuLanguage,
                        restaurantContext = result.value.restaurantContext,
                        menuJson = Json.encodeToString(result.value),
                        decodedBy = result.source.name
                    )
                )
            }.onFailure { error = AiErrors.friendly(it) }
            busy = false
        }
    }

    val requestCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) camera.launch(null) else error = "Camera access is needed to read a menu."
    }

    fun scan() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            camera.launch(null)
        } else {
            requestCamera.launch(Manifest.permission.CAMERA)
        }
    }

    fun loadDemo() {
        menu = demoMenu()
        answerSource = AiSource.ON_DEVICE
        selected = emptySet()
        quantities = emptyMap()
        segments = emptyList()
        aiOrder = null
        error = null
        screen = Screen.MENU
    }

    fun openSaved(record: MenuRecord) {
        runCatching { Json.decodeFromString<DecodedMenu>(record.menuJson) }
            .onSuccess {
                menu = it
                answerSource = if (record.decodedBy == AiSource.ON_DEVICE.name) AiSource.ON_DEVICE else AiSource.IN_CLOUD
                selected = emptySet()
                quantities = emptyMap()
                segments = emptyList()
                aiOrder = null
                screen = Screen.MENU
            }
            .onFailure { error = "Could not open this saved menu" }
    }

    fun composeOrder() {
        val decoded = menu ?: return
        val chosen = selected.map { index -> decoded.dishes[index] to (quantities[index] ?: 1) }
        if (chosen.isEmpty()) return
        speakState.reset()
        val offline = composeOffline(decoded.menuLanguage, chosen)
        if (offline != null) {
            // Deterministic, 100% offline composition: no cloud call at all.
            segments = offline
            aiOrder = null
            answerSource = AiSource.ON_DEVICE
            screen = Screen.ORDER
        } else {
            scope.launch {
                busy = true
                error = null
                val languageName = Locale.forLanguageTag(decoded.menuLanguage).displayLanguage
                    .ifBlank { decoded.menuLanguage }
                runCatching {
                    Graph.orderComposer.compose(
                        chosen.map { (dish, qty) ->
                            OrderComposer.SelectedDish(
                                localName = dish.localName,
                                englishName = dish.englishName,
                                quantity = qty,
                                priceText = dish.priceText
                            )
                        },
                        languageName
                    )
                }.onSuccess { result ->
                    aiOrder = result.value
                    segments = splitIntoSegments(
                        result.value.spokenLocal,
                        result.value.spokenRomanized,
                        result.value.spokenEnglish
                    )
                    answerSource = result.source
                    screen = Screen.ORDER
                }.onFailure { error = AiErrors.friendly(it) }
                busy = false
            }
        }
    }

    val styledSegments = applyStyle(segments, style)
    val total = menu?.let { decoded ->
        orderTotal(selected.map { index -> decoded.dishes[index] to (quantities[index] ?: 1) })
    }

    val automaticMode = when {
        !online -> ConnectionMode.OFFLINE
        answerSource == AiSource.ON_DEVICE -> ConnectionMode.ON_DEVICE
        answerSource == AiSource.IN_CLOUD -> ConnectionMode.CLOUD
        modelState is OnDeviceModelState.Available -> ConnectionMode.ON_DEVICE
        else -> ConnectionMode.CLOUD
    }
    val connection = pushedConnection ?: ConnectionLabels.of(automaticMode)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("nomad.eat", fontWeight = FontWeight.Bold) },
                actions = { eat.nomad.app.ui.ConnectionBadge(connection) }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp)) {
            when (screen) {
                Screen.HOME -> HomeScreen(
                    history = history,
                    busy = busy,
                    error = error,
                    modelState = modelState,
                    languageHint = languageHint,
                    onLanguageHint = { languageHint = it },
                    onScan = ::scan,
                    onDemo = ::loadDemo,
                    onOpen = ::openSaved,
                    onDownloadModel = {
                        scope.launch {
                            runCatching { OnDeviceModel.download().collect { } }
                            modelState = runCatching { OnDeviceModel.status() }
                                .getOrDefault(OnDeviceModelState.Unavailable)
                        }
                    }
                )

                Screen.MENU -> menu?.let { decoded ->
                    MenuScreen(
                        menu = decoded,
                        selected = selected,
                        quantities = quantities,
                        source = answerSource,
                        onBack = { screen = Screen.HOME },
                        onToggle = { index ->
                            selected = if (index in selected) selected - index else selected + index
                        },
                        onQuantity = { index, qty -> quantities = quantities + (index to qty.coerceIn(1, 9)) },
                        onOrder = { composeOrder() }
                    )
                }

                Screen.ORDER -> OrderScreen(
                    segments = styledSegments,
                    style = style,
                    total = total,
                    likelyReplies = aiOrder?.likelyReplies ?: emptyList(),
                    busy = busy,
                    error = error,
                    onBack = { screen = Screen.MENU },
                    onStyle = { style = it },
                    onSpeak = { screen = Screen.SPEAK }
                )

                Screen.SPEAK -> SpeakScreen(
                    segments = styledSegments,
                    languageCode = menu?.menuLanguage ?: "ja",
                    state = speakState,
                    onBack = { screen = Screen.ORDER },
                    onShowToWaiter = { screen = Screen.SHOW },
                    onListen = { screen = Screen.LISTEN }
                )

                Screen.SHOW -> ShowToWaiterScreen(
                    local = styledSegments.joinToString(" ") { it.local },
                    romanized = styledSegments.joinToString(" ") { it.romanized },
                    onBack = { screen = Screen.SPEAK }
                )

                Screen.LISTEN -> ListenScreen(
                    languageCode = menu?.menuLanguage ?: "ja",
                    orderedSummary = styledSegments.joinToString(" ") { it.local },
                    onBack = { screen = Screen.SPEAK }
                )
            }
        }
    }
}

@Composable
private fun NomadEatTheme(content: @Composable () -> Unit) {
    MaterialTheme(content = content)
}
