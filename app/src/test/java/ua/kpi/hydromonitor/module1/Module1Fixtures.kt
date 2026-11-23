package ua.kpi.hydromonitor.module1

import kotlinx.coroutines.flow.MutableStateFlow
import ua.kpi.hydromonitor.data.repository.HydroRecordRepository
import ua.kpi.hydromonitor.model.HydroRecordEntity
import ua.kpi.hydromonitor.model.HydroStationData

fun station(level: Float, flow: Float = 350f, head: Float = 15f) = HydroStationData(
    waterLevelMeters = level,
    targetWaterLevelMeters = 122f,
    waterFlowRateM3PerSec = flow,
    generatedPowerMw = 45f,
    waterHeadMeters = head
)

/** Журнал у пам'яті замість Room: той самий контракт HydroRecordRepository. */
class InMemoryRecords : HydroRecordRepository {
    val records = MutableStateFlow<List<HydroRecordEntity>>(emptyList())
    private var nextId = 1L
    override fun getAllRecords() = records
    override suspend fun insertRecord(record: HydroRecordEntity) {
        records.value = listOf(record.copy(id = nextId++)) + records.value
    }
    override suspend fun deleteRecordById(id: Long) { records.value = records.value.filterNot { it.id == id } }
    override suspend fun clearAllRecords() { records.value = emptyList() }
}
