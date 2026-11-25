package ua.kpi.hydromonitor

import android.database.sqlite.SQLiteConstraintException
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import ua.kpi.hydromonitor.data.db.HydroDatabase
import ua.kpi.hydromonitor.model.CachedForecastEntity
import ua.kpi.hydromonitor.model.GaugeReadingEntity
import ua.kpi.hydromonitor.model.Reservoir
import ua.kpi.hydromonitor.model.StationEntity

/** Зовнішні ключі Room на справжній SQLite (in-memory): довідники reservoirs і stations. */
@RunWith(AndroidJUnit4::class)
class ForeignKeyDbTest {
    private lateinit var db: HydroDatabase

    @Before
    fun open() {
        db = HydroDatabase.inMemory(ApplicationProvider.getApplicationContext())
    }

    @After
    fun close() = db.close()

    private fun reading(reservoir: String) = GaugeReadingEntity(
        reservoir = reservoir, gaugeCode = "KYV-01", waterLevelM = 102.5, inflowM3s = 1100.0, outflowM3s = 1000.0
    )

    @Test
    fun reservoirsAreSeededFromEnum() = runBlocking {
        assertEquals(Reservoir.entries.map { it.name }.sorted(), db.referenceDao().reservoirs().map { it.code })
    }

    @Test
    fun gaugeReadingRequiresExistingReservoir() = runBlocking {
        db.gaugeReadingDao().insert(reading(Reservoir.KYIV.name))

        val error = runCatching { db.gaugeReadingDao().insert(reading("UNKNOWN")) }.exceptionOrNull()

        assertEquals(SQLiteConstraintException::class.java, error?.javaClass)
    }

    @Test
    fun forecastCacheRequiresStationAndIsDeletedWithIt() = runBlocking {
        val cache = CachedForecastEntity("kyiv", "{}", "{}", 1L)
        val orphan = runCatching { db.cachedForecastDao().upsert(cache) }.exceptionOrNull()
        assertEquals(SQLiteConstraintException::class.java, orphan?.javaClass)

        db.referenceDao().insertStations(listOf(StationEntity("kyiv", "Київська ГЕС", "Дніпро")))
        db.cachedForecastDao().upsert(cache)
        assertEquals("kyiv", db.cachedForecastDao().get("kyiv")?.stationId)

        db.openHelper.writableDatabase.execSQL("DELETE FROM stations WHERE id = 'kyiv'")
        assertNull("ON DELETE CASCADE видаляє кеш станції", db.cachedForecastDao().get("kyiv"))
    }
}
