package ua.kpi.hydromonitor.module1

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.hydromonitor.logic.CalculatorValidator
import ua.kpi.hydromonitor.logic.LevelStatus
import ua.kpi.hydromonitor.logic.StationLogic
import ua.kpi.hydromonitor.model.HydroOperatingMode

class StationLogicTest {

    @Test
    fun `level status follows thresholds around normal level`() {
        assertEquals(LevelStatus.LOW, StationLogic.levelStatus(119.9f, 122f))
        assertEquals(LevelStatus.NORMAL, StationLogic.levelStatus(120f, 122f))
        assertEquals(LevelStatus.NORMAL, StationLogic.levelStatus(122f, 122f))
        assertEquals(LevelStatus.HIGH, StationLogic.levelStatus(122.1f, 122f))
        assertEquals(LevelStatus.CRITICAL, StationLogic.levelStatus(123.5f, 122f))
    }

    @Test
    fun `mode metrics use hydro power formula with mode flow factor`() {
        val s = station(level = 121f, flow = 100f, head = 10f)
        val normal = StationLogic.metricsFor(s, HydroOperatingMode.NORMAL_FLOW)
        // P = 0.88 · 1000 · 9.81 · 100 · 10 / 1e6 = 8.63 МВт
        assertEquals(8.63, normal.powerMw, 0.01)
        assertEquals(100.0, normal.flowM3s, 0.001)

        val flood = StationLogic.metricsFor(s, HydroOperatingMode.FLOOD_CONTROL)
        assertEquals(180.0, flood.flowM3s, 0.001)
        assertTrue(flood.powerMw > normal.powerMw)
    }

    @Test
    fun `calculator validator rejects text, negatives and out of range values`() {
        assertEquals("Введіть значення", CalculatorValidator.head(" "))
        assertEquals("Потрібне число", CalculatorValidator.flow("abc"))
        assertEquals("Допустимо від 1 до 100 %", CalculatorValidator.efficiency("120"))
        assertEquals("Допустимо від 0 до 24 год", CalculatorValidator.hours("-1"))
        assertEquals(null, CalculatorValidator.head("15,5"))
    }
}
