package eat.nomad.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eat.nomad.app.ai.AiSource
import eat.nomad.app.ai.DecodedMenu

/**
 * The decoded menu: every dish with its translation, and the tick + quantity
 * controls that feed the order.
 */
@Composable
fun MenuScreen(
    menu: DecodedMenu,
    selected: Set<Int>,
    quantities: Map<Int, Int>,
    source: AiSource?,
    onBack: () -> Unit,
    onToggle: (Int) -> Unit,
    onQuantity: (Int, Int) -> Unit,
    onOrder: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ Home") }
            Text("Menu", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Text(
            menu.restaurantContext.ifBlank { "Translated menu" },
            style = MaterialTheme.typography.bodyMedium
        )
        SourceCaption(source, "Decoded ")
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

        LazyColumn(modifier = Modifier.weight(1f)) {
            itemsIndexed(menu.dishes) { index, dish ->
                val isSelected = index in selected
                Card(
                    onClick = { onToggle(index) },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FilterChip(
                                selected = isSelected,
                                onClick = { onToggle(index) },
                                label = { Text(if (isSelected) "✓" else "+") }
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(dish.englishName, fontWeight = FontWeight.Bold)
                                Text(
                                    "${dish.localName} · ${dish.romanized}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (dish.priceText.isNotBlank()) Text(dish.priceText)
                        }
                        if (dish.description.isNotBlank()) {
                            Text(
                                dish.description,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                        if (dish.allergens.isNotEmpty()) {
                            Text(
                                "⚠ contains ${dish.allergens.joinToString(", ")}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        if (isSelected) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(top = 6.dp)
                            ) {
                                Text("Quantity", style = MaterialTheme.typography.bodyMedium)
                                TextButton(onClick = { onQuantity(index, (quantities[index] ?: 1) - 1) }) {
                                    Text("−")
                                }
                                Text("${quantities[index] ?: 1}", fontWeight = FontWeight.SemiBold)
                                TextButton(onClick = { onQuantity(index, (quantities[index] ?: 1) + 1) }) {
                                    Text("+")
                                }
                            }
                        }
                    }
                }
            }
        }

        val itemCount = selected.sumOf { quantities[it] ?: 1 }
        Button(
            onClick = onOrder,
            enabled = selected.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
        ) {
            Text(
                if (itemCount == selected.size) {
                    "Order ${selected.size} dish${if (selected.size == 1) "" else "es"}"
                } else {
                    "Order ${selected.size} dish${if (selected.size == 1) "" else "es"} · $itemCount items"
                }
            )
        }
    }
}
