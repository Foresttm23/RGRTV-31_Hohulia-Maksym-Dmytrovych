package ua.kpi.hydromonitor.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ua.kpi.hydromonitor.model.GaugeStyle
import ua.kpi.hydromonitor.model.Vec3
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

// Пружинна анімація: бульбашка трохи "перелітає" і заспокоюється, як у справжньому рівні.
private val bubbleSpring = spring<Float>(dampingRatio = 0.65f, stiffness = Spring.StiffnessLow)

private fun DrawScope.ticks(center: Offset, radius: Float, count: Int, length: Float, color: Color) {
    repeat(count) { i ->
        val a = 2 * PI * i / count
        val major = i % 3 == 0
        val len = if (major) length else length * 0.55f
        drawLine(
            color,
            Offset(center.x + cos(a).toFloat() * (radius - len), center.y + sin(a).toFloat() * (radius - len)),
            Offset(center.x + cos(a).toFloat() * radius, center.y + sin(a).toFloat() * radius),
            strokeWidth = if (major) 2.dp.toPx() else 1.dp.toPx()
        )
    }
}

// Індикатор нахилу (рівень): бульбашка зміщується в бік піднятого краю. Кільце — допустимий нахил.
@Composable
fun TiltBubble(rollDeg: Float, pitchDeg: Float, limitDeg: Float, style: GaugeStyle, modifier: Modifier = Modifier) {
    val primary = Color(style.palette.primary)
    val warn = Color(style.palette.warn)
    val grid = MaterialTheme.colorScheme.outline
    val out = hypot(rollDeg, pitchDeg) > limitDeg

    // Зміщення нормується до радіуса шкали й обрізається по колу, щоб бульбашка не виходила за межі.
    val nx = rollDeg / style.rangeDeg
    val ny = -pitchDeg / style.rangeDeg
    val len = hypot(nx, ny)
    val k = if (len > 1f) 1f / len else 1f
    val ax by animateFloatAsState(nx * k, bubbleSpring, label = "bubbleX")
    val ay by animateFloatAsState(ny * k, bubbleSpring, label = "bubbleY")
    val color by animateColorAsState(if (out) warn else primary, tween(250), label = "bubbleColor")

    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxWidth(style.sizeScale).aspectRatio(1f)) {
            val c = center
            val r = size.minDimension / 2 - 4.dp.toPx()
            drawCircle(grid.copy(alpha = 0.12f), r, c)
            drawCircle(grid, r, c, style = Stroke(2.dp.toPx()))
            drawCircle(grid.copy(alpha = 0.6f), r * 0.5f, c, style = Stroke(1.dp.toPx()))
            drawCircle(
                warn.copy(alpha = 0.8f), (limitDeg / style.rangeDeg).coerceIn(0.05f, 1f) * r, c,
                style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)))
            )
            drawLine(grid, Offset(c.x - r, c.y), Offset(c.x + r, c.y), strokeWidth = 1.dp.toPx())
            drawLine(grid, Offset(c.x, c.y - r), Offset(c.x, c.y + r), strokeWidth = 1.dp.toPx())
            if (style.ticks) ticks(c, r, 36, 10.dp.toPx(), grid)
            val bubbleR = r * 0.13f
            val p = Offset(c.x + ax * (r - bubbleR), c.y + ay * (r - bubbleR))
            drawCircle(color.copy(alpha = 0.85f), bubbleR, p)
            drawCircle(Color.White.copy(alpha = 0.55f), bubbleR * 0.3f, Offset(p.x - bubbleR * 0.3f, p.y - bubbleR * 0.3f))
        }
    }
}

// Кругова шкала: дуга 270°, що плавно "доганяє" значення; за межею warnAbove міняє колір.
@Composable
fun ArcGauge(
    value: Float,
    max: Float,
    unit: String,
    label: String,
    style: GaugeStyle,
    warnAbove: Float,
    modifier: Modifier = Modifier
) {
    val measurer = rememberTextMeasurer()
    val track = MaterialTheme.colorScheme.surfaceVariant
    val grid = MaterialTheme.colorScheme.outline
    val textColor = MaterialTheme.colorScheme.onSurface
    val fraction by animateFloatAsState((value / max).coerceIn(0f, 1f), tween(350), label = "arc")
    val color by animateColorAsState(
        if (value > warnAbove) Color(style.palette.warn) else Color(style.palette.primary), tween(250), label = "arcColor"
    )

    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxWidth(style.sizeScale).aspectRatio(1f)) {
            val stroke = 16.dp.toPx()
            val d = size.minDimension - stroke
            val topLeft = Offset((size.width - d) / 2, (size.height - d) / 2)
            val arcSize = Size(d, d)
            drawArc(track, 135f, 270f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            drawArc(color, 135f, 270f * fraction, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            if (style.ticks) {
                repeat(11) { i ->
                    val a = Math.toRadians(135.0 + 270.0 * i / 10)
                    val r1 = d / 2 - stroke
                    val r2 = r1 - 8.dp.toPx()
                    drawLine(
                        grid,
                        Offset(center.x + cos(a).toFloat() * r1, center.y + sin(a).toFloat() * r1),
                        Offset(center.x + cos(a).toFloat() * r2, center.y + sin(a).toFloat() * r2),
                        strokeWidth = 1.5.dp.toPx()
                    )
                }
            }
            val big = measurer.measure("%.1f".format(Locale.US, value), TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, color = textColor))
            val small = measurer.measure("$unit\n$label", TextStyle(fontSize = 12.sp, color = textColor))
            drawText(big, topLeft = Offset(center.x - big.size.width / 2f, center.y - big.size.height / 2f - 10.dp.toPx()))
            drawText(small, topLeft = Offset(center.x - small.size.width / 2f, center.y + big.size.height / 2f - 8.dp.toPx()))
        }
    }
}

