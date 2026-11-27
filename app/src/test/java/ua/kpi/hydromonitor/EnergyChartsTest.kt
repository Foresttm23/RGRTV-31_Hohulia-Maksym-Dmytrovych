package ua.kpi.hydromonitor

import ua.kpi.hydromonitor.data.source.EnergyDataSource
import ua.kpi.hydromonitor.model.EnergyRange
import ua.kpi.hydromonitor.model.EnergySample
import ua.kpi.hydromonitor.model.EnergyZone
import ua.kpi.hydromonitor.ui.screens.analytics.charts.EnergyChartsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private const val HOUR = 3_600_000L

private fun sample(hour: Int, turbines: Double = 3.0) = EnergySample(
    hour * HOUR,
    mapOf(EnergyZone.TURBINES to turbines, EnergyZone.SPILLWAY to 1.0, EnergyZone.SWITCHYARD to 2.0, EnergyZone.AUXILIARY to 1.0)
)

private class FakeEnergySource(private val history: List<EnergySample>) : EnergyDataSource {
    val liveFlow = MutableSharedFlow<EnergySample>()
    override fun history() = history
    override fun live(): Flow<EnergySample> = liveFlow
}

@OptIn(ExperimentalCoroutinesApi::class)
class EnergyChartsTest {
    // 168 годин по 7 МВт·год; година №160 (в останній добі) — сплеск до 17.
    private val history = (0 until 168).map { sample(it, turbines = if (it == 160) 13.0 else 3.0) }

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `зміна інтервалу та зон реактивно перераховує стовпчики, середнє й пік`() = runTest {
        val vm = EnergyChartsViewModel(FakeEnergySource(history))

        val day = vm.uiState.value
        assertEquals(24, day.buckets.size)
        assertEquals(23 * 7 + 17.0, day.stats.total, 1e-9)
        assertEquals(17.0, day.stats.peak!!.value, 1e-9)
        assertEquals(160 * HOUR, day.stats.peak!!.startMs)

        vm.setRange(EnergyRange.WEEK)    // крок 6 год → 28 стовпчиків
        val week = vm.uiState.value
        assertEquals(28, week.buckets.size)
        assertEquals(167 * 7 + 17.0, week.stats.total, 1e-9)
        assertEquals(5 * 7 + 17.0, week.stats.peak!!.value, 1e-9)

        vm.toggleZone(EnergyZone.TURBINES)
        assertEquals(168 * 4.0, vm.uiState.value.stats.total, 1e-9)
        assertEquals(167 * 3.0 + 13.0, vm.uiState.value.zoneTotals.getValue(EnergyZone.TURBINES), 1e-9)

        // Остання зона не вимикається: порожній графік без пояснення гірший за заборону.
        vm.toggleZone(EnergyZone.SPILLWAY)
        vm.toggleZone(EnergyZone.SWITCHYARD)
        vm.toggleZone(EnergyZone.AUXILIARY)
        assertEquals(setOf(EnergyZone.AUXILIARY), vm.uiState.value.zones)
    }

    @Test
    fun `нова година з live-потоку з'являється в кінці графіка, а масштаб і прокрутка не виходять за межі`() = runTest {
        val source = FakeEnergySource(history)
        val vm = EnergyChartsViewModel(source)

        vm.setLive(true)
        source.liveFlow.emit(sample(168, turbines = 17.0))   // сума 21
        val s = vm.uiState.value
        assertEquals(169, s.samples.size)
        assertEquals(21.0, s.buckets.last().value, 1e-9)
        assertEquals(168 * HOUR, s.stats.peak!!.startMs)

        vm.zoomBy(2f)
        assertEquals(12, vm.uiState.value.visibleBuckets.size)
        vm.zoomBy(100f)                                      // обмежується ×8 → 3 стовпчики
        assertEquals(8f, vm.uiState.value.zoom.scale, 1e-6f)
        assertEquals(3, vm.uiState.value.visibleBuckets.size)
        vm.pan(50f)
        assertEquals(vm.uiState.value.buckets.last(), vm.uiState.value.visibleBuckets.last())
        vm.pan(-50f)
        assertEquals(vm.uiState.value.buckets.first(), vm.uiState.value.visibleBuckets.first())

        val target = vm.uiState.value.visibleBuckets.first().startMs
        vm.select(target)
        assertEquals(target, vm.uiState.value.selected?.startMs)
        vm.select(target)
        assertNull(vm.uiState.value.selected)
        assertTrue(vm.uiState.value.live)
    }
}
