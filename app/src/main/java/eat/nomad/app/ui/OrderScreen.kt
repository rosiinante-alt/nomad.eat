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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eat.nomad.app.ai.LikelyReply
import eat.nomad.app.order.OrderStyle
import eat.nomad.app.order.Segment

/**
 * Review screen: what the phone is about to say, in the restaurant's language,
 * with a literal English back-translation so the traveler can double check it.
 */
@Composable
fun OrderScreen(
    segments: List<Segment>,
    style: OrderStyle,
    total: String?,
    likelyReplies: List<LikelyReply>,
    busy: Boolean,
    error: String?,
    onBack: () -> Unit,
    onStyle: (OrderStyle) -> Unit,
    onSpeak: () -> Unit
) {
    Column {
        TextButton(onClick = onBack) { Text("‹ Menu") }
        Text("Your order", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Text(
                    segments.joinToString(" ") { it.local },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                val roman = segments.joinToString(" ") { it.romanized }
                if (roman.isNotBlank()) {
                    Text(roman, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp))
                }
                Text(
                    segments.joinToString(" ") { it.english },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
        }

        if (total != null) {
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Total", style = MaterialTheme.typography.titleMedium)
                Text(total, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.height(14.dp))
        Text("Order style", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
            FilterChip(
                selected = style == OrderStyle.POLITE,
                onClick = { onStyle(OrderStyle.POLITE) },
                label = { Text("Polite sentence") }
            )
            FilterChip(
                selected = style == OrderStyle.JUST_DISHES,
                onClick = { onStyle(OrderStyle.JUST_DISHES) },
                label = { Text("Just the dishes") }
            )
        }

        if (likelyReplies.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Text("The waiter may reply", style = MaterialTheme.typography.labelMedium)
            likelyReplies.forEach { reply ->
                Column(Modifier.padding(top = 6.dp)) {
                    Text(reply.local, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(
                        reply.english,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        Button(
            onClick = onSpeak,
            enabled = !busy && segments.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().height(54.dp)
        ) { Text("🔊 Speak my order") }
        ErrorNote(error)
    }
}
