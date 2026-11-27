package ua.kpi.hydromonitor

import ua.kpi.hydromonitor.logic.TiltMath
import ua.kpi.hydromonitor.model.GaugePalette
import ua.kpi.hydromonitor.model.HydroSensor
import ua.kpi.hydromonitor.model.Vec3
import ua.kpi.hydromonitor.ui.screens.sensors.tilt.TiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalCoroutinesApi::class)
class TiltComponentTest {
    private val g = 9.80665f

    private fun tilted(rollDeg: Double): Vec3 {
        val a = Math.toRadians(rollDeg).toFloat()
        return Vec3(g * sin(a), 0f, g * cos(a))
    }

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `кути крену й тангажа за вектором g коректні в усьому діапазоні, а фільтр збігається до цілі`() {
        val flat = TiltMath.fromAccel(Vec3(0f, 0f, g))
        assertEquals(0.0, flat.rollDeg, 1e-6)
        assertEquals(0.0, flat.pitchDeg, 1e-6)

        assertEquals(30.0, TiltMath.fromAccel(tilted(30.0)).rollDeg, 1e-3)
        assertEquals(30.0, TiltMath.totalDeg(tilted(30.0)), 1e-3)
        val b = Math.toRadians(20.0).toFloat()
        assertEquals(20.0, TiltMath.fromAccel(Vec3(0f, g * sin(b), g * cos(b))).pitchDeg, 1e-3)

        // Телефон стоїть сторчма (z = 0): без NaN і ділення на нуль.
        val upright = TiltMath.fromAccel(Vec3(0f, g, 0f))
        assertEquals(90.0, upright.pitchDeg, 1e-6)
        assertFalse(upright.rollDeg.isNaN())

        assertEquals(10.0, TiltMath.lowPass(null, 10.0, 0.25f), 1e-9)
        assertEquals(2.5, TiltMath.lowPass(0.0, 10.0, 0.25f), 1e-9)
        var y = 0.0
        repeat(40) { y = TiltMath.lowPass(y, 10.0, 0.25f) }
        assertEquals(10.0, y, 0.01)
    }

    @Test
    fun `стан реагує на потік акселерометра й гіроскопа, нуль калібрується, а невалідні відліки ігноруються`() = runTest {
        val fake = FakeSensorSource()
        val vm = TiltViewModel(fake)
        vm.setSmoothing(1f)   // без згладжування — перевіряємо саму логіку

        fake.emitAccel(0f, 0f, g)
        assertTrue(vm.uiState.value.hasData)
        assertFalse(vm.uiState.value.outOfLimit)

        val t12 = tilted(12.0)
        fake.emitAccel(t12.x, t12.y, t12.z)
        assertEquals(12.0, vm.uiState.value.rollDeg, 1e-3)
        assertTrue(vm.uiState.value.outOfLimit)           // допуск за замовчуванням 5°

        vm.calibrate()                                     // поточне положення стає нулем
        assertEquals(0.0, vm.uiState.value.rollDeg, 1e-9)
        assertFalse(vm.uiState.value.outOfLimit)
        val t14 = tilted(14.0)
        fake.emitAccel(t14.x, t14.y, t14.z)
        assertEquals(2.0, vm.uiState.value.rollDeg, 1e-3)

        fake.emitAccel(Float.NaN, 0f, g)                   // збій датчика не псує стан
        assertEquals(2.0, vm.uiState.value.rollDeg, 1e-3)

        fake.emitGyro(0f, 0f, 1f)
        assertEquals(57.3, vm.uiState.value.gyroDps, 0.1)

        vm.setPalette(GaugePalette.ENERGY)
        vm.setRange(90f)
        assertEquals(GaugePalette.ENERGY, vm.uiState.value.style.palette)
        assertEquals(90f, vm.uiState.value.style.rangeDeg, 0f)

        assertFalse(TiltViewModel(FakeSensorSource(setOf(HydroSensor.LIGHT))).uiState.value.accelAvailable)
    }
}
