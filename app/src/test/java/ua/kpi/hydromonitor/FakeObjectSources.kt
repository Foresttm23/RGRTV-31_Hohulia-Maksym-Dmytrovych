package ua.kpi.hydromonitor

import ua.kpi.hydromonitor.data.source.HydroObjectSource
import ua.kpi.hydromonitor.model.HydroObject
import ua.kpi.hydromonitor.model.HydroObjectType
import ua.kpi.hydromonitor.model.OperatingStatus

fun testObject(
    id: String,
    name: String = id,
    type: HydroObjectType = HydroObjectType.HPP,
    capacityMw: Double = 100.0,
    status: OperatingStatus = OperatingStatus.RUNNING,
    lat: Double = 50.0,
    lon: Double = 30.0,
    updatedAt: Long = 0
) = HydroObject(id, name, type, "Дніпро", "Тест", lat, lon, capacityMw, capacityMw / 2, status, "опис", updatedAt)

class FakeObjectSource(private val items: List<HydroObject>) : HydroObjectSource {
    override suspend fun load() = items
}
