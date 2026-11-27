package ua.kpi.hydromonitor.ui.screens.sensors.panel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ua.kpi.hydromonitor.di.appContainer
import ua.kpi.hydromonitor.model.HydroSensor
import ua.kpi.hydromonitor.model.SensorReading
import ua.kpi.hydromonitor.model.SensorSort
import ua.kpi.hydromonitor.ui.components.EmptyState
import ua.kpi.hydromonitor.ui.components.SectionTitle
import ua.kpi.hydromonitor.ui.components.Sparkline
import ua.kpi.hydromonitor.ui.components.StatusPill
import ua.kpi.hydromonitor.ui.components.formatClock
import ua.kpi.hydromonitor.ui.components.formatSensorValue

private const val TABLE_ROWS = 25

private fun thresholdRange(sensor: HydroSensor): ClosedFloatingPointRange<Float> = when (sensor) {
    HydroSensor.VIBRATION -> 0.5f..10f
    HydroSensor.ROTATION -> 5f..200f
    HydroSensor.LIGHT -> 100f..20_000f
    HydroSensor.PRESSURE -> 950f..1100f
    HydroSensor.TEMPERATURE -> 0f..60f
    HydroSensor.VOLTAGE -> 8f..14f
    HydroSensor.CURRENT -> 1f..12f
}

