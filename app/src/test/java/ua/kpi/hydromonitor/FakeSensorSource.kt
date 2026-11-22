package ua.kpi.hydromonitor

import ua.kpi.hydromonitor.data.source.SensorSource
import ua.kpi.hydromonitor.model.HydroSensor
import ua.kpi.hydromonitor.model.SensorReading
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlin.math.abs
import kotlin.math.sqrt

// Гаряче джерело: тест сам вирішує, коли й що "виміряв" датчик; active рахує живі підписки (слухачі SensorManager).
class FakeSensorSource(override val supported: Set<HydroSensor> = HydroSensor.entries.toSet()) : SensorSource {
    private val flows = HydroSensor.entries.associateWith { MutableSharedFlow<SensorReading>() }
    val active = HydroSensor.entries.associateWith { 0 }.toMutableMap()

    override fun readings(sensor: HydroSensor): Flow<SensorReading> = flows.getValue(sensor)
        .onStart { active[sensor] = active.getValue(sensor) + 1 }
        .onCompletion { active[sensor] = active.getValue(sensor) - 1 }

    suspend fun emit(sensor: HydroSensor, value: Double, ts: Long) =
        flows.getValue(sensor).emit(SensorReading(sensor, value, ts))

    suspend fun emitAccel(x: Float, y: Float, z: Float, ts: Long = 0) {
        val value = abs(sqrt((x * x + y * y + z * z).toDouble()) - 9.80665)
        flows.getValue(HydroSensor.VIBRATION).emit(SensorReading(HydroSensor.VIBRATION, value, ts, x, y, z))
    }

    suspend fun emitGyro(x: Float, y: Float, z: Float, ts: Long = 0) {
        val value = Math.toDegrees(sqrt((x * x + y * y + z * z).toDouble()))
        flows.getValue(HydroSensor.ROTATION).emit(SensorReading(HydroSensor.ROTATION, value, ts, x, y, z))
    }
}
