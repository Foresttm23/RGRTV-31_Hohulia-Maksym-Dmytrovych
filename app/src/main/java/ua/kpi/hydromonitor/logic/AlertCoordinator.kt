package ua.kpi.hydromonitor.logic

import ua.kpi.hydromonitor.model.AlertCategory
import ua.kpi.hydromonitor.model.AlertItem
import ua.kpi.hydromonitor.model.AlertState
import ua.kpi.hydromonitor.model.NotificationSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicInteger

interface NotificationGateway {
    fun show(item: AlertItem)
    fun showLive(text: String)
    fun showSummary(activeCount: Int)
    fun cancel(id: Int)
    fun cancelLive()
    fun cancelSummary()
}

interface AlertScheduler {
    fun schedule(item: AlertItem, delayMs: Long)
    fun cancel(id: Int)
}

interface SettingsBackend {
    fun load(): NotificationSettings
    fun save(settings: NotificationSettings)
}

const val SNOOZE_MS = 60_000L

// Єдине місце, де змінюється стан сповіщень. Його викликають і UI, і BroadcastReceiver (кнопки в шторці),
// і WorkManager, тому екран завжди бачить той самий список, що й система.
class AlertCoordinator(
    private val gateway: NotificationGateway,
    private val scheduler: AlertScheduler,
    private val backend: SettingsBackend,
    private val clock: () -> Long = System::currentTimeMillis
) {
    // Ідентифікатор від часу, а не від 0: після перезапуску процесу старі сповіщення в шторці не перезапишуться.
    private val nextId = AtomicInteger((clock() / 1000 % 1_000_000).toInt() + 1000)

    private val _settings = MutableStateFlow(backend.load())
    val settings: StateFlow<NotificationSettings> = _settings.asStateFlow()

    private val _alerts = MutableStateFlow<List<AlertItem>>(emptyList())
    val alerts: StateFlow<List<AlertItem>> = _alerts.asStateFlow()

    private val _suppressed = MutableStateFlow(0)
    val suppressed: StateFlow<Int> = _suppressed.asStateFlow()

    fun fire(category: AlertCategory, title: String, text: String): AlertItem? {
        if (!_settings.value.allows(category)) {
            _suppressed.update { it + 1 }
            return null
        }
        val item = AlertItem(nextId.getAndIncrement(), category, title, text, AlertState.ACTIVE, clock())
        _alerts.update { listOf(item) + it }
        gateway.show(item)
        refreshSummary()
        return item
    }

    fun schedule(category: AlertCategory, title: String, text: String, delayMs: Long): AlertItem {
        val now = clock()
        val item = AlertItem(nextId.getAndIncrement(), category, title, text, AlertState.SCHEDULED, now, now + delayMs)
        _alerts.update { listOf(item) + it }
        scheduler.schedule(item, delayMs)
        return item
    }

    // Спрацювання таймера (WorkManager). item приходить із даних воркера: після смерті процесу в пам'яті його вже немає.
    fun onDue(item: AlertItem) {
        if (!_settings.value.allows(item.category)) {
            _alerts.update { list -> list.filterNot { it.id == item.id } }
            _suppressed.update { it + 1 }
            return
        }
        val active = item.copy(state = AlertState.ACTIVE, dueAtMs = null)
        _alerts.update { list -> if (list.any { it.id == item.id }) list.map { if (it.id == item.id) active else it } else listOf(active) + list }
        gateway.show(active)
        refreshSummary()
    }

    fun confirm(id: Int) {
        gateway.cancel(id)
        scheduler.cancel(id)
        updateItem(id) { it.copy(state = AlertState.CONFIRMED, dueAtMs = null) }
        refreshSummary()
    }

    fun snooze(id: Int, delayMs: Long = SNOOZE_MS) {
        val item = _alerts.value.firstOrNull { it.id == id } ?: return
        gateway.cancel(id)
        val snoozed = item.copy(state = AlertState.SNOOZED, dueAtMs = clock() + delayMs)
        updateItem(id) { snoozed }
        scheduler.schedule(snoozed, delayMs)
        refreshSummary()
    }

    // Скасування запланованого або видалення з журналу.
    fun remove(id: Int) {
        gateway.cancel(id)
        scheduler.cancel(id)
        _alerts.update { list -> list.filterNot { it.id == id } }
        refreshSummary()
    }

    fun setEnabled(enabled: Boolean) {
        update { it.copy(enabled = enabled) }
        if (!enabled) {
            _alerts.value.filter { it.state == AlertState.ACTIVE }.forEach { gateway.cancel(it.id) }
            gateway.cancelLive()
            gateway.cancelSummary()
        }
    }

    fun setCategory(category: AlertCategory, enabled: Boolean) {
        update { it.copy(categories = if (enabled) it.categories + category else it.categories - category) }
        if (!enabled) {
            _alerts.value.filter { it.category == category && it.state == AlertState.ACTIVE }.forEach { gateway.cancel(it.id) }
            if (category == AlertCategory.SENSOR) gateway.cancelLive()
            refreshSummary()
        }
    }

    fun publishLive(text: String) {
        if (_settings.value.allows(AlertCategory.SENSOR)) gateway.showLive(text) else gateway.cancelLive()
    }

    fun stopLive() = gateway.cancelLive()

    private fun update(transform: (NotificationSettings) -> NotificationSettings) {
        _settings.update(transform)
        backend.save(_settings.value)
    }

    private fun updateItem(id: Int, transform: (AlertItem) -> AlertItem) =
        _alerts.update { list -> list.map { if (it.id == id) transform(it) else it } }

    // Від двох активних сповіщень у шторці з'являється згорнута група з лічильником.
    private fun refreshSummary() {
        val visible = _alerts.value.count { it.state == AlertState.ACTIVE && _settings.value.allows(it.category) }
        if (visible >= 2) gateway.showSummary(visible) else gateway.cancelSummary()
    }
}
