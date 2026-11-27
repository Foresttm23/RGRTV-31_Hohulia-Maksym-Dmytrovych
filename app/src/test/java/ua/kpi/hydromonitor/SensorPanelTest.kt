package ua.kpi.hydromonitor

import ua.kpi.hydromonitor.model.HydroSensor
import ua.kpi.hydromonitor.model.SensorSort
import ua.kpi.hydromonitor.ui.screens.sensors.panel.SensorPanelViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SensorPanelTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `перевищення порога дає одне сповіщення з гістерезисом, а збої датчика й надто часті відліки відсіюються`() = runTest {
        val fake = FakeSensorSource()
        val vm = SensorPanelViewModel(fake, minIntervalMs = 250)
        val c = HydroSensor.CURRENT // поріг за замовчуванням 8,0 кА

        fake.emit(c, 5.0, 0)
        fake.emit(c, -1.0, 100)          // поза фізичним діапазоном
        fake.emit(c, Double.NaN, 150)    // збій АЦП
        fake.emit(c, 5.1, 200)           // ближче за 250 мс до попереднього прийнятого — пропуск
        fake.emit(c, 8.5, 400)
        fake.emit(c, 7.8, 700)           // нижче порога, але вище 95 % — ще "в аварії"
        fake.emit(c, 8.2, 1000)
        assertEquals(1, vm.uiState.value.alerts.size)
        assertTrue(c in vm.uiState.value.exceeded)

        fake.emit(c, 7.0, 1300)          // нижче 95 % — скидання
        assertFalse(c in vm.uiState.value.exceeded)
        fake.emit(c, 8.1, 1600)
        assertEquals(2, vm.uiState.value.alerts.size)

        vm.setThreshold(c, 9.0)          // підняли поріг вище поточного значення
        assertFalse(c in vm.uiState.value.exceeded)

        assertEquals(2, vm.uiState.value.rejected)
        assertEquals(listOf(5.0f, 8.5f, 7.8f, 8.2f, 7.0f, 8.1f), vm.uiState.value.history.getValue(c))
    }

    @Test
    fun `вимкнений датчик відписується від джерела, а фільтр за типом і діапазоном та сортування діють на журнал`() = runTest {
        val fake = FakeSensorSource()
        val vm = SensorPanelViewModel(fake, minIntervalMs = 100)
        val v = HydroSensor.VOLTAGE // поріг за замовчуванням 11,0 кВ

        assertEquals(1, fake.active.getValue(HydroSensor.LIGHT))
        fake.emit(HydroSensor.LIGHT, 300.0, 0)
        vm.toggleSensor(HydroSensor.LIGHT)
        assertEquals(0, fake.active.getValue(HydroSensor.LIGHT))
        assertNull(vm.uiState.value.latest[HydroSensor.LIGHT])

        listOf(10.5, 9.0, 5.0, 12.0).forEachIndexed { i, value -> fake.emit(v, value, i * 200L) }
        fake.emit(HydroSensor.TEMPERATURE, 21.0, 0)

        vm.toggleTypeFilter(v)
        vm.setRatioRange(0.5f..1.0f)     // відсікає 5,0 (45 %) і 12,0 (109 %)
        vm.setSort(SensorSort.VALUE)
        vm.toggleDirection()             // за зростанням
        assertEquals(listOf(9.0, 10.5), vm.uiState.value.table.map { it.value })

        vm.toggleDirection()
        assertEquals(listOf(10.5, 9.0), vm.uiState.value.table.map { it.value })
    }
}
