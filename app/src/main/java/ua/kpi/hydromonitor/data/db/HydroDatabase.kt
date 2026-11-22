package ua.kpi.hydromonitor.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import ua.kpi.hydromonitor.model.CachedForecastEntity
import ua.kpi.hydromonitor.model.GaugeReadingEntity
import ua.kpi.hydromonitor.model.HydroRecordEntity
import ua.kpi.hydromonitor.model.Reservoir
import ua.kpi.hydromonitor.model.ReservoirEntity
import ua.kpi.hydromonitor.model.StationEntity

@Database(
    entities = [
        HydroRecordEntity::class,
        GaugeReadingEntity::class,
        CachedForecastEntity::class,
        ReservoirEntity::class,
        StationEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class HydroDatabase : RoomDatabase() {
    abstract fun hydroRecordDao(): HydroRecordDao
    abstract fun gaugeReadingDao(): GaugeReadingDao
    abstract fun cachedForecastDao(): CachedForecastDao
    abstract fun referenceDao(): ReferenceDao

    /**
     * Довідник водосховищ заповнюється при кожному відкритті (INSERT OR IGNORE): так він гарантовано є
     * і після створення БД, і після деструктивної міграції — інакше FOREIGN KEY відхиляв би записи гідропостів.
     */
    private object SeedReservoirs : Callback() {
        override fun onOpen(db: SupportSQLiteDatabase) {
            Reservoir.entries.forEach { r ->
                db.execSQL(
                    "INSERT OR IGNORE INTO reservoirs (code, title, deadLevel, normalLevel, forcedLevel) VALUES (?, ?, ?, ?, ?)",
                    arrayOf(r.name, r.title, r.deadLevel, r.normalLevel, r.forcedLevel)
                )
            }
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: HydroDatabase? = null

        fun getInstance(context: Context): HydroDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: configure(Room.databaseBuilder(context.applicationContext, HydroDatabase::class.java, "hydro_database"))
                .also { INSTANCE = it }
        }

        /** In-memory БД з тими самими налаштуваннями — для інструментальних тестів. */
        fun inMemory(context: Context): HydroDatabase =
            configure(Room.inMemoryDatabaseBuilder(context, HydroDatabase::class.java).allowMainThreadQueries())

        private fun configure(builder: Builder<HydroDatabase>): HydroDatabase =
            builder.addCallback(SeedReservoirs).fallbackToDestructiveMigration().build()
    }
}
