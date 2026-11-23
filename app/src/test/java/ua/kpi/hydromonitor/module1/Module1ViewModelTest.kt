package ua.kpi.hydromonitor.module1

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ua.kpi.hydromonitor.logic.LevelStatus
import ua.kpi.hydromonitor.model.HydroOperatingMode
import ua.kpi.hydromonitor.ui.screens.account.register.RegistrationViewModel
import ua.kpi.hydromonitor.ui.screens.control.calculator.CalculatorField
import ua.kpi.hydromonitor.ui.screens.control.calculator.HydroCalculatorViewModel
import ua.kpi.hydromonitor.ui.screens.overview.dashboard.DashboardViewModel
import ua.kpi.hydromonitor.ui.screens.overview.level.WaterLevelViewModel

@OptIn(ExperimentalCoroutinesApi::class)
class Module1ViewModelTest {

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `dashboard recalculates flow and power for selected mode`() {
        val vm = DashboardViewModel()
        val normal = vm.uiState.value.metrics

        vm.selectMode(HydroOperatingMode.FLOOD_CONTROL)

        val flood = vm.uiState.value.metrics
        assertEquals(HydroOperatingMode.FLOOD_CONTROL, vm.uiState.value.mode)
        assertEquals(normal.flowM3s * 1.8, flood.flowM3s, 0.001)
        assertTrue(flood.powerMw > normal.powerMw)
    }

    @Test
    fun `water level screen shows new reading and its status`() {
        val vm = WaterLevelViewModel(readMetrics = { station(123.8f) })

        vm.refresh()

        assertEquals(123.8f, vm.uiState.value.station.waterLevelMeters)
        assertEquals(LevelStatus.CRITICAL, vm.uiState.value.status)
    }

    @Test
    fun `calculator shows field errors and keeps previous result`() {
        val vm = HydroCalculatorViewModel()
        val initial = vm.uiState.value.result
        assertNotNull(initial)

        vm.onValueChange(CalculatorField.EFFICIENCY, "150")
        vm.onValueChange(CalculatorField.HEAD, "")
        vm.calculate()

        val state = vm.uiState.value
        assertEquals("Допустимо від 1 до 100 %", state.error(CalculatorField.EFFICIENCY))
        assertEquals("Введіть значення", state.error(CalculatorField.HEAD))
        assertEquals(initial, state.result)
        assertTrue(state.isStale)
    }

    @Test
    fun `calculator computes power for valid input`() {
        val vm = HydroCalculatorViewModel()

        vm.onValueChange(CalculatorField.HEAD, "10")
        vm.onValueChange(CalculatorField.FLOW, "100")
        vm.calculate()

        // P = 0.88 · 1000 · 9.81 · 100 · 10 / 1e6 = 8.63 МВт
        assertEquals(8.63, vm.uiState.value.result!!.powerMw, 0.01)
    }

    @Test
    fun `registration validates every field before submit`() {
        val vm = RegistrationViewModel(submitDelayMs = 0)

        vm.submit()
        with(vm.uiState.value) {
            assertNotNull(fullNameError)
            assertNotNull(emailError)
            assertNotNull(passwordError)
            assertNull(successMessage)
        }

        vm.onFullNameChange("Іван Петренко")
        vm.onEmailChange("ivan@hydro.ua")
        vm.onPasswordChange("secret1")
        vm.onConfirmPasswordChange("secret1")
        vm.submit()

        assertEquals("Оператора Іван Петренко зареєстровано в системі ГЕС", vm.uiState.value.successMessage)
        assertEquals("", vm.uiState.value.email)
    }
}
