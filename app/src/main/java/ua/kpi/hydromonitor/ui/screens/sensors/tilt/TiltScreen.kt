package ua.kpi.hydromonitor.ui.screens.sensors.tilt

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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ua.kpi.hydromonitor.di.appContainer
import ua.kpi.hydromonitor.model.GaugePalette
import ua.kpi.hydromonitor.ui.components.ArcGauge
import ua.kpi.hydromonitor.ui.components.EmptyState
import ua.kpi.hydromonitor.ui.components.GyroBars
import ua.kpi.hydromonitor.ui.components.SectionTitle
import ua.kpi.hydromonitor.ui.components.StatusPill
import ua.kpi.hydromonitor.ui.components.TiltBubble
import ua.kpi.hydromonitor.ui.components.VectorPlot
import java.util.Locale

private fun f1(v: Double) = "%+.1f".format(Locale.US, v)

@Composable
fun TiltScreen() {
    val context = LocalContext.current
    val viewModel: TiltViewModel = viewModel(
        factory = viewModelFactory { initializer { TiltViewModel(context.appContainer.sensorSource) } }
    )
    val s by viewModel.uiState.collectAsStateWithLifecycle()

    LazyVerticalGrid(
        columns = GridCells.Adaptive(320.dp),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        fullSpan { SectionTitle("Контроль нахилу агрегата", "Власні Compose-компоненти на даних акселерометра й гіроскопа") }
        if (!s.accelAvailable) {
            fullSpan { EmptyState("Акселерометр відсутній на пристрої — компоненти недоступні") }
            return@LazyVerticalGrid
        }

        item {
            Panel("Рівень (акселерометр)") {
                TiltBubble(s.rollDeg.toFloat(), s.pitchDeg.toFloat(), s.limitDeg, s.style)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Крен ${f1(s.rollDeg)}° · тангаж ${f1(s.pitchDeg)}°",
                        Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium
                    )
                    if (!s.hasData) StatusPill("Немає даних", MaterialTheme.colorScheme.outline)
                    else if (s.outOfLimit) StatusPill("Поза допуском", MaterialTheme.colorScheme.error)
                    else StatusPill("У допуску", androidx.compose.ui.graphics.Color(0xFF2E7D32))
                }
            }
        }
        item {
            Panel("Шкала повного нахилу") {
                ArcGauge(
                    value = s.totalDeg.toFloat(), max = s.style.rangeDeg, unit = "°", label = "нахил",
                    style = s.style, warnAbove = s.limitDeg
                )
            }
        }
        item {
            Panel("Вектор прискорення (XY)") {
                VectorPlot(s.accel, maxAccel = 12f, style = s.style)
                Text(
                    "X ${f1(s.accel.x.toDouble())} · Y ${f1(s.accel.y.toDouble())} · Z ${f1(s.accel.z.toDouble())} м/с²",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        item {
            Panel("Гіроскоп: кутова швидкість") {
                if (s.gyroAvailable) {
                    GyroBars(s.gyro, maxDps = 180f, style = s.style)
                    Text("Сумарно ${"%.0f".format(Locale.US, s.gyroDps)} °/с", style = MaterialTheme.typography.bodySmall)
                } else {
                    Text("Гіроскоп відсутній на пристрої", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
        item { SettingsPanel(s, viewModel) }
    }
}

private fun LazyGridScope.fullSpan(content: @Composable () -> Unit) =
    item(span = { GridItemSpan(maxLineSpan) }) { content() }

@Composable
private fun Panel(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsPanel(s: TiltUiState, vm: TiltViewModel) {
    Panel("Налаштування відображення") {
        Text("Колір", style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GaugePalette.entries.forEach { p ->
                FilterChip(selected = s.style.palette == p, onClick = { vm.setPalette(p) }, label = { Text(p.title) })
            }
        }
        Text("Розмір компонентів: ${(s.style.sizeScale * 100).toInt()} %", style = MaterialTheme.typography.labelMedium)
        Slider(value = s.style.sizeScale, onValueChange = vm::setSizeScale, valueRange = 0.5f..1f)
        Text("Шкала: ±${s.style.rangeDeg.toInt()}°", style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(10f, 30f, 90f).forEach { deg ->
                FilterChip(selected = s.style.rangeDeg == deg, onClick = { vm.setRange(deg) }, label = { Text("±${deg.toInt()}°") })
            }
        }
        Text("Допуск нахилу: ${s.limitDeg.toInt()}°", style = MaterialTheme.typography.labelMedium)
        Slider(value = s.limitDeg, onValueChange = { vm.setLimit(Math.round(it).toFloat()) }, valueRange = 1f..20f)
        Text("Згладжування: ${(100 - s.smoothing * 100).toInt()} %", style = MaterialTheme.typography.labelMedium)
        Slider(value = 1f - s.smoothing, onValueChange = { vm.setSmoothing(1f - it) }, valueRange = 0f..0.9f)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Поділки шкали", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Switch(checked = s.style.ticks, onCheckedChange = vm::setTicks)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = vm::calibrate, enabled = s.hasData) { Text("Калібрувати нуль") }
            OutlinedButton(onClick = vm::resetCalibration) { Text("Скинути") }
        }
    }
}
