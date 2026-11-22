package ua.kpi.hydromonitor.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import ua.kpi.hydromonitor.model.HydroSensor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatSensorValue(sensor: HydroSensor, value: Double): String = when (sensor) {
    HydroSensor.LIGHT -> "%.0f".format(Locale.US, value)
    HydroSensor.PRESSURE -> "%.1f".format(Locale.US, value)
    else -> "%.2f".format(Locale.US, value)
}

fun formatClock(timestampMs: Long): String = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(timestampMs))

// Мініграфік історії з пунктирною лінією порога; шкала Y підганяється так, щоб поріг завжди був у кадрі.
@Composable
fun Sparkline(
    values: List<Float>,
    threshold: Float,
    lineColor: Color,
    thresholdColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier.fillMaxWidth().height(72.dp)) {
        if (values.size < 2) return@Canvas
        val lo = minOf(values.min(), threshold)
        val hi = maxOf(values.max(), threshold)
        val span = (hi - lo).takeIf { it > 1e-6f } ?: 1f
        fun y(v: Float) = size.height - (v - lo) / span * size.height * 0.9f - size.height * 0.05f
        val step = size.width / (values.size - 1)

        val thresholdY = y(threshold)
        drawLine(
            thresholdColor, Offset(0f, thresholdY), Offset(size.width, thresholdY), strokeWidth = 2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
        )
        val path = Path().apply {
            values.forEachIndexed { i, v -> if (i == 0) moveTo(0f, y(v)) else lineTo(i * step, y(v)) }
        }
        drawPath(path, lineColor, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(lineColor, 4.dp.toPx(), Offset((values.size - 1) * step, y(values.last())))
    }
}
