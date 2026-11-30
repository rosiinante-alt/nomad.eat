package eat.nomad.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eat.nomad.app.ai.OnDeviceModelState
import eat.nomad.app.ai.OnDeviceModelState.Available
import eat.nomad.app.ai.OnDeviceModelState.Downloadable
import eat.nomad.app.ai.OnDeviceModelState.Downloading
import eat.nomad.app.ai.OnDeviceModelState.Unavailable
import eat.nomad.app.data.MenuRecord

/** Menu languages we can OCR + translate well. */
val SCAN_LANGUAGES = listOf("ja" to "Japanese", "ko" to "Korean", "zh" to "Chinese", "en" to "English")

@Composable
fun HomeScreen(
    history: List<MenuRecord>,
    busy: Boolean,
    error: String?,
    modelState: OnDeviceModelState,
    languageHint: String,
    onLanguageHint: (String) -> Unit,
    onScan: () -> Unit,
    onGalleryImport: () -> Unit,
    onDemo: () -> Unit,
    onOpen: (MenuRecord) -> Unit,
    onDownloadModel: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Spacer(Modifier.height(24.dp))
        Text(
            "Eat confidently, anywhere.",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            "Scan a menu. Understand every dish. Order politely in the local language.",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(top = 6.dp)
        )

        Spacer(Modifier.height(18.dp))
        Text("Menu language", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
            SCAN_LANGUAGES.forEach { (code, label) ->
                FilterChip(
                    selected = languageHint == code,
                    onClick = { onLanguageHint(code) },
                    label = { Text(label) }
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        Button(
            onClick = onScan,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().height(56.dp)
        ) { Text("Scan a menu") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = onGalleryImport,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Import from gallery (test OCR)") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = onDemo,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Try the sample Japanese menu (works offline)") }

        if (busy) {
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.width(18.dp).height(18.dp))
                Text("  Working offline-first…", style = MaterialTheme.typography.bodyMedium)
            }
        }
        ErrorNote(error)

        Spacer(Modifier.height(18.dp))
        ModelStatusCard(modelState, onDownloadModel)

        Spacer(Modifier.height(20.dp))
        Text("Your menus", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (history.isEmpty()) {
            Text(
                "Scanned menus are stored on-device so they work without a connection.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp)
            )
        } else {
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(history) { record ->
                    Card(
                        onClick = { onOpen(record) },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text(
                                record.restaurantContext.ifBlank { "Saved menu" },
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "${record.menuLanguage.uppercase()} · ${record.decodedBy.replace('_', ' ')}",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModelStatusCard(state: OnDeviceModelState, onDownload: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Text("On-device AI model", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            when (state) {
                Available -> Text(
                    "Ready — menu decoding and ordering run fully offline on this phone.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Downloading -> Text(
                    "Downloading the offline model… you can keep using the app.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Downloadable -> {
                    Text(
                        "Not downloaded yet. Get it once, then use nomad.eat with no connection at all.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    TextButton(onClick = onDownload) { Text("Download offline model") }
                }
                Unavailable -> Text(
                    "This phone has no on-device model — cloud fallback will be used. Everything else still works offline.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}
