package ua.kpi.hydromonitor.ui.screens.sensors.tilt

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ua.kpi.hydromonitor.data.source.SensorSource
import ua.kpi.hydromonitor.logic.SensorValidator
import ua.kpi.hydromonitor.logic.TiltMath
import ua.kpi.hydromonitor.model.GaugePalette
import ua.kpi.hydromonitor.model.GaugeStyle
import ua.kpi.hydromonitor.model.HydroSensor
import ua.kpi.hydromonitor.model.Vec3
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.hypot

data class TiltUiState(
    val accelAvailable: Boolean = true,
    val gyroAvailable: Boolean = true,
    val accel: Vec3 = Vec3(),
    val gyro: Vec3 = Vec3(),
    // Згладжені, але ще не відкалібровані кути; нуль користувача віднімається лише при читанні.
    val smoothRoll: Double = 0.0,
    val smoothPitch: Double = 0.0,
    val zeroRoll: Double = 0.0,
    val zeroPitch: Double = 0.0,
    val hasData: Boolean = false,
    val limitDeg: Float = 5f,
    val smoothing: Float = 0.25f,
    val style: GaugeStyle = GaugeStyle(),
    val error: String? = null
) {
    val rollDeg: Double get() = smoothRoll - zeroRoll
    val pitchDeg: Double get() = smoothPitch - zeroPitch
    val totalDeg: Double get() = hypot(rollDeg, pitchDeg)
    val outOfLimit: Boolean get() = totalDeg > limitDeg
    val gyroDps: Double get() = Math.toDegrees(hypot(hypot(gyro.x.toDouble(), gyro.y.toDouble()), gyro.z.toDouble()))
}

class TiltViewModel(private val source: SensorSource) : ViewModel() {
    private val _state = MutableStateFlow(
        TiltUiState(
            accelAvailable = HydroSensor.VIBRATION in source.supported,
            gyroAvailable = HydroSensor.ROTATION in source.supported
        )
    )
    val uiState: StateFlow<TiltUiState> = _state.asStateFlow()

    init {
        if (_state.value.accelAvailable) viewModelScope.launch {
            source.readings(HydroSensor.VIBRATION)
                .catch { e -> _state.update { it.copy(error = e.message) } }
                .collect { r ->
                    if (!SensorValidator.isValid(r.sensor, r.value)) return@collect
                    val raw = Vec3(r.x, r.y, r.z)
                    val tilt = TiltMath.fromAccel(raw)
                    _state.update {
                        it.copy(
                            accel = raw, hasData = true,
                            smoothRoll = TiltMath.lowPass(if (it.hasData) it.smoothRoll else null, tilt.rollDeg, it.smoothing),
                            smoothPitch = TiltMath.lowPass(if (it.hasData) it.smoothPitch else null, tilt.pitchDeg, it.smoothing)
                        )
                    }
                }
        }
        if (_state.value.gyroAvailable) viewModelScope.launch {
            source.readings(HydroSensor.ROTATION)
                .catch { e -> _state.update { it.copy(error = e.message) } }
                .collect { r ->
                    if (SensorValidator.isValid(r.sensor, r.value)) _state.update { it.copy(gyro = Vec3(r.x, r.y, r.z)) }
                }
        }
    }

    // «Нуль» — поточне положення: корисно, коли телефон закріплено на похилій поверхні.
    fun calibrate() = _state.update { it.copy(zeroRoll = it.smoothRoll, zeroPitch = it.smoothPitch) }

    fun resetCalibration() = _state.update { it.copy(zeroRoll = 0.0, zeroPitch = 0.0) }

    fun setLimit(deg: Float) = _state.update { it.copy(limitDeg = deg) }

    fun setSmoothing(alpha: Float) = _state.update { it.copy(smoothing = alpha) }

    fun setPalette(p: GaugePalette) = changeStyle { it.copy(palette = p) }

    fun setSizeScale(v: Float) = changeStyle { it.copy(sizeScale = v) }

    fun setRange(deg: Float) = changeStyle { it.copy(rangeDeg = deg) }

    fun setTicks(v: Boolean) = changeStyle { it.copy(ticks = v) }

    private fun changeStyle(t: (GaugeStyle) -> GaugeStyle) = _state.update { it.copy(style = t(it.style)) }
}
