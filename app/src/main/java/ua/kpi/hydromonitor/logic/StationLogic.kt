package ua.kpi.hydromonitor.logic

import ua.kpi.hydromonitor.model.HydroOperatingMode
import ua.kpi.hydromonitor.model.HydroStationData

/** Стан рівня верхнього б'єфу відносно нормального підпірного рівня (НПР). */
enum class LevelStatus(val title: String) {
    LOW("Нижче норми — обмежити скидання"),
    NORMAL("У межах норми"),
    HIGH("Вище НПР — збільшити скидання"),
    CRITICAL("Наближення до ФПР — аварійний скид")
}

/** Показники станції в обраному режимі. */
data class ModeMetrics(
    val flowM3s: Double,
    val powerMw: Double,
    val dailyGenerationMwh: Double
)

object StationLogic {
    /** Допуск нижче НПР, у межах якого рівень ще вважається нормальним, м. */
    const val LOW_TOLERANCE_M = 2.0f

    /** Перевищення НПР, після якого рівень вважається критичним (форсований підпірний рівень), м. */
    const val CRITICAL_EXCESS_M = 1.5f

    fun levelStatus(level: Float, normal: Float): LevelStatus = when {
        level >= normal + CRITICAL_EXCESS_M -> LevelStatus.CRITICAL
        level > normal -> LevelStatus.HIGH
        level < normal - LOW_TOLERANCE_M -> LevelStatus.LOW
        else -> LevelStatus.NORMAL
    }

    /** Частка заповнення шкали рівня: від (НПР − 20 м) до (НПР + 5 м). */
    fun levelFill(level: Float, normal: Float): Float = ((level - (normal - 20f)) / 25f).coerceIn(0f, 1f)

    /** Коефіцієнт витрати через турбіни для режиму відносно поточної витрати. */
    fun flowFactor(mode: HydroOperatingMode): Double = when (mode) {
        HydroOperatingMode.NORMAL_FLOW -> 1.0
        HydroOperatingMode.PEAK_LOAD -> 1.4
        HydroOperatingMode.FLOOD_CONTROL -> 1.8
        HydroOperatingMode.ECO_MINIMUM -> 0.3
    }

    /** Потужність і виробіток станції в режимі [mode] за формулою P = η·ρ·g·Q·H. */
    fun metricsFor(station: HydroStationData, mode: HydroOperatingMode): ModeMetrics {
        val flow = station.waterFlowRateM3PerSec * flowFactor(mode)
        val result = HydroCalculator.calculateEnergy(
            HydroCalculatorInput(waterHeadMeters = station.waterHeadMeters.toDouble(), waterFlowM3PerSec = flow)
        )
        return ModeMetrics(flowM3s = flow, powerMw = result.powerMw, dailyGenerationMwh = result.dailyGenerationMwh)
    }

}

/** Розрахунки холостого водоскиду. */
object SpillwayLogic {
    /** Пропускна здатність одного холостого затвора при повному відкритті, м³/с. */
    const val GATE_CAPACITY_M3S = 250.0

    fun spillwayFlow(gates: List<Float>): Double = gates.sumOf { it.toDouble() } / 100.0 * GATE_CAPACITY_M3S

    fun isEmergency(gates: List<Float>): Boolean = gates.isNotEmpty() && gates.all { it >= 100f }
}
