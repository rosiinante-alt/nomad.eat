package eat.nomad.app.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eat.nomad.app.ai.AiSource

enum class Screen { HOME, MENU, ORDER, SPEAK, LISTEN, SHOW }

/** Top-bar badge: mirrors the frontend's connection badge contract. */
@Composable
fun ConnectionBadge(state: ConnectionState) {
    val icon = when (state.icon) {
        "plane" -> "✈"
        "wifi-off" -> "◉"
        "refresh" -> "↻"
        else -> "☁"
    }
    Text(
        "$icon ${state.label}",
        modifier = Modifier.padding(end = 12.dp),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary
    )
}

/** Small caption telling the user which engine answered the last step. */
@Composable
fun SourceCaption(source: AiSource?, prefix: String = "") {
    Text(
        text = prefix + when (source) {
            AiSource.ON_DEVICE -> "◉ on-device (offline)"
            AiSource.IN_CLOUD -> "☁ cloud fallback"
            null -> "hybrid AI"
        },
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
fun ErrorNote(message: String?) {
    if (message != null) {
        Text(
            message,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
fun MutedNote(message: String) {
    Text(message, style = MaterialTheme.typography.bodyMedium, color = Color.Unspecified.copy(alpha = 0.7f))
}
