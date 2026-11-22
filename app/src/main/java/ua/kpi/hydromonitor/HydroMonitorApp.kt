package ua.kpi.hydromonitor

import android.app.Application
import ua.kpi.hydromonitor.di.AppContainer

class HydroMonitorApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
