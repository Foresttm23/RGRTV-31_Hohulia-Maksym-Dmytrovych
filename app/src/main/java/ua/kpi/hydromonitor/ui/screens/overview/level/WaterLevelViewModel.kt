package ua.kpi.hydromonitor.ui.screens.overview.level

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import ua.kpi.hydromonitor.logic.HydroCalculator
import ua.kpi.hydromonitor.logic.LevelStatus
import ua.kpi.hydromonitor.logic.StationLogic
import ua.kpi.hydromonitor.model.HydroStationData

data class WaterLevelUiState(val station: HydroStationData = HydroStationData()) {
    val status: LevelStatus get() = StationLogic.levelStatus(station.waterLevelMeters, station.targetWaterLevelMeters)
    val fill: Float get() = StationLogic.levelFill(station.waterLevelMeters, station.targetWaterLevelMeters)
}

/** Контроль рівня верхнього б'єфу: новий замір датчиків за запитом оператора. */
class WaterLevelViewModel(
    private val readMetrics: () -> HydroStationData = HydroCalculator::generateRandomMetrics
) : ViewModel() {
    private val _uiState = MutableStateFlow(WaterLevelUiState())
    val uiState: StateFlow<WaterLevelUiState> = _uiState.asStateFlow()

    fun refresh() {
        _uiState.value = WaterLevelUiState(readMetrics())
    }
}
