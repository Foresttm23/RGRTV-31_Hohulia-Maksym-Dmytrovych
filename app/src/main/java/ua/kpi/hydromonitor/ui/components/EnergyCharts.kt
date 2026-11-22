package ua.kpi.hydromonitor.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import ua.kpi.hydromonitor.logic.EnergyAnalytics
import ua.kpi.hydromonitor.model.EnergyBucket
import ua.kpi.hydromonitor.model.EnergyZone
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow

private const val HOUR_MS = 3_600_000L

private val dayFormat = SimpleDateFormat("dd.MM HH:mm", Locale.getDefault())
private val hourFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

fun formatEnergy(v: Double) = "%.1f".format(Locale.US, v)

// Округлення верхньої межі осі до "гарного" числа (1, 2, 2.5, 5 × 10ⁿ).
internal fun niceMax(value: Double): Double {
    if (value <= 0) return 1.0
    val pow10 = 10.0.pow(kotlin.math.floor(log10(value)))
    val m = value / pow10
    return pow10 * when {
        m <= 1 -> 1.0
        m <= 2 -> 2.0
        m <= 2.5 -> 2.5
        m <= 5 -> 5.0
        else -> 10.0
    }
}

private fun DrawScope.tooltip(
    measurer: TextMeasurer, text: String, anchor: Offset, bg: Color, fg: Color, bounds: Size
) {
    val layout: TextLayoutResult = measurer.measure(text, TextStyle(fontSize = 11.sp, color = fg))
    val padX = 8.dp.toPx()
    val padY = 5.dp.toPx()
    val w = layout.size.width + 2 * padX
    val h = layout.size.height + 2 * padY
    // Підказка не має виходити за межі полотна: притискаємо до країв і при потребі кладемо під точку.
    val x = (anchor.x - w / 2).coerceIn(0f, bounds.width - w)
    val y = if (anchor.y - h - 8.dp.toPx() >= 0f) anchor.y - h - 8.dp.toPx() else anchor.y + 8.dp.toPx()
    drawRoundRect(bg, Offset(x, y), Size(w, h), CornerRadius(6.dp.toPx()))
    drawText(layout, topLeft = Offset(x + padX, y + padY))
}

