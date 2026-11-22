package ua.kpi.hydromonitor.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import ua.kpi.hydromonitor.model.ReservoirEntity
import ua.kpi.hydromonitor.model.StationEntity

@Dao
interface ReferenceDao {
    // IGNORE, а не REPLACE: REPLACE видаляє рядок перед вставкою, і ON DELETE CASCADE стер би дочірні записи.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertStations(stations: List<StationEntity>)

    @Query("SELECT * FROM stations ORDER BY name")
    suspend fun stations(): List<StationEntity>

    @Query("SELECT * FROM reservoirs ORDER BY code")
    suspend fun reservoirs(): List<ReservoirEntity>
}