// Вектор прискорення в площині екрана: стрілка зі зміщенням, що відповідає складовим X/Y.
@Composable
fun VectorPlot(accel: Vec3, maxAccel: Float, style: GaugeStyle, modifier: Modifier = Modifier) {
    val primary = Color(style.palette.primary)
    val grid = MaterialTheme.colorScheme.outline
    val nx = (accel.x / maxAccel)
    val ny = (-accel.y / maxAccel)
    val len = hypot(nx, ny)
    val k = if (len > 1f) 1f / len else 1f
    val ax by animateFloatAsState(nx * k, bubbleSpring, label = "vecX")
    val ay by animateFloatAsState(ny * k, bubbleSpring, label = "vecY")

    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxWidth(style.sizeScale).aspectRatio(1f)) {
            val c = center
            val r = size.minDimension / 2 - 4.dp.toPx()
            listOf(1f, 2f / 3, 1f / 3).forEach { drawCircle(grid.copy(alpha = 0.7f), r * it, c, style = Stroke(1.dp.toPx())) }
            drawLine(grid, Offset(c.x - r, c.y), Offset(c.x + r, c.y), strokeWidth = 1.dp.toPx())
            drawLine(grid, Offset(c.x, c.y - r), Offset(c.x, c.y + r), strokeWidth = 1.dp.toPx())
            if (style.ticks) ticks(c, r, 36, 8.dp.toPx(), grid)

            val tip = Offset(c.x + ax * r, c.y + ay * r)
            drawLine(primary, c, tip, strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
            val angle = kotlin.math.atan2(tip.y - c.y, tip.x - c.x)
            val head = 14.dp.toPx()
            if (hypot(tip.x - c.x, tip.y - c.y) > head) {
                val path = Path().apply {
                    moveTo(tip.x, tip.y)
                    lineTo(tip.x - head * cos(angle - 0.4f), tip.y - head * sin(angle - 0.4f))
                    lineTo(tip.x - head * cos(angle + 0.4f), tip.y - head * sin(angle + 0.4f))
                    close()
                }
                drawPath(path, primary)
            }
            drawCircle(primary, 5.dp.toPx(), c)
        }
    }
}

// Кутова швидкість гіроскопа по трьох осях: смуги від центру вліво/вправо.
@Composable
fun GyroBars(gyro: Vec3, maxDps: Float, style: GaugeStyle, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val primary = Color(style.palette.primary)
    val track = MaterialTheme.colorScheme.surfaceVariant
    val textColor = MaterialTheme.colorScheme.onSurface
    val axes = listOf("X" to gyro.x, "Y" to gyro.y, "Z" to gyro.z)
    val fractions = axes.map { (_, v) -> (Math.toDegrees(v.toDouble()).toFloat() / maxDps).coerceIn(-1f, 1f) }
    val animated = fractions.mapIndexed { i, f -> animateFloatAsState(f, tween(250), label = "gyro$i").value }

    Canvas(modifier.fillMaxWidth().height(96.dp)) {
        val rowH = size.height / 3
        val left = 24.dp.toPx()
        val mid = left + (size.width - left) / 2
        val half = (size.width - left) / 2
        axes.forEachIndexed { i, (name, v) ->
            val cy = rowH * i + rowH / 2
            drawRoundRect(track, Offset(left, cy - 8.dp.toPx()), Size(size.width - left, 16.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()))
            val w = animated[i] * half
            drawRect(primary, Offset(if (w >= 0) mid else mid + w, cy - 8.dp.toPx()), Size(kotlin.math.abs(w), 16.dp.toPx()))
            drawLine(textColor, Offset(mid, cy - 10.dp.toPx()), Offset(mid, cy + 10.dp.toPx()), strokeWidth = 1.dp.toPx())
            val label = measurer.measure(name, TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = textColor))
            drawText(label, topLeft = Offset(0f, cy - label.size.height / 2f))
            val value = measurer.measure("%.0f °/с".format(Locale.US, Math.toDegrees(v.toDouble())), TextStyle(fontSize = 11.sp, color = textColor))
            drawText(value, topLeft = Offset(size.width - value.size.width - 6.dp.toPx(), cy - value.size.height / 2f))
        }
    }
}
