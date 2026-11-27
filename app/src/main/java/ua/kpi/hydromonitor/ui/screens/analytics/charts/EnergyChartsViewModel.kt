package ua.kpi.hydromonitor.ui.screens.analytics.charts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ua.kpi.hydromonitor.data.source.EnergyDataSource
import ua.kpi.hydromonitor.logic.EnergyAnalytics
import ua.kpi.hydromonitor.model.EnergyBucket
import ua.kpi.hydromonitor.model.EnergyRange
import ua.kpi.hydromonitor.model.EnergySample
import ua.kpi.hydromonitor.model.EnergyStats
import ua.kpi.hydromonitor.model.EnergyZone
import ua.kpi.hydromonitor.model.ZoomState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val HOUR_MS = 3_600_000L
private const val MAX_SAMPLES = 336

// Зберігаємо лише "сирі" вибір користувача й дані; усе, що малюється, виводиться з них при читанні,
// тому графіки неможливо розсинхронізувати зі станом.
data class EnergyUiState(
    val samples: List<EnergySample> = emptyList(),
    val range: EnergyRange = EnergyRange.DAY,
    val zones: Set<EnergyZone> = EnergyZone.entries.toSet(),
    val zoom: ZoomState = ZoomState(),
    val selectedStartMs: Long? = null,
    val live: Boolean = false,
    val showLine: Boolean = true,
    val showBars: Boolean = true
) {
    val windowSamples: List<EnergySample> get() = EnergyAnalytics.window(samples, range)
    val buckets: List<EnergyBucket> get() = EnergyAnalytics.buckets(windowSamples, range.bucketHours, zones)
    val visibleBuckets: List<EnergyBucket> get() = buckets.let { it.slice(zoom.visible(it.size)) }
    val stats: EnergyStats get() = EnergyAnalytics.stats(visibleBuckets)
    val trend: List<Double> get() = EnergyAnalytics.movingAverage(visibleBuckets.map { it.value })
    val selected: EnergyBucket? get() = visibleBuckets.firstOrNull { it.startMs == selectedStartMs }

    val zoneTotals: Map<EnergyZone, Double>
        get() {
            val v = visibleBuckets
            if (v.isEmpty()) return EnergyZone.entries.associateWith { 0.0 }
            val to = v.last().let { it.startMs + it.hours * HOUR_MS }
            return EnergyAnalytics.zoneTotals(windowSamples.filter { it.timeMs >= v.first().startMs && it.timeMs < to })
        }
}

class EnergyChartsViewModel(private val source: EnergyDataSource) : ViewModel() {
    private val _state = MutableStateFlow(EnergyUiState(samples = source.history()))
    val uiState: StateFlow<EnergyUiState> = _state.asStateFlow()

    private var liveJob: Job? = null

    fun setRange(range: EnergyRange) = _state.update { it.copy(range = range, zoom = ZoomState(), selectedStartMs = null) }

    fun toggleZone(zone: EnergyZone) = _state.update {
        // Порожній набір зон дав би пустий графік без пояснення — останню зону вимкнути не можна.
        val next = if (zone in it.zones) it.zones - zone else it.zones + zone
        if (next.isEmpty()) it else it.copy(zones = next)
    }

    fun zoomBy(factor: Float, focus: Float = 0.5f) = _state.update { it.copy(zoom = it.zoom.zoomBy(factor, focus)) }

    fun pan(deltaFraction: Float) = _state.update { it.copy(zoom = it.zoom.panBy(deltaFraction)) }

    fun resetZoom() = _state.update { it.copy(zoom = ZoomState()) }

    fun select(startMs: Long?) = _state.update { it.copy(selectedStartMs = if (it.selectedStartMs == startMs) null else startMs) }

    fun setShowLine(value: Boolean) = _state.update { it.copy(showLine = value || !it.showBars) }

    fun setShowBars(value: Boolean) = _state.update { it.copy(showBars = value || !it.showLine) }

    fun setLive(enabled: Boolean) {
        _state.update { it.copy(live = enabled) }
        liveJob?.cancel()
        if (!enabled) return
        liveJob = viewModelScope.launch {
            source.live().collect { s -> _state.update { it.copy(samples = (it.samples + s).takeLast(MAX_SAMPLES)) } }
        }
    }
}
