package ua.kpi.hydromonitor.logic

import ua.kpi.hydromonitor.model.HydroSensor
import ua.kpi.hydromonitor.model.SensorQuery
import ua.kpi.hydromonitor.model.SensorReading
import ua.kpi.hydromonitor.model.SensorSort

object SensorValidator {
    // NaN/∞ і значення поза фізичним діапазоном — збій датчика, а не вимір.
    fun isValid(sensor: HydroSensor, value: Double) = value.isFinite() && value in sensor.plausible
}

// Поріг спрацьовує на ≥, а скидається лише нижче 95 %: біля порога значення "дрижить", без гістерезису
// кожне коливання давало б нове сповіщення.
object ThresholdRule {
    const val RESET_RATIO = 0.95

    fun isExceeded(value: Double, threshold: Double, wasExceeded: Boolean) =
        if (wasExceeded) value >= threshold * RESET_RATIO else value >= threshold
}

fun List<SensorReading>.applyQuery(query: SensorQuery, thresholds: Map<HydroSensor, Double>): List<SensorReading> {
    fun ratio(r: SensorReading) = (r.value / (thresholds[r.sensor] ?: r.sensor.defaultThreshold)).toFloat()
    val filtered = filter { (query.types.isEmpty() || it.sensor in query.types) && ratio(it) in query.ratioRange }
    val comparator: Comparator<SensorReading> = when (query.sort) {
        SensorSort.TIME -> compareBy { it.timestampMs }
        SensorSort.VALUE -> compareBy { it.value }
        SensorSort.TYPE -> compareBy<SensorReading> { it.sensor.ordinal }.thenBy { it.timestampMs }
        SensorSort.RATIO -> compareBy { ratio(it) }
    }
    return filtered.sortedWith(if (query.descending) comparator.reversed() else comparator)
}
