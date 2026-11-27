package ua.kpi.hydromonitor.ui.screens.analytics.charts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.compose.ui.platform.LocalContext
import ua.kpi.hydromonitor.di.appContainer
import ua.kpi.hydromonitor.model.EnergyRange
import ua.kpi.hydromonitor.model.EnergyZone
import ua.kpi.hydromonitor.ui.components.EnergyComboChart
import ua.kpi.hydromonitor.ui.components.SectionTitle
import ua.kpi.hydromonitor.ui.components.ZoneBarChart
import ua.kpi.hydromonitor.ui.components.formatEnergy
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun EnergyChartsScreen() {
    val viewModel: EnergyChartsViewModel = viewModel(
        factory = LocalContext.current.appContainer.let { c -> viewModelFactory { initializer { EnergyChartsViewModel(c.energySource) } } }
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedZone by remember { mutableStateOf<EnergyZone?>(null) }

    val buckets = state.visibleBuckets
    val stats = state.stats

    LazyVerticalGrid(
        columns = GridCells.Adaptive(420.dp),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        fullSpan { SectionTitle("Енергоспоживання ГЕС", "Власні потреби станції, МВт·год. Імітація: тик «Live» = +1 година") }
        fullSpan { Controls(state, viewModel) }

        fullSpan { StatsRow(stats.total, stats.average, stats.peak?.value, stats.peak?.startMs, stats.min?.value) }

        item {
            ChartCard("Споживання за ${state.range.title} (крок ${state.range.bucketHours} год)") {
                EnergyComboChart(
                    buckets = buckets,
                    trend = state.trend,
                    average = stats.average,
                    peakStartMs = stats.peak?.startMs,
                    selectedStartMs = state.selectedStartMs,
                    showLine = state.showLine,
                    showBars = state.showBars,
                    zoomed = state.zoom.scale > 1f,
                    onSelect = viewModel::select,
                    onZoom = viewModel::zoomBy,
                    onPan = viewModel::pan
                )
                Text(
                    "Масштаб ×${"%.1f".format(Locale.US, state.zoom.scale)} · показано ${buckets.size} із ${state.buckets.size} точок. " +
                        "Щипок двома пальцями або +/− — масштаб, у масштабі перетягування прокручує, дотик — підказка. Пунктир — середнє.",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            ChartCard("Порівняння зон за обраний інтервал") {
                ZoneBarChart(
                    totals = state.zoneTotals, active = state.zones, selected = selectedZone,
                    onSelect = { selectedZone = if (it == selectedZone) null else it }
                )
            }
        }
    }
}

private fun LazyGridScope.fullSpan(content: @Composable () -> Unit) =
    item(span = { GridItemSpan(maxLineSpan) }) { content() }

@Composable
private fun ChartCard(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Controls(state: EnergyUiState, vm: EnergyChartsViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.Center) {
            EnergyRange.entries.forEach { r ->
                FilterChip(selected = state.range == r, onClick = { vm.setRange(r) }, label = { Text(r.title) })
            }
            FilledTonalIconButton(onClick = { vm.zoomBy(1f / 1.5f) }) { Icon(Icons.Default.Remove, "Зменшити масштаб") }
            FilledTonalIconButton(onClick = { vm.zoomBy(1.5f) }) { Icon(Icons.Default.Add, "Збільшити масштаб") }
            FilledTonalIconButton(onClick = vm::resetZoom) { Icon(Icons.Default.ZoomOutMap, "Скинути масштаб") }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EnergyZone.entries.forEach { z ->
                FilterChip(selected = z in state.zones, onClick = { vm.toggleZone(z) }, label = { Text(z.title) })
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = state.showBars, onClick = { vm.setShowBars(!state.showBars) }, label = { Text("Стовпчики") })
            FilterChip(selected = state.showLine, onClick = { vm.setShowLine(!state.showLine) }, label = { Text("Лінія тренду") })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Live-оновлення (нова година кожні 2 с)", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Switch(checked = state.live, onCheckedChange = vm::setLive)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatsRow(total: Double, average: Double, peak: Double?, peakAt: Long?, min: Double?) {
    val fmt = remember { SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()) }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        FlowRow(
            Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Stat("Усього", "${formatEnergy(total)} МВт·год")
            Stat("Середнє", "${formatEnergy(average)} МВт·год")
            Stat("Пік", peak?.let { "${formatEnergy(it)} (${fmt.format(Date(peakAt ?: 0))})" } ?: "—")
            Stat("Мінімум", min?.let { "${formatEnergy(it)} МВт·год" } ?: "—")
        }
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
}
