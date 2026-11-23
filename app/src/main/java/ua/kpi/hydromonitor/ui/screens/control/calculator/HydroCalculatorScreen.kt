package ua.kpi.hydromonitor.ui.screens.control.calculator

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Water
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.hydromonitor.logic.HydroCalculationResult
import ua.kpi.hydromonitor.ui.components.MetricCard
import java.util.Locale

private val labels = mapOf(
    CalculatorField.HEAD to "Напір H, м",
    CalculatorField.FLOW to "Витрата Q, м³/с",
    CalculatorField.EFFICIENCY to "ККД агрегату η, %",
    CalculatorField.HOURS to "Робочих годин за добу"
)

@Composable
fun HydroCalculatorScreen(viewModel: HydroCalculatorViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HydroCalculatorContent(state, viewModel::onValueChange, viewModel::calculate)
}

@Composable
fun HydroCalculatorContent(
    state: CalculatorUiState,
    onValueChange: (CalculatorField, String) -> Unit,
    onCalculate: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Розрахунок потужності ГЕС", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("P = η · ρ · g · Q · H", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                CalculatorField.entries.forEach { field ->
                    val error = state.error(field)
                    OutlinedTextField(
                        value = state.value(field),
                        onValueChange = { onValueChange(field, it) },
                        label = { Text(labels.getValue(field)) },
                        isError = error != null,
                        supportingText = error?.let { { Text(it) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("calc_${field.name}")
                    )
                }
                Button(onClick = onCalculate, modifier = Modifier.fillMaxWidth().testTag("calc_button")) {
                    Icon(Icons.Default.Calculate, null)
                    Text(" Розрахувати")
                }
            }
        }

        state.result?.let { ResultBlock(it, state.isStale) }
    }
}

@Composable
private fun ResultBlock(result: HydroCalculationResult, isStale: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Результати", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (isStale) {
            Text(
                "Дані змінено — натисніть «Розрахувати», щоб оновити результат",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricCard(
                title = "Потужність",
                value = String.format(Locale.getDefault(), "%.2f", result.powerMw),
                unit = "МВт",
                icon = Icons.Default.ElectricBolt,
                modifier = Modifier.weight(1f).testTag("calc_power")
            )
            MetricCard(
                title = "За добу",
                value = String.format(Locale.getDefault(), "%.1f", result.dailyGenerationMwh),
                unit = "МВт·год",
                icon = Icons.Default.Waves,
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                iconTint = MaterialTheme.colorScheme.secondary
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricCard(
                title = "За місяць",
                value = String.format(Locale.getDefault(), "%.0f", result.monthlyGenerationMwh),
                unit = "МВт·год",
                icon = Icons.Default.Calculate,
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                iconTint = MaterialTheme.colorScheme.tertiary
            )
            MetricCard(
                title = "Об'єм води / добу",
                value = String.format(Locale.getDefault(), "%.0f", result.totalWaterVolumeM3 / 1000.0),
                unit = "тис. м³",
                icon = Icons.Default.Water,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
