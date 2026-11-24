package ua.kpi.hydromonitor.ui.screens.overview.gates

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ua.kpi.hydromonitor.logic.GateInfo

data class GateStatusUiState(
    val gates: List<GateInfo> = emptyList(),
    val alertThreshold: Float = DEFAULT_THRESHOLD
) {
    companion object {
        const val DEFAULT_THRESHOLD = 122.0f
    }
}

/** Стан шлюзів і поріг тривоги водосховища; поріг змінюється на екрані налаштувань (аргумент маршруту). */
class GateStatusViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(
        GateStatusUiState(
            gates = listOf(
                GateInfo(1, "Шлюз №1 (Основний скид)", 121.2f, true, 75),
                GateInfo(2, "Шлюз №2 (Резервний)", 123.8f, false, 0),
                GateInfo(3, "Шлюз №3 (Аварійний)", 122.4f, true, 40)
            )
        )
    )
    val uiState: StateFlow<GateStatusUiState> = _uiState.asStateFlow()

    fun setThreshold(value: Float) = _uiState.update { it.copy(alertThreshold = value.coerceIn(110f, 125f)) }
}
