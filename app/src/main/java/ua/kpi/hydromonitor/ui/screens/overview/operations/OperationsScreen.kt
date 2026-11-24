package ua.kpi.hydromonitor.ui.screens.overview.operations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ua.kpi.hydromonitor.di.appContainer
import ua.kpi.hydromonitor.model.HydroRecordEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OperationsScreen() {
    val container = LocalContext.current.appContainer
    val viewModel: OperationsViewModel = viewModel(
        factory = viewModelFactory { initializer { OperationsViewModel(container.hydroRecordRepository) } }
    )
    val records by viewModel.records.collectAsStateWithLifecycle()
    val note by viewModel.note.collectAsStateWithLifecycle()
    var confirmClear by remember { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxSize().testTag("operations_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Журнал зміни (Room)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = note.input,
                        onValueChange = viewModel::onNoteChange,
                        label = { Text("Нотатка оператора") },
                        isError = note.error != null,
                        supportingText = note.error?.let { { Text(it) } },
                        modifier = Modifier.fillMaxWidth().testTag("note_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = viewModel::takeSnapshot, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.CameraAlt, null); Text(" Знімок")
                        }
                        Button(onClick = viewModel::addNote, modifier = Modifier.weight(1f).testTag("note_add")) {
                            Icon(Icons.Default.EditNote, null); Text(" Записати")
                        }
                    }
                }
            }
        }

        if (records.isEmpty()) {
            item {
                Text(
                    "Записів немає. Додайте нотатку або знімок показників.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            }
        } else {
            item {
                TextButton(onClick = { confirmClear = true }) {
                    Icon(Icons.Default.DeleteSweep, null); Text(" Очистити журнал (${records.size})")
                }
            }
        }

        items(records, key = { it.id }) { record ->
            RecordCard(record, onDelete = { viewModel.delete(record.id) })
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Очистити журнал?") },
            text = { Text("Буде видалено ${records.size} записів. Дію неможливо скасувати.") },
            confirmButton = { TextButton(onClick = { viewModel.clearAll(); confirmClear = false }) { Text("Очистити") } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Скасувати") } }
        )
    }
}

@Composable
private fun RecordCard(record: HydroRecordEntity, onDelete: () -> Unit) {
    Card(Modifier.fillMaxWidth().testTag("record")) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(time(record.timestamp), style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "Видалити запис") }
            }
            Text(record.operatorNotes, fontWeight = FontWeight.SemiBold)
            Text(
                "Рівень ${"%.1f".format(record.waterLevelMeters)} м · ${"%.1f".format(record.generatedPowerMw)} МВт · " +
                    "витрата ${record.waterFlowRateM3PerSec.toInt()} м³/с · ${record.operatingMode}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun time(ms: Long) = SimpleDateFormat("dd.MM HH:mm:ss", Locale.getDefault()).format(Date(ms))
