package ua.kpi.hydromonitor.ui.screens.overview.operations

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ua.kpi.hydromonitor.data.repository.HydroRecordRepository
import ua.kpi.hydromonitor.logic.HydroCalculator
import ua.kpi.hydromonitor.model.HydroOperatingMode
import ua.kpi.hydromonitor.model.HydroRecordEntity
import ua.kpi.hydromonitor.model.HydroStationData

data class NoteState(val input: String = "", val error: String? = null)

/** Журнал операцій: збереження, читання (Flow) і видалення записів у Room через репозиторій. */
class OperationsViewModel(
    private val repository: HydroRecordRepository,
    private val readMetrics: () -> HydroStationData = HydroCalculator::generateRandomMetrics
) : ViewModel() {

    val records: StateFlow<List<HydroRecordEntity>> =
        repository.getAllRecords().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _note = MutableStateFlow(NoteState())
    val note: StateFlow<NoteState> = _note.asStateFlow()

    fun onNoteChange(text: String) = _note.update { NoteState(input = text) }

    fun addNote() {
        val text = _note.value.input.trim()
        val error = when {
            text.length < 3 -> "Нотатка має містити щонайменше 3 символи"
            text.length > 300 -> "Не більше 300 символів"
            else -> null
        }
        if (error != null) {
            _note.update { it.copy(error = error) }
            return
        }
        save(text)
        _note.value = NoteState()
    }

    fun takeSnapshot() = save("Плановий знімок показників станції")

    fun delete(id: Long) {
        viewModelScope.launch { repository.deleteRecordById(id) }
    }

    fun clearAll() {
        viewModelScope.launch { repository.clearAllRecords() }
    }

    private fun save(notes: String) {
        val m = readMetrics()
        viewModelScope.launch {
            repository.insertRecord(
                HydroRecordEntity(
                    waterLevelMeters = m.waterLevelMeters,
                    generatedPowerMw = m.generatedPowerMw,
                    waterFlowRateM3PerSec = m.waterFlowRateM3PerSec,
                    operatingMode = HydroOperatingMode.NORMAL_FLOW.title,
                    operatorNotes = notes
                )
            )
        }
    }
}
