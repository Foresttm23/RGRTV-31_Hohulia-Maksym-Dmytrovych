package ua.kpi.hydromonitor.ui.screens.overview.dashboard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.hydromonitor.logic.StationLogic
import ua.kpi.hydromonitor.model.HydroOperatingMode
import ua.kpi.hydromonitor.ui.components.MetricCard
import ua.kpi.hydromonitor.ui.components.WaterLevelCard
import java.util.Locale

@Composable
fun DashboardScreen(viewModel: DashboardViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    DashboardContent(state, viewModel::selectMode)
}

@Composable
fun DashboardContent(state: DashboardUiState, onModeSelected: (HydroOperatingMode) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).testTag("dashboard"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Дніпровська ГЕС", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        WaterLevelCard(
            level = state.station.waterLevelMeters,
            normalLevel = state.station.targetWaterLevelMeters,
            fill = StationLogic.levelFill(state.station.waterLevelMeters, state.station.targetWaterLevelMeters),
            status = state.levelStatus
        )

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricCard(
                title = "Потужність",
                value = String.format(Locale.getDefault(), "%.1f", state.metrics.powerMw),
                unit = "МВт",
                icon = Icons.Default.ElectricBolt,
                modifier = Modifier.weight(1f).testTag("dashboard_power")
            )
            MetricCard(
                title = "Витрата Q",
                value = String.format(Locale.getDefault(), "%.0f", state.metrics.flowM3s),
                unit = "м³/с",
                icon = Icons.Default.Waves,
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                iconTint = MaterialTheme.colorScheme.secondary
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricCard(
                title = "Напір H",
                value = String.format(Locale.getDefault(), "%.1f", state.station.waterHeadMeters),
                unit = "м",
                icon = Icons.Default.Speed,
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                iconTint = MaterialTheme.colorScheme.tertiary
            )
            MetricCard(
                title = "Виробіток за добу",
                value = String.format(Locale.getDefault(), "%.0f", state.metrics.dailyGenerationMwh),
                unit = "МВт·год",
                icon = Icons.Default.ElectricBolt,
                modifier = Modifier.weight(1f)
            )
        }

        Text("Режим роботи станції", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        HydroOperatingMode.entries.forEach { mode ->
            ModeCard(mode, selected = mode == state.mode) { onModeSelected(mode) }
        }
    }
}

@Composable
private fun ModeCard(mode: HydroOperatingMode, selected: Boolean, onClick: () -> Unit) {
    val container = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    val content = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Card(
        modifier = Modifier.fillMaxWidth().testTag("mode_${mode.name}").clickable(enabled = !selected, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = container, contentColor = content)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(modeIcon(mode), null)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(mode.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(mode.description, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private fun modeIcon(mode: HydroOperatingMode): ImageVector = when (mode) {
    HydroOperatingMode.NORMAL_FLOW -> Icons.Default.Waves
    HydroOperatingMode.PEAK_LOAD -> Icons.Default.Speed
    HydroOperatingMode.FLOOD_CONTROL -> Icons.Default.Thunderstorm
    HydroOperatingMode.ECO_MINIMUM -> Icons.Default.Air
}
