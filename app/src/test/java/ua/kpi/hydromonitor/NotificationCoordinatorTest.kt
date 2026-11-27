package ua.kpi.hydromonitor

import ua.kpi.hydromonitor.logic.AlertCoordinator
import ua.kpi.hydromonitor.logic.AlertScheduler
import ua.kpi.hydromonitor.logic.NotificationGateway
import ua.kpi.hydromonitor.logic.SNOOZE_MS
import ua.kpi.hydromonitor.logic.SettingsBackend
import ua.kpi.hydromonitor.model.AlertCategory
import ua.kpi.hydromonitor.model.AlertItem
import ua.kpi.hydromonitor.model.AlertState
import ua.kpi.hydromonitor.model.HydroSensor
import ua.kpi.hydromonitor.model.NotificationSettings
import ua.kpi.hydromonitor.ui.screens.sensors.alerts.NotificationsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

class FakeGateway : NotificationGateway {
    val shown = mutableListOf<AlertItem>()
    val cancelled = mutableListOf<Int>()
    val live = mutableListOf<String>()
    var summary: Int? = null

    override fun show(item: AlertItem) { shown += item }
    override fun showLive(text: String) { live += text }
    override fun showSummary(activeCount: Int) { summary = activeCount }
    override fun cancel(id: Int) { cancelled += id }
    override fun cancelLive() = Unit
    override fun cancelSummary() { summary = null }
}

class FakeScheduler : AlertScheduler {
    val delays = mutableMapOf<Int, Long>()
    override fun schedule(item: AlertItem, delayMs: Long) { delays[item.id] = delayMs }
    override fun cancel(id: Int) { delays.remove(id) }
}

class MemoryBackend : SettingsBackend {
    var saved = NotificationSettings()
    override fun load() = saved
    override fun save(settings: NotificationSettings) { saved = settings }
}

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationCoordinatorTest {
    private val gateway = FakeGateway()
    private val scheduler = FakeScheduler()
    private val backend = MemoryBackend()
    private val coordinator = AlertCoordinator(gateway, scheduler, backend, clock = { 1_000L })

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `вимкнена категорія не показується й придушується, а заплановане сповіщення спрацьовує у своєму каналі`() {
        coordinator.setCategory(AlertCategory.SENSOR, false)
        assertNull(coordinator.fire(AlertCategory.SENSOR, "Датчики", "Напруга 10,5 кВ"))
        assertTrue(gateway.shown.isEmpty())
        assertEquals(1, coordinator.suppressed.value)
        assertTrue(AlertCategory.SENSOR !in backend.saved.categories)

        val reminder = coordinator.schedule(AlertCategory.REMINDER, "Обхід", "Огляд греблі", 5_000)
        assertEquals(AlertState.SCHEDULED, coordinator.alerts.value.single { it.id == reminder.id }.state)
        assertEquals(6_000L, reminder.dueAtMs)
        assertEquals(5_000L, scheduler.delays[reminder.id])
        assertTrue(gateway.shown.isEmpty())

        coordinator.onDue(reminder)
        assertEquals(AlertCategory.REMINDER, gateway.shown.single().category)
        assertEquals(AlertState.ACTIVE, coordinator.alerts.value.single { it.id == reminder.id }.state)

        // Категорію вимкнули між плануванням і спрацюванням — повідомлення не показується й зникає зі списку.
        val muted = coordinator.schedule(AlertCategory.SENSOR, "Датчики", "…", 1_000)
        coordinator.onDue(muted)
        assertEquals(1, gateway.shown.size)
        assertTrue(coordinator.alerts.value.none { it.id == muted.id })
        assertEquals(2, coordinator.suppressed.value)
    }

    @Test
    fun `дії зі шторки синхронно змінюють стан у UI, а живі дані датчиків оновлюють сповіщення й запускають аварію один раз`() = runTest {
        val fake = FakeSensorSource()
        val vm = NotificationsViewModel(coordinator, fake)

        vm.sendNow(AlertCategory.EMERGENCY)
        vm.sendNow(AlertCategory.REMINDER)
        val (b, a) = vm.uiState.value.alerts.map { it.id } // новіші зверху
        assertEquals(2, gateway.summary)

        // Те, що зробить AlertActionReceiver, коли користувач натисне кнопку в шторці.
        coordinator.confirm(a)
        assertEquals(AlertState.CONFIRMED, vm.uiState.value.alerts.single { it.id == a }.state)
        assertTrue(a in gateway.cancelled)
        assertNull(gateway.summary)

        coordinator.snooze(b)
        assertEquals(AlertState.SNOOZED, vm.uiState.value.alerts.single { it.id == b }.state)
        assertEquals(SNOOZE_MS, scheduler.delays[b])
        coordinator.onDue(vm.uiState.value.alerts.single { it.id == b })
        assertEquals(AlertState.ACTIVE, vm.uiState.value.alerts.single { it.id == b }.state)

        vm.setLive(true)
        fake.emit(HydroSensor.CURRENT, 5.4, 0)
        assertTrue(gateway.live.last().contains("Струм 5.4 кА"))
        val before = gateway.shown.size
        fake.emit(HydroSensor.CURRENT, 9.0, 2_000)   // ≥ 8 кА → аварія
        fake.emit(HydroSensor.CURRENT, 9.5, 3_000)   // у межах 30 с cooldown → без дубля
        assertEquals(before + 1, gateway.shown.size)
        assertEquals(AlertCategory.EMERGENCY, gateway.shown.last().category)
    }
}
