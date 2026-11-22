package ua.kpi.hydromonitor.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Запис журналу операцій ГЕС у Room: показники станції та нотатка оператора.
 */
@Entity(tableName = "hydro_records")
data class HydroRecordEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val waterLevelMeters: Float,
    val generatedPowerMw: Float,
    val waterFlowRateM3PerSec: Float,
    val operatingMode: String,
    val operatorNotes: String
)