@Composable
fun SensorPanelScreen() {
    val context = LocalContext.current
    val viewModel: SensorPanelViewModel = viewModel(
        factory = viewModelFactory {
            initializer { SensorPanelViewModel(context.appContainer.sensorSource, context.appContainer.sensorOverload) }
        }
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val table = state.table

    LazyVerticalGrid(
        columns = GridCells.Adaptive(340.dp),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        fullSpan { SectionTitle("Панель датчиків ГЕС", "Обирайте датчики, задавайте пороги, фільтруйте журнал показань") }
        fullSpan { SensorSelector(state, viewModel) }
        fullSpan { StatsRow(state.accepted, state.rejected, state.overload, viewModel::setOverload) }
        if (state.exceeded.isNotEmpty()) fullSpan { AlertBanner(state.exceeded.mapNotNull { state.latest[it] }, state.thresholds) }

        items(state.selected.sortedBy { it.ordinal }, key = { it.name }) { sensor ->
            SensorCard(
                sensor = sensor,
                reading = state.latest[sensor],
                history = state.history[sensor].orEmpty(),
                threshold = state.thresholds.getValue(sensor),
                exceeded = sensor in state.exceeded,
                error = state.errors[sensor],
                onThreshold = { viewModel.setThreshold(sensor, it) }
            )
        }

        fullSpan { SectionTitle("Журнал показань", "Показано ${minOf(table.size, TABLE_ROWS)} із ${table.size} (усього ${state.log.size})") }
        fullSpan { TableControls(state, viewModel) }
        if (table.isEmpty()) {
            fullSpan {
                EmptyState(
                    if (state.log.isEmpty()) "Очікуємо перші показання…" else "За вибраними фільтрами нічого не знайдено",
                    actionLabel = if (state.log.isEmpty()) null else "Скинути фільтри",
                    onAction = viewModel::resetFilters
                )
            }
        } else {
            fullSpan { TableHeader() }
            items(table.take(TABLE_ROWS), span = { GridItemSpan(maxLineSpan) }) { r ->
                TableRow(r, state.thresholds.getValue(r.sensor))
            }
        }
        if (state.alerts.isNotEmpty()) {
            fullSpan { SectionTitle("Історія спрацювань", "Останні перевищення порогів") }
            items(state.alerts, span = { GridItemSpan(maxLineSpan) }) { a ->
                Text(
                    "${formatClock(a.timestampMs)}  ${a.sensor.title}: ${formatSensorValue(a.sensor, a.value)} ${a.sensor.unit} " +
                        "≥ ${formatSensorValue(a.sensor, a.threshold)}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

private fun LazyGridScope.fullSpan(content: @Composable () -> Unit) =
    item(span = { GridItemSpan(maxLineSpan) }) { content() }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SensorSelector(state: SensorPanelState, vm: SensorPanelViewModel) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        HydroSensor.entries.forEach { sensor ->
            val supported = sensor in state.supported
            FilterChip(
                selected = sensor in state.selected,
                enabled = supported,
                onClick = { vm.toggleSensor(sensor) },
                label = { Text(if (supported) sensor.title else "${sensor.title} (немає)") },
                leadingIcon = if (sensor in state.selected) ({ Icon(Icons.Default.Check, null, Modifier.size(18.dp)) }) else null
            )
        }
    }
}

@Composable
private fun StatsRow(accepted: Int, rejected: Int, overload: Boolean, onOverload: (Boolean) -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(12.dp)) {
            Text(
                "Прийнято: $accepted · відхилено валідацією: $rejected",
                style = MaterialTheme.typography.bodyMedium
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Імітувати перевантаження генератора", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Switch(checked = overload, onCheckedChange = onOverload)
            }
        }
    }
}

@Composable
private fun AlertBanner(readings: List<SensorReading>, thresholds: Map<HydroSensor, Double>) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Warning, null, tint = MaterialTheme.colorScheme.error)
                Text("  Перевищено порогові значення", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
            }
            readings.forEach {
                Text(
                    "${it.sensor.title}: ${formatSensorValue(it.sensor, it.value)} ${it.sensor.unit} " +
                        "(поріг ${formatSensorValue(it.sensor, thresholds.getValue(it.sensor))})",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    }
}

@Composable
private fun SensorCard(
    sensor: HydroSensor,
    reading: SensorReading?,
    history: List<Float>,
    threshold: Double,
    exceeded: Boolean,
    error: String?,
    onThreshold: (Double) -> Unit
) {
    val accent = if (exceeded) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (exceeded) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(sensor.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                StatusPill(
                    if (exceeded) "Перевищено" else "У нормі",
                    if (exceeded) MaterialTheme.colorScheme.error else Color(0xFF2E7D32)
                )
            }
            Text(sensor.role + if (sensor.simulated) " · імітація" else "", style = MaterialTheme.typography.bodySmall)
            Text(
                if (reading != null) "${formatSensorValue(sensor, reading.value)} ${sensor.unit}" else "—",
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = accent
            )
            if (error != null) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            Sparkline(history, threshold.toFloat(), accent, MaterialTheme.colorScheme.outline)
            val range = thresholdRange(sensor)
            Text(
                "Поріг: ${formatSensorValue(sensor, threshold)} ${sensor.unit}",
                style = MaterialTheme.typography.labelMedium
            )
            Slider(
                value = threshold.toFloat().coerceIn(range),
                onValueChange = { onThreshold(it.toDouble()) },
                valueRange = range
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun TableControls(state: SensorPanelState, vm: SensorPanelViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Тип датчика (порожньо — усі)", style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HydroSensor.entries.forEach { s ->
                FilterChip(
                    selected = s in state.query.types,
                    onClick = { vm.toggleTypeFilter(s) },
                    label = { Text(s.title) }
                )
            }
        }
        val range = state.query.ratioRange
        Text(
            "Діапазон: ${(range.start * 100).toInt()}–${(range.endInclusive * 100).toInt()} % від порога",
            style = MaterialTheme.typography.labelMedium
        )
        RangeSlider(
            value = range,
            onValueChange = { vm.setRatioRange(it) },
            valueRange = 0f..1.5f
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Сортувати:", style = MaterialTheme.typography.labelMedium)
            FlowRow(Modifier.weight(1f).padding(start = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SensorSort.entries.forEach { sort ->
                    FilterChip(selected = state.query.sort == sort, onClick = { vm.setSort(sort) }, label = { Text(sort.title) })
                }
            }
            IconButton(onClick = vm::toggleDirection) {
                Icon(
                    if (state.query.descending) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                    if (state.query.descending) "За спаданням" else "За зростанням"
                )
            }
            TextButton(onClick = vm::resetFilters) { Text("Скинути") }
        }
    }
}

@Composable
private fun TableHeader() {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        listOf("Час" to 1.1f, "Датчик" to 1.4f, "Значення" to 1.5f, "% порога" to 1f).forEach { (t, w) ->
            Text(t, Modifier.weight(w), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun TableRow(r: SensorReading, threshold: Double) {
    val ratio = r.value / threshold
    val color = if (ratio >= 1.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        Text(formatClock(r.timestampMs), Modifier.weight(1.1f), style = MaterialTheme.typography.bodySmall, color = color)
        Text(r.sensor.title, Modifier.weight(1.4f), style = MaterialTheme.typography.bodySmall, color = color)
        Text("${formatSensorValue(r.sensor, r.value)} ${r.sensor.unit}", Modifier.weight(1.5f), style = MaterialTheme.typography.bodySmall, color = color)
        Text("${(ratio * 100).toInt()} %", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = color)
    }
}
