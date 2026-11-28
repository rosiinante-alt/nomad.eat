package eat.nomad.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import eat.nomad.app.Graph
import eat.nomad.app.order.Segment
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The hero screen: the phone speaks the order line by line in the restaurant's
 * language while the exact text stays on screen (so it can also be read, shown
 * to the waiter, or read aloud by someone else).
 */
@Composable
fun SpeakScreen(
    segments: List<Segment>,
    languageCode: String,
    state: SpeakUiState,
    onBack: () -> Unit,
    onShowToWaiter: () -> Unit,
    onListen: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val speaker = remember { Graph.orderSpeaker(context) }

    val active = state.active
    val started = state.started
    val stopped = state.stopped
    val voiceMissing = state.voiceMissing
    val elapsed = state.elapsed
    var job by remember { mutableStateOf<Job?>(null) }

    val start: () -> Unit = {
        state.reset()
        state.started = true
        job = scope.launch {
            for (index in segments.indices) {
                state.active = index
                val spoken = speaker.speak(segments[index].local, languageCode)
                if (!spoken) {
                    // No voice installed for this language: hold the line on screen long
                    // enough to read it, then continue (same fallback as the web app).
                    state.voiceMissing = true
                    delay(900 + segments[index].local.length * 120L)
                }
                delay(180)
            }
            state.active = segments.size
        }
    }

    val stop: () -> Unit = {
        job?.cancel()
        job = null
        speaker.stop()
        state.active = segments.size
        state.stopped = true
    }

    // Walking in here means "say it now" — start speaking straight away, but
    // only the first time (coming back from "Show to waiter" must not restart).
    LaunchedEffect(segments, languageCode) {
        if (segments.isNotEmpty() && !state.started) start()
    }

    LaunchedEffect(active) {
        while (active in segments.indices) {
            delay(1000)
            state.elapsed += 1
        }
    }

    val finished = started && active >= segments.size
    val speaking = active in segments.indices
    val highlighted = buildAnnotatedString {
        segments.forEachIndexed { index, segment ->
            val style = when {
                index == active -> SpanStyle(
                    background = MaterialTheme.colorScheme.secondaryContainer,
                    fontWeight = FontWeight.Bold
                )
                active >= 0 && index > active -> SpanStyle(
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                )
                else -> SpanStyle()
            }
            withStyle(style) {
                append(segment.local)
                append(" ")
            }
        }
    }

    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ Order") }
            Text(
                when {
                    stopped -> "Stopped"
                    finished -> "Finished"
                    speaking -> "Speaking to the waiter"
                    else -> "Ready to speak"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.width(12.dp))
            Text(
                "%02d:%02d".format(elapsed / 60, elapsed % 60),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(10.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Text(highlighted, style = MaterialTheme.typography.headlineSmall)
                val roman = segments.joinToString(" ") { it.romanized }
                if (roman.isNotBlank() && roman != segments.joinToString(" ") { it.local }) {
                    Text(
                        roman,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
                Text(
                    segments.joinToString(" ") { it.english },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { if (speaking) stop() else start() },
                modifier = Modifier.weight(1f)
            ) {
                Text(if (speaking) "⏹ Stop" else "🔊 Say again")
            }
            OutlinedButton(onClick = onShowToWaiter, modifier = Modifier.weight(1f)) {
                Text("Show to waiter")
            }
        }

        if (voiceMissing) {
            Spacer(Modifier.height(10.dp))
            MutedNote(
                "No ${languageCode} voice is installed on this phone, so the order is shown " +
                    "on screen instead of being spoken. Install the offline voice in " +
                    "Settings › Accessibility › Text-to-speech output."
            )
        }

        if (finished) {
            Spacer(Modifier.height(10.dp))
            Button(onClick = onListen, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text("🎙 Listen to the waiter's reply")
            }
        }
    }
}

/** Full-screen, giant text version for handing the phone to the waiter. */
@Composable
fun ShowToWaiterScreen(local: String, romanized: String, onBack: () -> Unit) {
    Column(modifier = Modifier.padding(vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ Back") }
            Text("Show this to the waiter", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(20.dp))
        Text(local, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
        if (romanized.isNotBlank() && romanized != local) {
            Spacer(Modifier.height(16.dp))
            Text(
                romanized,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
