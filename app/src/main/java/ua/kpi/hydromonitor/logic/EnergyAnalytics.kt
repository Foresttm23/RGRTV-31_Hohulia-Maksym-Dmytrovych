package ua.kpi.hydromonitor.logic

import ua.kpi.hydromonitor.model.EnergyBucket
import ua.kpi.hydromonitor.model.EnergyRange
import ua.kpi.hydromonitor.model.EnergySample
import ua.kpi.hydromonitor.model.EnergyStats
import ua.kpi.hydromonitor.model.EnergyZone

object EnergyAnalytics {
    fun window(samples: List<EnergySample>, range: EnergyRange) = samples.takeLast(range.hours)

    // Групуємо з КІНЦЯ: найсвіжіший стовпчик завжди повний, а неповний (старіші дані) — перший.
    fun buckets(samples: List<EnergySample>, bucketHours: Int, zones: Set<EnergyZone>): List<EnergyBucket> =
        samples.asReversed().chunked(bucketHours).reversed().map { chunk ->
            val ordered = chunk.asReversed()
            EnergyBucket(ordered.first().timeMs, ordered.size, ordered.sumOf { it.total(zones) })
        }

    fun stats(buckets: List<EnergyBucket>) = EnergyStats(
        total = buckets.sumOf { it.value },
        average = if (buckets.isEmpty()) 0.0 else buckets.sumOf { it.value } / buckets.size,
        peak = buckets.maxByOrNull { it.value },
        min = buckets.minByOrNull { it.value }
    )

    fun zoneTotals(samples: List<EnergySample>): Map<EnergyZone, Double> =
        EnergyZone.entries.associateWith { z -> samples.sumOf { it.zones[z] ?: 0.0 } }

    // Ковзне середнє по 3 стовпчиках — лінія тренду для того самого набору даних.
    fun movingAverage(values: List<Double>, window: Int = 3): List<Double> =
        values.indices.map { i -> values.subList(maxOf(0, i - window + 1), i + 1).average() }

    // Вибір точки дотиком: індекс найближчого з count рівновіддалених стовпчиків за часткою ширини.
    fun nearestIndex(xFraction: Float, count: Int): Int =
        if (count == 0) -1 else (xFraction * count).toInt().coerceIn(0, count - 1)
}
