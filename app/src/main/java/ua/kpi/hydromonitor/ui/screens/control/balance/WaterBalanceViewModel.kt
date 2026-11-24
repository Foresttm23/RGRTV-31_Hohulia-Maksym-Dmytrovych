package ua.kpi.hydromonitor.ui.screens.control.balance

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ua.kpi.hydromonitor.logic.HydroOperationsLogic
import ua.kpi.hydromonitor.logic.WaterBalanceResult

enum class BalanceField(val label: String, val what: String) {
    INFLOW("Приплив у водосховище, м³/с", "приплив"),
    TURBINE("Витрата через турбіни, м³/с", "витрату турбін"),
    SPILLWAY("Холостий скид, м³/с", "холостий скид"),
    LEVEL("Поточний рівень, м", "рівень")
}

data class WaterBalanceUiState(
    val values: Map<BalanceField, String> = mapOf(
        BalanceField.INFLOW to "520.0",
        BalanceField.TURBINE to "320.0",
        BalanceField.SPILLWAY to "50.0",
        BalanceField.LEVEL to "122.8"
    ),
    val errors: Map<BalanceField, String> = emptyMap(),
    val result: WaterBalanceResult? = null
) {
    fun value(f: BalanceField) = values[f].orEmpty()
    fun error(f: BalanceField) = errors[f]
}

/** Форма водного балансу: введення, валідація кожного поля, розрахунок. */
class WaterBalanceViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(WaterBalanceUiState())
    val uiState: StateFlow<WaterBalanceUiState> = _uiState.asStateFlow()

    init {
        calculate()
    }

    fun onValueChange(field: BalanceField, value: String) = _uiState.update {
        it.copy(values = it.values + (field to value), errors = it.errors - field)
    }

    fun calculate(): Boolean {
        val state = _uiState.value
        val errors = BalanceField.entries.mapNotNull { f ->
            val error = if (f == BalanceField.LEVEL) HydroOperationsLogic.validateLevel(state.value(f))
            else HydroOperationsLogic.validateFlow(state.value(f), f.what)
            error?.let { f to it }
        }.toMap()
        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(errors = errors) }
            return false
        }
        val result = HydroOperationsLogic.calculateWaterBalance(
            inflowM3PerSec = num(state, BalanceField.INFLOW),
            turbineFlowM3PerSec = num(state, BalanceField.TURBINE),
            spillwayFlowM3PerSec = num(state, BalanceField.SPILLWAY),
            currentWaterLevelMeters = num(state, BalanceField.LEVEL)
        )
        _uiState.update { it.copy(errors = emptyMap(), result = result) }
        return true
    }

    private fun num(s: WaterBalanceUiState, f: BalanceField) = s.value(f).trim().replace(',', '.').toDouble()
}
