package ua.kpi.hydromonitor.data.source

import ua.kpi.hydromonitor.model.EnergySample
import ua.kpi.hydromonitor.model.EnergyZone
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.random.Random

interface EnergyDataSource {
    fun history(): List<EnergySample>
    fun live(): Flow<EnergySample>
}

// Детермінована імітація власних потреб ГЕС: добовий профіль (ранковий і вечірній піки) + шум.
class SimulatedEnergySource(
    private val endMs: Long = System.currentTimeMillis() / HOUR_MS * HOUR_MS,
    private val historyHours: Int = 168,
    private val tickMs: Long = 2_000,
    seed: Int = 11
) : EnergyDataSource {
    private val random = Random(seed)

    private val base = mapOf(
        EnergyZone.TURBINES to 3.4, EnergyZone.SPILLWAY to 1.1,
        EnergyZone.SWITCHYARD to 2.3, EnergyZone.AUXILIARY to 0.9
    )

    private fun sampleAt(timeMs: Long): EnergySample {
        val hour = (timeMs / HOUR_MS % 24).toInt()
        // Два піки на добу (≈8:00 і ≈19:00): cos з періодом 12 год, зміщений на 7:00.
        val daily = 1.0 + 0.28 * cos(2 * PI * (hour - 7) / 12.0)
        return EnergySample(timeMs, base.mapValues { (zone, b) ->
            // Затвори працюють нерівномірно: імітуємо їх короткі сплески.
            val spike = if (zone == EnergyZone.SPILLWAY && random.nextInt(8) == 0) 1.8 else 1.0
            (b * daily * spike + random.nextDouble(-0.12, 0.12)).coerceAtLeast(0.1)
        })
    }

    override fun history(): List<EnergySample> =
        (historyHours - 1 downTo 0).map { sampleAt(endMs - it * HOUR_MS) }

    // Кожен тик — наступна година симульованого часу (прискорена демонстрація «живих» даних).
    override fun live(): Flow<EnergySample> = flow {
        var t = endMs
        while (true) {
            delay(tickMs)
            t += HOUR_MS
            emit(sampleAt(t))
        }
    }

    private companion object {
        const val HOUR_MS = 3_600_000L
    }
}
