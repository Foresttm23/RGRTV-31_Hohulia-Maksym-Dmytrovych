package ua.kpi.hydromonitor.ui.screens.control.calculator

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ua.kpi.hydromonitor.logic.CalculatorValidator
import ua.kpi.hydromonitor.logic.HydroCalculationResult
import ua.kpi.hydromonitor.logic.HydroCalculator
import ua.kpi.hydromonitor.logic.HydroCalculatorInput

enum class CalculatorField { HEAD, FLOW, EFFICIENCY, HOURS }

data class CalculatorUiState(
    val values: Map<CalculatorField, String> = mapOf(
        CalculatorField.HEAD to "15.0",
        CalculatorField.FLOW to "350.0",
        CalculatorField.EFFICIENCY to "88.0",
        CalculatorField.HOURS to "24.0"
    ),
    val errors: Map<CalculatorField, String> = emptyMap(),
    val result: HydroCalculationResult? = null,
    /** true — результат уже не відповідає введеним даним (поле змінили після розрахунку). */
    val isStale: Boolean = false
) {
    fun value(field: CalculatorField) = values[field].orEmpty()
    fun error(field: CalculatorField) = errors[field]
}

class HydroCalculatorViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(CalculatorUiState())
    val uiState: StateFlow<CalculatorUiState> = _uiState.asStateFlow()

    init {
        calculate()
    }

    fun onValueChange(field: CalculatorField, value: String) = _uiState.update {
        it.copy(values = it.values + (field to value), errors = it.errors - field, isStale = it.result != null)
    }

    fun calculate() {
        val state = _uiState.value
        val errors = buildMap {
            CalculatorValidator.head(state.value(CalculatorField.HEAD))?.let { put(CalculatorField.HEAD, it) }
            CalculatorValidator.flow(state.value(CalculatorField.FLOW))?.let { put(CalculatorField.FLOW, it) }
            CalculatorValidator.efficiency(state.value(CalculatorField.EFFICIENCY))?.let { put(CalculatorField.EFFICIENCY, it) }
            CalculatorValidator.hours(state.value(CalculatorField.HOURS))?.let { put(CalculatorField.HOURS, it) }
        }
        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(errors = errors) }
            return
        }
        val input = HydroCalculatorInput(
            waterHeadMeters = parse(state, CalculatorField.HEAD),
            waterFlowM3PerSec = parse(state, CalculatorField.FLOW),
            efficiencyPercentage = parse(state, CalculatorField.EFFICIENCY),
            operatingHoursPerDay = parse(state, CalculatorField.HOURS)
        )
        _uiState.update { it.copy(errors = emptyMap(), result = HydroCalculator.calculateEnergy(input), isStale = false) }
    }

    private fun parse(state: CalculatorUiState, field: CalculatorField) =
        CalculatorValidator.parse(state.value(field)) ?: 0.0
}
