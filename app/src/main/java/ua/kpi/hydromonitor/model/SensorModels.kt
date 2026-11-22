package ua.kpi.hydromonitor.model

enum class HydroSensor(
    val title: String,
    val role: String,
    val unit: String,
    val plausible: ClosedFloatingPointRange<Double>,
    val defaultThreshold: Double,
    val simulated: Boolean
) {
    VIBRATION("Вібрація", "Акселерометр: вібрація гідроагрегата", "м/с²", 0.0..40.0, 2.0, false),
    ROTATION("Нахил/хитання", "Гіроскоп: кутова швидкість опори", "°/с", 0.0..2000.0, 30.0, false),
    LIGHT("Освітленість", "Датчик світла: машинний зал", "лк", 0.0..100_000.0, 5_000.0, false),
    PRESSURE("Атм. тиск", "Барометр: поправка до рівня води", "гПа", 300.0..1100.0, 1030.0, false),
    TEMPERATURE("Температура", "Температура повітря в галереї греблі", "°C", -40.0..85.0, 35.0, false),
    VOLTAGE("Напруга", "Напруга на виводах генератора (SCADA)", "кВ", 0.0..20.0, 11.0, true),
    CURRENT("Струм", "Струм статора генератора (SCADA)", "кА", 0.0..15.0, 8.0, true)
}

// value — те, що порівнюється з порогом і малюється; x/y/z — сирі осі (для акселерометра й гіроскопа).
data class SensorReading(
    val sensor: HydroSensor,
    val value: Double,
    val timestampMs: Long,
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f
)

data class ThresholdAlert(val sensor: HydroSensor, val value: Double, val threshold: Double, val timestampMs: Long)

enum class SensorSort(val title: String) {
    TIME("Час"), VALUE("Значення"), TYPE("Тип"), RATIO("% від порога")
}

data class SensorQuery(
    val types: Set<HydroSensor> = emptySet(),
    val ratioRange: ClosedFloatingPointRange<Float> = 0f..1.5f,
    val sort: SensorSort = SensorSort.TIME,
    val descending: Boolean = true
)
