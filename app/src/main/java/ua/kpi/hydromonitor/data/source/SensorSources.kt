package ua.kpi.hydromonitor.data.source

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import ua.kpi.hydromonitor.model.HydroSensor
import ua.kpi.hydromonitor.model.SensorReading
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class SensorUnavailableException(message: String) : Exception(message)

interface SensorSource {
    val supported: Set<HydroSensor>
    fun readings(sensor: HydroSensor): Flow<SensorReading>
}

class PhoneSensorSource(context: Context) : SensorSource {
    private val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val androidTypes = mapOf(
        HydroSensor.VIBRATION to Sensor.TYPE_ACCELEROMETER,
        HydroSensor.ROTATION to Sensor.TYPE_GYROSCOPE,
        HydroSensor.LIGHT to Sensor.TYPE_LIGHT,
        HydroSensor.PRESSURE to Sensor.TYPE_PRESSURE,
        HydroSensor.TEMPERATURE to Sensor.TYPE_AMBIENT_TEMPERATURE
    )

    override val supported: Set<HydroSensor> =
        androidTypes.filter { manager.getDefaultSensor(it.value) != null }.keys

    // Підписка на SensorManager живе рівно стільки, скільки збирається потік: awaitClose знімає слухача,
    // тому вимкнений у панелі датчик справді перестає споживати батарею.
    override fun readings(sensor: HydroSensor): Flow<SensorReading> = callbackFlow {
        val hardware = androidTypes[sensor]?.let(manager::getDefaultSensor)
        if (hardware == null) {
            close(SensorUnavailableException("Датчик «${sensor.title}» відсутній на пристрої"))
            return@callbackFlow
        }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                trySend(convert(sensor, event.values))
            }

            override fun onAccuracyChanged(s: Sensor?, accuracy: Int) = Unit
        }
        manager.registerListener(listener, hardware, SensorManager.SENSOR_DELAY_UI)
        awaitClose { manager.unregisterListener(listener) }
    }.conflate()

    private fun convert(sensor: HydroSensor, v: FloatArray): SensorReading {
        val now = System.currentTimeMillis()
        val x = v.getOrElse(0) { 0f }
        val y = v.getOrElse(1) { 0f }
        val z = v.getOrElse(2) { 0f }
        val norm = sqrt((x * x + y * y + z * z).toDouble())
        val value = when (sensor) {
            // Спокійний акселерометр показує лише g; вібрація — це відхилення модуля від g.
            HydroSensor.VIBRATION -> abs(norm - SensorManager.GRAVITY_EARTH)
            HydroSensor.ROTATION -> norm * 180 / PI
            else -> x.toDouble()
        }
        return SensorReading(sensor, value, now, x, y, z)
    }
}

// Напруга й струм генератора — кіберфізичні дані SCADA, яких немає в телефоні.
class SimulatedElectricSource(
    private val periodMs: Long = 500,
    private val overload: () -> Boolean = { false }
) : SensorSource {
    override val supported = setOf(HydroSensor.VOLTAGE, HydroSensor.CURRENT)

    override fun readings(sensor: HydroSensor): Flow<SensorReading> = flow {
        val random = Random(sensor.ordinal)
        var tick = 0
        while (true) {
            tick++
            val overloaded = overload()
            val value = when (sensor) {
                HydroSensor.VOLTAGE -> (if (overloaded) 9.8 else 10.5) + 0.15 * sin(tick / 6.0) + random.nextDouble(-0.05, 0.05)
                else -> (if (overloaded) 9.2 else 5.4) + 0.6 * sin(tick / 4.0) + random.nextDouble(-0.1, 0.1)
            }
            // Кожен 17-й відлік — збій АЦП (від'ємне значення), щоб було що відсіювати валідацією.
            emit(SensorReading(sensor, if (tick % 17 == 0) -1.0 else value, System.currentTimeMillis()))
            delay(periodMs)
        }
    }
}

class CompositeSensorSource(private val sources: List<SensorSource>) : SensorSource {
    override val supported: Set<HydroSensor> = sources.flatMap { it.supported }.toSet()

    override fun readings(sensor: HydroSensor): Flow<SensorReading> =
        sources.first { sensor in it.supported }.readings(sensor)
}

// Один набір датчиків на процес: прапорець перевантаження спільний для панелі та сповіщень.
object SensorHub {
    val overload = MutableStateFlow(false)

    @Volatile
    private var source: SensorSource? = null

    fun source(context: Context): SensorSource = source ?: synchronized(this) {
        source ?: CompositeSensorSource(
            listOf(PhoneSensorSource(context.applicationContext), SimulatedElectricSource(overload = { overload.value }))
        ).also { source = it }
    }
}
