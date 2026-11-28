package eat.nomad.app.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import eat.nomad.app.Graph
import eat.nomad.app.ai.AiErrors
import eat.nomad.app.ai.HeardReply
import eat.nomad.app.speech.Heard
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * The conversation loop: listen for the waiter's reply (on-device speech
 * recognition), then let the hybrid AI translate it and suggest what to say
 * back. Typed input works as a fallback when the room is too noisy.
 */
@Composable
fun ListenScreen(
    languageCode: String,
    orderedSummary: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var partial by remember { mutableStateOf("") }
    var finalText by remember { mutableStateOf<String?>(null) }
    var reply by remember { mutableStateOf<HeardReply?>(null) }
    var listening by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var typed by remember { mutableStateOf("") }

    val languageName = remember(languageCode) {
        Locale.forLanguageTag(languageCode).displayLanguage.ifBlank { languageCode }
    }

    fun interpret(text: String) {
        scope.launch {
            busy = true
            error = null
            runCatching { Graph.replyInterpreter.interpret(text, languageName, orderedSummary) }
                .onSuccess { reply = it.value }
                .onFailure { error = AiErrors.friendly(it) }
            busy = false
        }
    }

    val startListening: () -> Unit = {
        partial = ""
        finalText = null
        reply = null
        error = null
        listening = true
        scope.launch {
            Graph.waiterListener(context).listen(languageCode).collect { heard ->
                when (heard) {
                    is Heard.Partial -> partial = heard.text
                    is Heard.Final -> {
                        finalText = heard.text
                        listening = false
                        interpret(heard.text)
                    }
                    is Heard.Failed -> {
                        listening = false
                        error = heard.message
                    }
                }
            }
        }
    }

    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startListening() else error = "Microphone access is needed to hear the waiter."
    }

    Column {
        TextButton(onClick = onBack) { Text("‹ Order") }
        Text("Waiter's reply", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))

        if (listening) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.height(18.dp).padding(end = 8.dp))
                Text("Listening… speak now", style = MaterialTheme.typography.bodyMedium)
            }
            if (partial.isNotBlank()) {
                Text(partial, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 10.dp))
            }
        } else {
            Button(
                onClick = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED
                    ) startListening() else micPermission.launch(Manifest.permission.RECORD_AUDIO)
                },
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text("🎙 Tap to listen") }
        }

        finalText?.let { heard ->
            Text("Heard: $heard", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp))
        }
        ErrorNote(error)

        if (busy) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.height(18.dp).padding(end = 8.dp))
                Text("Translating the reply…", style = MaterialTheme.typography.bodyMedium)
            }
        }

        reply?.let { interpretation ->
            Spacer(Modifier.height(14.dp))
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        interpretation.heardLocal,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (interpretation.romanized.isNotBlank()) {
                        Text(
                            interpretation.romanized,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    Text(
                        interpretation.englishTranslation,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                    Text(
                        "Needs from you: ${interpretation.needsFromUser}",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    if (interpretation.suggestedResponseLocal.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            interpretation.suggestedResponseLocal,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            interpretation.suggestedResponseEnglish,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    Graph.orderSpeaker(context)
                                        .speak(interpretation.suggestedResponseLocal, languageCode)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("🔊 Say this back") }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Text("Or type what they said", style = MaterialTheme.typography.labelMedium)
        OutlinedTextField(
            value = typed,
            onValueChange = { typed = it },
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            placeholder = { Text("e.g. 大盛りですか？") }
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = { interpret(typed) },
            enabled = typed.isNotBlank() && !busy,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Translate it") }
    }
}
