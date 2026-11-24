package ua.kpi.hydromonitor.ui.screens.control.spillway

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.hydromonitor.logic.SpillwayLogic
import ua.kpi.hydromonitor.ui.components.MetricCard

@Composable
fun SpillwayControlScreen(viewModel: SpillwayViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SpillwayControlContent(state, viewModel::onGateChange, viewModel::toggleEmergency)
}

@Composable
fun SpillwayControlContent(
    state: SpillwayUiState,
    onGateChange: (Int, Float) -> Unit,
    onToggleEmergency: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        MetricCard(
            title = "Холостий скид",
            value = state.spillwayFlowM3s.toInt().toString(),
            unit = "м³/с",
            icon = Icons.Default.Waves,
            modifier = Modifier.fillMaxWidth().testTag("spillway_flow")
        )

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Text(
                "Нижній б'єф: ${state.downstreamStatus}",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.fillMaxWidth().padding(16.dp)
            )
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Холості затвори", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Пропускна здатність затвора — ${SpillwayLogic.GATE_CAPACITY_M3S.toInt()} м³/с при 100%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                state.gates.forEachIndexed { index, opening ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Затвор №${index + 1}", Modifier.weight(1f))
                        Text("${opening.toInt()}%", fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = opening,
                        onValueChange = { onGateChange(index, it) },
                        valueRange = 0f..100f,
                        steps = 9,
                        enabled = !state.isEmergency,
                        modifier = Modifier.testTag("gate_slider_$index")
                    )
                }
            }
        }

        Button(
            onClick = onToggleEmergency,
            modifier = Modifier.fillMaxWidth().testTag("emergency_button"),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (state.isEmergency) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
        ) {
            Icon(Icons.Default.Warning, null)
            Text(if (state.isEmergency) "  Скасувати аварійний скид" else "  Аварійний скид (усі затвори 100%)")
        }
    }
}
