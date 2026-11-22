package ua.kpi.hydromonitor.di

import android.content.Context
import ua.kpi.hydromonitor.data.auth.DataStoreTokenStorage
import ua.kpi.hydromonitor.data.auth.TokenStorage
import ua.kpi.hydromonitor.data.db.HydroDatabase
import ua.kpi.hydromonitor.data.error.AndroidNetworkMonitor
import ua.kpi.hydromonitor.data.error.CompositeErrorLogger
import ua.kpi.hydromonitor.data.error.ErrorHandler
import ua.kpi.hydromonitor.data.error.FileErrorLogger
import ua.kpi.hydromonitor.data.error.LogcatErrorLogger
import ua.kpi.hydromonitor.data.error.NetworkMonitor
import ua.kpi.hydromonitor.data.remote.OpenMeteoClient
import ua.kpi.hydromonitor.data.remote.TelemetryNetwork
import ua.kpi.hydromonitor.data.remote.mock.FaultInjectionScadaServer
import ua.kpi.hydromonitor.data.repository.AssetStationCatalogSource
import ua.kpi.hydromonitor.data.repository.GaugeReadingRepository
import ua.kpi.hydromonitor.data.repository.HydroForecastRepository
import ua.kpi.hydromonitor.data.source.RoomGaugeLocalDataSource
import ua.kpi.hydromonitor.data.repository.TelemetryRepository
import ua.kpi.hydromonitor.data.source.SimulatedScadaRemoteDataSource
import ua.kpi.hydromonitor.data.remote.AuthNetwork
import ua.kpi.hydromonitor.data.repository.AuthRepository
import ua.kpi.hydromonitor.data.repository.HydroRecordRepositoryImpl
import ua.kpi.hydromonitor.data.repository.HydroRecordRepository
import ua.kpi.hydromonitor.data.source.AndroidLocationSource
import ua.kpi.hydromonitor.data.source.CachedHydroObjectSource
import ua.kpi.hydromonitor.data.source.EnergyDataSource
import ua.kpi.hydromonitor.data.source.HydroObjectSource
import ua.kpi.hydromonitor.data.source.LocationSource
import ua.kpi.hydromonitor.data.source.MockHydroObjectSource
import ua.kpi.hydromonitor.data.source.SensorHub
import kotlinx.coroutines.flow.MutableStateFlow
import ua.kpi.hydromonitor.data.notify.HydroAlerts
import ua.kpi.hydromonitor.logic.AlertCoordinator
import ua.kpi.hydromonitor.data.source.SensorSource
import ua.kpi.hydromonitor.data.source.SimulatedEnergySource

// Ручний DI: одна точка, де створюються всі спільні залежності застосунку.
// Модулі РГР поступово переводяться на отримання залежностей звідси замість створення власних.
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: HydroDatabase by lazy { HydroDatabase.getInstance(appContext) }

    val tokenStorage: TokenStorage by lazy { DataStoreTokenStorage(appContext) }

    // Одна сесія на весь застосунок: її бачать і екран входу, і перевірка ролей у навігації.
    val authRepository: AuthRepository by lazy { AuthRepository(AuthNetwork.createApi(tokenStorage), tokenStorage) }

    val hydroRecordRepository: HydroRecordRepository by lazy { HydroRecordRepositoryImpl(database.hydroRecordDao()) }

    // Обробка мережевих помилок для екрана діагностики: класифікація + журнал у файл і Logcat.
    val fileErrorLogger: FileErrorLogger by lazy { FileErrorLogger(appContext) }

    val errorHandler: ErrorHandler by lazy { ErrorHandler(CompositeErrorLogger(LogcatErrorLogger(), fileErrorLogger)) }

    val networkMonitor: NetworkMonitor by lazy { AndroidNetworkMonitor(appContext) }

    // Один екземпляр на процес — кеш прогнозу в пам'яті (TTL 10 хв) переживає повторне відкриття екрана.
    val forecastRepository: HydroForecastRepository by lazy {
        HydroForecastRepository(
            floodApi = OpenMeteoClient.floodApi,
            weatherApi = OpenMeteoClient.weatherApi,
            cacheDao = database.cachedForecastDao(),
            referenceDao = database.referenceDao(),
            catalogSource = AssetStationCatalogSource(appContext, OpenMeteoClient.gson),
            gson = OpenMeteoClient.gson
        )
    }

    val gaugeRepository: GaugeReadingRepository by lazy {
        GaugeReadingRepository(
            local = RoomGaugeLocalDataSource(database.gaugeReadingDao()),
            remote = SimulatedScadaRemoteDataSource()
        )
    }

    val faultInjectionServer: FaultInjectionScadaServer by lazy { FaultInjectionScadaServer() }

    val telemetryRepository: TelemetryRepository by lazy {
        TelemetryRepository(TelemetryNetwork.createApi(faultInjectionServer), errorHandler, networkMonitor)
    }

    val sensorSource: SensorSource by lazy { SensorHub.source(appContext) }

    // Прапорець імітації перевантаження генератора спільний для панелі датчиків і сповіщень.
    val sensorOverload: MutableStateFlow<Boolean> get() = SensorHub.overload

    // Один координатор тривог на процес: його також використовують WorkManager-воркер і BroadcastReceiver.
    val alertCoordinator: AlertCoordinator by lazy { HydroAlerts.get(appContext) }

    val hydroObjectSource: HydroObjectSource by lazy { CachedHydroObjectSource(MockHydroObjectSource()) }

    val energySource: EnergyDataSource by lazy { SimulatedEnergySource() }

    val locationSource: LocationSource by lazy { AndroidLocationSource(appContext) }
}

val Context.appContainer: AppContainer
    get() = (applicationContext as ua.kpi.hydromonitor.HydroMonitorApp).container
