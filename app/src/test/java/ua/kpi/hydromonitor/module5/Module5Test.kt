package ua.kpi.hydromonitor.module5

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ua.kpi.hydromonitor.FakeGateway
import ua.kpi.hydromonitor.FakeScheduler
import ua.kpi.hydromonitor.FakeSensorSource
import ua.kpi.hydromonitor.MemoryBackend
import ua.kpi.hydromonitor.logic.AlertCoordinator
import ua.kpi.hydromonitor.model.UserRole
import ua.kpi.hydromonitor.ui.navigation.Destinations
import ua.kpi.hydromonitor.ui.screens.sensors.alerts.NotificationsViewModel
import ua.kpi.hydromonitor.ui.screens.sensors.panel.SensorPanelViewModel

@OptIn(ExperimentalCoroutinesApi::class)
class Module5Test {

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `overload simulation on sensor panel is visible on notifications screen`() {
        // У застосунку обидва екрани отримують один прапорець з AppContainer.
        val overload = MutableStateFlow(false)
        val source = FakeSensorSource()
        val panel = SensorPanelViewModel(source, overload)
        val alerts = NotificationsViewModel(AlertCoordinator(FakeGateway(), FakeScheduler(), MemoryBackend()), source, overload)

        panel.setOverload(true)

        assertTrue(alerts.uiState.value.overload)
        alerts.setOverload(false)
        assertEquals(false, panel.uiState.value.overload)
    }

    @Test
    fun `sensors section is available to every role`() {
        UserRole.entries.forEach { role ->
            assertTrue(Destinations.sensors.isAllowed(role))
            assertEquals(
                listOf("panel", "streams", "tilt", Destinations.ALERTS_TAB),
                Destinations.sensors.visibleSubScreens(role).map { it.key }
            )
        }
    }
}
