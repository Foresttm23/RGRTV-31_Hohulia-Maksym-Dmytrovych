package ua.kpi.hydromonitor.module2

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ua.kpi.hydromonitor.logic.SpillwayLogic
import ua.kpi.hydromonitor.module1.InMemoryRecords
import ua.kpi.hydromonitor.module1.station
import ua.kpi.hydromonitor.ui.screens.control.balance.BalanceField
import ua.kpi.hydromonitor.ui.screens.control.balance.WaterBalanceViewModel
import ua.kpi.hydromonitor.ui.screens.control.spillway.SpillwayViewModel
import ua.kpi.hydromonitor.ui.screens.overview.gates.GateStatusViewModel
import ua.kpi.hydromonitor.ui.screens.overview.operations.OperationsViewModel

@OptIn(ExperimentalCoroutinesApi::class)
class Module2Test {

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `gate opening changes spillway flow and emergency opens all gates`() {
        val vm = SpillwayViewModel()

        vm.onGateChange(1, 60f)
        assertEquals((20 + 60 + 40) / 100.0 * SpillwayLogic.GATE_CAPACITY_M3S, vm.uiState.value.spillwayFlowM3s, 0.001)

        vm.toggleEmergency()
        assertTrue(vm.uiState.value.isEmergency)
        // 4 × 250 = 1000 м³/с: понад 600 — підвищений рівень, критичний лише понад 1200
        assertTrue(vm.uiState.value.downstreamStatus.startsWith("Підвищений рівень нижнього б'єфу"))

        vm.toggleEmergency()
        assertEquals(listOf(0f, 0f, 0f, 0f), vm.uiState.value.gates)
    }

    @Test
    fun `water balance validates input and recommends emergency discharge`() {
        val vm = WaterBalanceViewModel()

        vm.onValueChange(BalanceField.LEVEL, "140")
        vm.onValueChange(BalanceField.INFLOW, "-5")
        assertFalse(vm.calculate())
        assertEquals("Рівень має бути в межах 100–130 м", vm.uiState.value.error(BalanceField.LEVEL))
        assertEquals("Значення не може бути від'ємним", vm.uiState.value.error(BalanceField.INFLOW))

        vm.onValueChange(BalanceField.LEVEL, "123")
        vm.onValueChange(BalanceField.INFLOW, "900")
        assertTrue(vm.calculate())
        // 900 − 320 − 50 = +530 при рівні вище 122.5 → аварійний скид
        assertEquals(530.0, vm.uiState.value.result!!.netFlowM3PerSec, 0.01)
        assertTrue(vm.uiState.value.result!!.isEmergencyDischargeRecommended)
    }

    @Test
    fun `journal saves notes and snapshots to repository and deletes them`() {
        val records = InMemoryRecords()
        val vm = OperationsViewModel(records, readMetrics = { station(121.4f) })

        vm.onNoteChange("ok")
        vm.addNote()
        assertNotNull(vm.note.value.error)
        assertTrue(records.records.value.isEmpty())

        vm.onNoteChange("Огляд затвора №3 виконано")
        vm.addNote()
        vm.takeSnapshot()
        assertEquals(2, vm.records.value.size)
        assertEquals("", vm.note.value.input)
        assertEquals(121.4f, vm.records.value.first().waterLevelMeters)

        vm.delete(vm.records.value.first().id)
        assertEquals(listOf("Огляд затвора №3 виконано"), vm.records.value.map { it.operatorNotes })
        vm.clearAll()
        assertTrue(vm.records.value.isEmpty())
    }

    @Test
    fun `lock dispatcher threshold is limited to reservoir range`() {
        val vm = GateStatusViewModel()

        vm.setThreshold(130f)

        assertEquals(125f, vm.uiState.value.alertThreshold)
        assertEquals(3, vm.uiState.value.gates.size)
    }
}
