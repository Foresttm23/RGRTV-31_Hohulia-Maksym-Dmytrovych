package ua.kpi.hydromonitor.ui.screens.control.spillway

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ua.kpi.hydromonitor.logic.HydroOperationsLogic
import ua.kpi.hydromonitor.logic.SpillwayLogic

data class SpillwayUiState(
    /** Відкриття холостих затворів, % (0–100). */
    val gates: List<Float> = listOf(20f, 0f, 40f, 0f)
) {
    val spillwayFlowM3s: Double get() = SpillwayLogic.spillwayFlow(gates)
    val downstreamStatus: String get() = HydroOperationsLogic.calculateDownstreamRiverLevel(spillwayFlowM3s)
    val isEmergency: Boolean get() = SpillwayLogic.isEmergency(gates)
}

/** Регулювання холостих затворів: MVVM, стан екрана в StateFlow. */
class SpillwayViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(SpillwayUiState())
    val uiState: StateFlow<SpillwayUiState> = _uiState.asStateFlow()

    fun onGateChange(index: Int, percent: Float) = _uiState.update { s ->
        s.copy(gates = s.gates.mapIndexed { i, v -> if (i == index) percent.coerceIn(0f, 100f) else v })
    }

    /** Аварійний скид відкриває всі затвори на 100%; повторне натискання закриває їх. */
    fun toggleEmergency() = _uiState.update { s ->
        val target = if (s.isEmergency) 0f else 100f
        s.copy(gates = s.gates.map { target })
    }
}
