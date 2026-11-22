package ua.kpi.hydromonitor.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Довідник водосховищ — батьківська таблиця для gauge_readings.reservoir. Заповнюється з enum [Reservoir]. */
@Entity(tableName = "reservoirs")
data class ReservoirEntity(
    @PrimaryKey val code: String,
    val title: String,
    val deadLevel: Double,
    val normalLevel: Double,
    val forcedLevel: Double
) {
    companion object {
        fun from(r: Reservoir) = ReservoirEntity(r.name, r.title, r.deadLevel, r.normalLevel, r.forcedLevel)
    }
}

/** Довідник станцій каскаду — батьківська таблиця для forecast_cache.stationId. Заповнюється з каталогу в assets. */
@Entity(tableName = "stations")
data class StationEntity(
    @PrimaryKey val id: String,
    val name: String,
    val river: String
) {
    companion object {
        fun from(s: HydroStation) = StationEntity(s.id, s.name, s.river)
    }
}
