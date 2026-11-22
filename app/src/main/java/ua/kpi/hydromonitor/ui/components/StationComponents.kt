package ua.kpi.hydromonitor.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Water
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ua.kpi.hydromonitor.logic.LevelStatus
import java.util.Locale

fun levelStatusColor(status: LevelStatus): Color = when (status) {
    LevelStatus.LOW -> Color(0xFFF9A825)
    LevelStatus.NORMAL -> Color(0xFF2E7D32)
    LevelStatus.HIGH -> Color(0xFFEF6C00)
    LevelStatus.CRITICAL -> Color(0xFFC62828)
}


/** Картка рівня верхнього б'єфу зі шкалою заповнення та статусом відносно НПР. */
@Composable
fun WaterLevelCard(
    level: Float,
    normalLevel: Float,
    fill: Float,
    status: LevelStatus,
    modifier: Modifier = Modifier,
    footer: String? = null
) {
    val animatedLevel by animateFloatAsState(level, tween(800), label = "level")
    val animatedFill by animateFloatAsState(fill, tween(800), label = "fill")
    val color = levelStatusColor(status)

    Card(
        modifier = modifier.fillMaxWidth().testTag("water_level_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Water, null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    "Рівень верхнього б'єфу",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 8.dp).weight(1f)
                )
                StatusPill(status.title.substringBefore(" —"), color)
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    String.format(Locale.getDefault(), "%.1f", animatedLevel),
                    fontSize = 44.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    " м  · НПР ${String.format(Locale.getDefault(), "%.1f", normalLevel)} м",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            Box(
                Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp))
                    .background(Color.White.copy(alpha = 0.5f))
            ) {
                Box(Modifier.fillMaxWidth(animatedFill).height(12.dp).background(color))
            }
            Text(footer ?: status.title, style = MaterialTheme.typography.bodyMedium, color = color, fontWeight = FontWeight.SemiBold)
        }
    }
}
