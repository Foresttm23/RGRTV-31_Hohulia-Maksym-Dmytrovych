package ua.kpi.hydromonitor.ui.screens.control.balance

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.hydromonitor.logic.WaterBalanceResult
import ua.kpi.hydromonitor.ui.components.MetricCard
import java.util.Locale

@Composable
fun WaterBalanceScreen(viewModel: WaterBalanceViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    WaterBalanceContent(state = state, onValueChange = viewModel::onValueChange, onCalculate = { viewModel.calculate() })
}

@Composable
fun WaterBalanceContent(
    state: WaterBalanceUiState,
    onValueChange: (BalanceField, String) -> Unit,
    onCalculate: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        AnimatedVisibility(state.result?.isEmergencyDischargeRecommended == true) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning, null, tint = MaterialTheme.colorScheme.error)
                    Text(
                        "  Рівень вище 122.5 м і продовжує зростати — рекомендовано аварійний скид",
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.testTag("balance_emergency")
                    )
                }
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Водний баланс водосховища", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "ΔV = (Q_прип − Q_турб − Q_скид)·3600; площа дзеркала 50 км², критичний рівень 124 м",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                BalanceField.entries.forEach { field ->
                    val error = state.error(field)
                    OutlinedTextField(
                        value = state.value(field),
                        onValueChange = { onValueChange(field, it) },
                        label = { Text(field.label) },
                        isError = error != null,
                        supportingText = error?.let { { Text(it) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("balance_${field.name}")
                    )
                }
                Button(onClick = onCalculate, modifier = Modifier.fillMaxWidth().testTag("balance_calculate")) {
                    Icon(Icons.Default.Calculate, null); Text(" Розрахувати")
                }
            }
        }

        state.result?.let { ResultGrid(it) }
    }
}

@Composable
private fun ResultGrid(r: WaterBalanceResult) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricCard(
                title = "Баланс",
                value = String.format(Locale.getDefault(), "%+.1f", r.netFlowM3PerSec),
                unit = "м³/с",
                icon = Icons.Default.Waves,
                modifier = Modifier.weight(1f).testTag("balance_net")
            )
            MetricCard(
                title = "Зміна рівня",
                value = String.format(Locale.getDefault(), "%+.3f", r.hourlyLevelChangeMeters),
                unit = "м/год",
                icon = Icons.Default.TrendingUp,
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                iconTint = MaterialTheme.colorScheme.secondary
            )
        }
        MetricCard(
            title = "До критичного рівня",
            value = if (r.hoursToCriticalLevel < 0) "не загрожує" else String.format(Locale.getDefault(), "%.1f", r.hoursToCriticalLevel),
            unit = if (r.hoursToCriticalLevel < 0) "" else "год",
            icon = Icons.Default.Timer,
            modifier = Modifier.fillMaxWidth(),
            containerColor = if (r.isEmergencyDischargeRecommended) MaterialTheme.colorScheme.errorContainer
            else MaterialTheme.colorScheme.tertiaryContainer,
            iconTint = if (r.isEmergencyDischargeRecommended) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
        )
    }
}
