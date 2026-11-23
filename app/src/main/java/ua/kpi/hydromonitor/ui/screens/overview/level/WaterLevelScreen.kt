package ua.kpi.hydromonitor.ui.screens.overview.level

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.kpi.hydromonitor.ui.components.MetricCard
import ua.kpi.hydromonitor.ui.components.WaterLevelCard
import java.util.Locale

@Composable
fun WaterLevelScreen(viewModel: WaterLevelViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    WaterLevelContent(state, viewModel::refresh)
}

@Composable
fun WaterLevelContent(state: WaterLevelUiState, onRefresh: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        WaterLevelCard(
            level = state.station.waterLevelMeters,
            normalLevel = state.station.targetWaterLevelMeters,
            fill = state.fill,
            status = state.status
        )

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricCard(
                title = "Потужність",
                value = String.format(Locale.getDefault(), "%.1f", state.station.generatedPowerMw),
                unit = "МВт",
                icon = Icons.Default.ElectricBolt,
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                title = "Витрата води",
                value = String.format(Locale.getDefault(), "%.0f", state.station.waterFlowRateM3PerSec),
                unit = "м³/с",
                icon = Icons.Default.Waves,
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                iconTint = MaterialTheme.colorScheme.secondary
            )
        }

        Button(onClick = onRefresh, modifier = Modifier.fillMaxWidth().height(52.dp).testTag("refresh_level")) {
            Icon(Icons.Default.Refresh, null)
            Text("  Отримати новий замір датчиків")
        }
    }
}
