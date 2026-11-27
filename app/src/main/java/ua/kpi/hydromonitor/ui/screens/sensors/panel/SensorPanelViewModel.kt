package ua.kpi.hydromonitor.ui.screens.sensors.panel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ua.kpi.hydromonitor.data.source.SensorSource
import ua.kpi.hydromonitor.logic.SensorValidator
import ua.kpi.hydromonitor.logic.ThresholdRule
import ua.kpi.hydromonitor.logic.applyQuery
import ua.kpi.hydromonitor.model.HydroSensor
import ua.kpi.hydromonitor.model.SensorQuery
import ua.kpi.hydromonitor.model.SensorReading
import ua.kpi.hydromonitor.model.SensorSort
import ua.kpi.hydromonitor.model.ThresholdAlert
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SensorPanelState(
    val supported: Set<HydroSensor> = emptySet(),
    val selected: Set<HydroSensor> = emptySet(),
    val latest: Map<HydroSensor, SensorReading> = emptyMap(),
    val history: Map<HydroSensor, List<Float>> = emptyMap(),
    val thresholds: Map<HydroSensor, Double> = HydroSensor.entries.associateWith { it.defaultThreshold },
    val exceeded: Set<HydroSensor> = emptySet(),
    val alerts: List<ThresholdAlert> = emptyList(),
    val errors: Map<HydroSensor, String> = emptyMap(),
    val accepted: Int = 0,
    val rejected: Int = 0,
    val log: List<SensorReading> = emptyList(),
    val query: SensorQuery = SensorQuery(),
    val overload: Boolean = false
) {
    val table: List<SensorReading> get() = log.applyQuery(query, thresholds)
}

private const val HISTORY_SIZE = 60
private const val LOG_SIZE = 200
private const val ALERTS_SIZE = 20

class SensorPanelViewModel(
    private val source: SensorSource,
    private val overload: MutableStateFlow<Boolean> = MutableStateFlow(false),
    // Телефонні датчики віддають 15–60 відліків/с: для таблиці й карток достатньо кількох на секунду.
    private val minIntervalMs: Long = 250
) : ViewModel() {
    private val _state = MutableStateFlow(SensorPanelState(supported = source.supported, overload = overload.value))
    val uiState: StateFlow<SensorPanelState> = _state.asStateFlow()

    private val jobs = mutableMapOf<HydroSensor, Job>()
    private val lastAcceptedAt = mutableMapOf<HydroSensor, Long>()

    init {
        source.supported.forEach(::subscribe)
        viewModelScope.launch { overload.collect { v -> _state.update { it.copy(overload = v) } } }
    }

    // Потік підписується лише поки датчик обраний; скасування job знімає слухача SensorManager.
    private fun subscribe(sensor: HydroSensor) {
        _state.update { it.copy(selected = it.selected + sensor, errors = it.errors - sensor) }
        jobs[sensor] = viewModelScope.launch {
            source.readings(sensor)
                .catch { e -> _state.update { it.copy(errors = it.errors + (sensor to (e.message ?: "Помилка датчика"))) } }
                .collect(::onReading)
        }
    }

    fun toggleSensor(sensor: HydroSensor) {
        if (sensor !in source.supported) return
        if (sensor in _state.value.selected) {
            jobs.remove(sensor)?.cancel()
            lastAcceptedAt.remove(sensor)
            _state.update {
                it.copy(
                    selected = it.selected - sensor, latest = it.latest - sensor, history = it.history - sensor,
                    exceeded = it.exceeded - sensor
                )
            }
        } else {
            subscribe(sensor)
        }
    }

    private fun onReading(r: SensorReading) {
        if (!SensorValidator.isValid(r.sensor, r.value)) {
            _state.update { it.copy(rejected = it.rejected + 1) }
            return
        }
        val last = lastAcceptedAt[r.sensor]
        if (last != null && r.timestampMs - last < minIntervalMs) return
        lastAcceptedAt[r.sensor] = r.timestampMs

        _state.update { s ->
            val threshold = s.thresholds.getValue(r.sensor)
            val was = r.sensor in s.exceeded
            val now = ThresholdRule.isExceeded(r.value, threshold, was)
            val newAlert = if (now && !was) listOf(ThresholdAlert(r.sensor, r.value, threshold, r.timestampMs)) else emptyList()
            s.copy(
                latest = s.latest + (r.sensor to r),
                history = s.history + (r.sensor to ((s.history[r.sensor].orEmpty() + r.value.toFloat()).takeLast(HISTORY_SIZE))),
                exceeded = if (now) s.exceeded + r.sensor else s.exceeded - r.sensor,
                alerts = (newAlert + s.alerts).take(ALERTS_SIZE),
                log = (listOf(r) + s.log).take(LOG_SIZE),
                accepted = s.accepted + 1
            )
        }
    }

    fun setThreshold(sensor: HydroSensor, value: Double) = _state.update { s ->
        val latest = s.latest[sensor]
        val was = sensor in s.exceeded
        val now = latest != null && ThresholdRule.isExceeded(latest.value, value, was)
        val newAlert = if (now && !was) listOf(ThresholdAlert(sensor, latest!!.value, value, latest.timestampMs)) else emptyList()
        s.copy(
            thresholds = s.thresholds + (sensor to value),
            exceeded = if (now) s.exceeded + sensor else s.exceeded - sensor,
            alerts = (newAlert + s.alerts).take(ALERTS_SIZE)
        )
    }

    fun setOverload(enabled: Boolean) {
        overload.value = enabled
    }

    fun toggleTypeFilter(sensor: HydroSensor) = changeQuery {
        it.copy(types = if (sensor in it.types) it.types - sensor else it.types + sensor)
    }

    fun setRatioRange(range: ClosedFloatingPointRange<Float>) = changeQuery { it.copy(ratioRange = range) }

    fun setSort(sort: SensorSort) = changeQuery { it.copy(sort = sort) }

    fun toggleDirection() = changeQuery { it.copy(descending = !it.descending) }

    fun resetFilters() = changeQuery { SensorQuery() }

    private fun changeQuery(transform: (SensorQuery) -> SensorQuery) =
        _state.update { it.copy(query = transform(it.query)) }
}