// Поєднаний графік для одного набору даних: стовпчики (сума за інтервал) + лінія тренду (ковзне середнє),
// пунктир — середнє, мітка — пік. Дотик → підказка, щипок → масштаб, перетягування → прокрутка.
@Composable
fun EnergyComboChart(
    buckets: List<EnergyBucket>,
    trend: List<Double>,
    average: Double,
    peakStartMs: Long?,
    selectedStartMs: Long?,
    showLine: Boolean,
    showBars: Boolean,
    zoomed: Boolean,
    onSelect: (Long?) -> Unit,
    onZoom: (factor: Float, focus: Float) -> Unit,
    onPan: (deltaFraction: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val measurer = rememberTextMeasurer()
    val barColor = MaterialTheme.colorScheme.primary
    val lineColor = MaterialTheme.colorScheme.tertiary
    val avgColor = MaterialTheme.colorScheme.error
    val grid = MaterialTheme.colorScheme.outlineVariant
    val text = MaterialTheme.colorScheme.onSurfaceVariant
    val tipBg = MaterialTheme.colorScheme.inverseSurface
    val tipFg = MaterialTheme.colorScheme.inverseOnSurface

    // pointerInput(Unit) не перезапускається, тому свіжі дані й колбеки читаємо через rememberUpdatedState.
    val currentBuckets by rememberUpdatedState(buckets)
    val currentSelect by rememberUpdatedState(onSelect)
    val currentZoom by rememberUpdatedState(onZoom)
    val currentPan by rememberUpdatedState(onPan)

    Canvas(
        modifier
            .fillMaxWidth()
            .height(260.dp)
            .pointerInput(Unit) {
                val left = 46.dp.toPx()
                val right = 8.dp.toPx()
                detectTapGestures { p ->
                    val plotW = size.width - left - right
                    val idx = EnergyAnalytics.nearestIndex((p.x - left) / plotW, currentBuckets.size)
                    currentSelect(currentBuckets.getOrNull(idx)?.startMs)
                }
            }
            // Свій обробник замість detectTransformGestures: поки масштаб ×1, одним пальцем сторінка
            // прокручується як зазвичай (подія не споживається), а графік реагує лише на щипок двома пальцями.
            .pointerInput(zoomed) {
                val left = 46.dp.toPx()
                val right = 8.dp.toPx()
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        if (zoomed || event.changes.size >= 2) {
                            val plotW = size.width - left - right
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = false)
                            if (zoom != 1f) currentZoom(zoom, ((centroid.x - left) / plotW).coerceIn(0f, 1f))
                            if (pan.x != 0f) currentPan(-pan.x / plotW)
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        val left = 46.dp.toPx()
        val right = 8.dp.toPx()
        val top = 12.dp.toPx()
        val bottom = 26.dp.toPx()
        val plotW = size.width - left - right
        val plotH = size.height - top - bottom
        if (buckets.isEmpty() || plotW <= 0f) return@Canvas

        val yMax = niceMax(max(buckets.maxOf { it.value }, trend.maxOrNull() ?: 0.0) * 1.1)
        fun y(v: Double) = top + plotH - (v / yMax * plotH).toFloat()
        val slot = plotW / buckets.size
        fun cx(i: Int) = left + slot * (i + 0.5f)

        val labelStyle = TextStyle(fontSize = 10.sp, color = text)
        for (t in 0..4) {
            val v = yMax * t / 4
            drawLine(grid, Offset(left, y(v)), Offset(left + plotW, y(v)), strokeWidth = 1.dp.toPx())
            val layout = measurer.measure(formatEnergy(v), labelStyle)
            drawText(layout, topLeft = Offset(left - layout.size.width - 4.dp.toPx(), y(v) - layout.size.height / 2f))
        }

        val spanHours = (buckets.last().startMs - buckets.first().startMs) / HOUR_MS
        val format = if (spanHours > 30) dayFormat else hourFormat
        val labelCount = minOf(buckets.size, 5)
        for (k in 0 until labelCount) {
            val i = if (labelCount == 1) 0 else k * (buckets.size - 1) / (labelCount - 1)
            val layout = measurer.measure(format.format(Date(buckets[i].startMs)), labelStyle)
            val x = (cx(i) - layout.size.width / 2f).coerceIn(0f, size.width - layout.size.width)
            drawText(layout, topLeft = Offset(x, top + plotH + 6.dp.toPx()))
        }

        if (showBars) {
            val barW = slot * 0.7f
            buckets.forEachIndexed { i, b ->
                val selected = b.startMs == selectedStartMs
                drawRect(
                    if (selected) barColor else barColor.copy(alpha = if (showLine) 0.45f else 0.8f),
                    Offset(cx(i) - barW / 2, y(b.value)), Size(barW, top + plotH - y(b.value))
                )
            }
        }

        val avgY = y(average)
        drawLine(
            avgColor, Offset(left, avgY), Offset(left + plotW, avgY), strokeWidth = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
        )

        if (showLine) {
            val path = Path()
            trend.forEachIndexed { i, v -> if (i == 0) path.moveTo(cx(i), y(v)) else path.lineTo(cx(i), y(v)) }
            drawPath(path, lineColor, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
            if (buckets.size <= 30) trend.forEachIndexed { i, v -> drawCircle(lineColor, 3.dp.toPx(), Offset(cx(i), y(v))) }
        }

        val peakIdx = buckets.indexOfFirst { it.startMs == peakStartMs }
        if (peakIdx >= 0) {
            val layout = measurer.measure("пік", TextStyle(fontSize = 10.sp, color = avgColor))
            drawCircle(avgColor, 4.dp.toPx(), Offset(cx(peakIdx), y(buckets[peakIdx].value)))
            drawText(layout, topLeft = Offset(cx(peakIdx) - layout.size.width / 2f, y(buckets[peakIdx].value) - layout.size.height - 5.dp.toPx()))
        }

        val sel = buckets.indexOfFirst { it.startMs == selectedStartMs }
        if (sel >= 0) {
            val b = buckets[sel]
            val from = dayFormat.format(Date(b.startMs))
            val to = hourFormat.format(Date(b.startMs + b.hours * HOUR_MS))
            val vsAvg = if (average > 0) (b.value / average - 1) * 100 else 0.0
            tooltip(
                measurer, "$from–$to\n${formatEnergy(b.value)} МВт·год\n${"%+.0f".format(Locale.US, vsAvg)} % до середнього",
                Offset(cx(sel), y(b.value)), tipBg, tipFg, size
            )
        }
    }
}

// Порівняння зон: вибрані зони яскраві, вимкнені — приглушені. Дотик по стовпчику показує деталі.
@Composable
fun ZoneBarChart(
    totals: Map<EnergyZone, Double>,
    active: Set<EnergyZone>,
    selected: EnergyZone?,
    onSelect: (EnergyZone?) -> Unit,
    modifier: Modifier = Modifier
) {
    val measurer = rememberTextMeasurer()
    val barColor = MaterialTheme.colorScheme.secondary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val text = MaterialTheme.colorScheme.onSurfaceVariant
    val tipBg = MaterialTheme.colorScheme.inverseSurface
    val tipFg = MaterialTheme.colorScheme.inverseOnSurface
    val zones = EnergyZone.entries
    val currentSelect by rememberUpdatedState(onSelect)

    Canvas(
        modifier
            .fillMaxWidth()
            .height(200.dp)
            .pointerInput(Unit) {
                detectTapGestures { p ->
                    val left = 46.dp.toPx()
                    val idx = EnergyAnalytics.nearestIndex((p.x - left) / (size.width - left - 8.dp.toPx()), zones.size)
                    currentSelect(zones.getOrNull(idx))
                }
            }
    ) {
        val left = 46.dp.toPx()
        val top = 12.dp.toPx()
        val bottom = 24.dp.toPx()
        val plotW = size.width - left - 8.dp.toPx()
        val plotH = size.height - top - bottom
        val yMax = niceMax((totals.values.maxOrNull() ?: 0.0) * 1.1)
        fun y(v: Double) = top + plotH - (v / yMax * plotH).toFloat()
        val slot = plotW / zones.size
        val labelStyle = TextStyle(fontSize = 10.sp, color = text)

        for (t in 0..4) {
            val v = yMax * t / 4
            drawLine(grid, Offset(left, y(v)), Offset(left + plotW, y(v)), strokeWidth = 1.dp.toPx())
            val layout = measurer.measure(formatEnergy(v), labelStyle)
            drawText(layout, topLeft = Offset(left - layout.size.width - 4.dp.toPx(), y(v) - layout.size.height / 2f))
        }
        val sum = totals.values.sum()
        zones.forEachIndexed { i, zone ->
            val v = totals[zone] ?: 0.0
            val cx = left + slot * (i + 0.5f)
            val barW = slot * 0.6f
            val alpha = if (zone in active) 1f else 0.3f
            drawRect(
                barColor.copy(alpha = if (zone == selected) 1f else alpha * 0.75f),
                Offset(cx - barW / 2, y(v)), Size(barW, top + plotH - y(v))
            )
            val layout = measurer.measure(zone.short, labelStyle)
            drawText(layout, topLeft = Offset(cx - layout.size.width / 2f, top + plotH + 5.dp.toPx()))
            if (zone == selected) {
                val share = if (sum > 0) v / sum * 100 else 0.0
                tooltip(
                    measurer, "${zone.title}\n${formatEnergy(v)} МВт·год · ${"%.0f".format(Locale.US, share)} %",
                    Offset(cx, y(v)), tipBg, tipFg, size
                )
            }
        }
    }
}
