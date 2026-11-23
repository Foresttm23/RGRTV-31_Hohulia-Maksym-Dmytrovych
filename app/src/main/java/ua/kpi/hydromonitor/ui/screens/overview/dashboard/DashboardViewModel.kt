package ua.kpi.hydromonitor.ui.screens.overview.dashboard

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ua.kpi.hydromonitor.logic.LevelStatus
import ua.kpi.hydromonitor.logic.ModeMetrics
import ua.kpi.hydromonitor.logic.StationLogic
import ua.kpi.hydromonitor.model.HydroOperatingMode
import ua.kpi.hydromonitor.model.HydroStationData

data class DashboardUiState(
    val station: HydroStationData = HydroStationData(),
    val mode: HydroOperatingMode = HydroOperatingMode.NORMAL_FLOW
) {
    val metrics: ModeMetrics get() = StationLogic.metricsFor(station, mode)
    val levelStatus: LevelStatus get() = StationLogic.levelStatus(station.waterLevelMeters, station.targetWaterLevelMeters)
}

/** Дашборд оператора: вибір режиму роботи станції та показники, перераховані для цього режиму. */
class DashboardViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    fun selectMode(mode: HydroOperatingMode) = _uiState.update { it.copy(mode = mode) }
}
