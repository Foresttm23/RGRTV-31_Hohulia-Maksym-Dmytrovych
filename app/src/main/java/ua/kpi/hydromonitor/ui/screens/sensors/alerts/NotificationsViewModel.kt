package ua.kpi.hydromonitor.ui.screens.sensors.alerts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ua.kpi.hydromonitor.data.source.SensorSource
import ua.kpi.hydromonitor.logic.AlertCoordinator
import ua.kpi.hydromonitor.logic.SensorValidator
import ua.kpi.hydromonitor.model.AlertCategory
import ua.kpi.hydromonitor.model.AlertItem
import ua.kpi.hydromonitor.model.HydroSensor
import ua.kpi.hydromonitor.model.NotificationSettings
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NotificationsUiState(
    val settings: NotificationSettings = NotificationSettings(),
    val alerts: List<AlertItem> = emptyList(),
    val filter: Set<AlertCategory> = emptySet(),
    val liveEnabled: Boolean = false,
    val live: Map<HydroSensor, Double> = emptyMap(),
    val overload: Boolean = false,
    val suppressed: Int = 0
) {
    val visible: List<AlertItem> get() = alerts.filter { filter.isEmpty() || it.category in filter }
}

private val LIVE_SENSORS = listOf(HydroSensor.VOLTAGE, HydroSensor.CURRENT, HydroSensor.TEMPERATURE, HydroSensor.VIBRATION)
const val CURRENT_ALARM_KA = 8.0
private const val LIVE_PERIOD_MS = 1_000L
private const val ALARM_COOLDOWN_MS = 30_000L

class NotificationsViewModel(
    private val coordinator: AlertCoordinator,
    private val source: SensorSource,
    private val overload: MutableStateFlow<Boolean> = MutableStateFlow(false)
) : ViewModel() {
    private val filter = MutableStateFlow<Set<AlertCategory>>(emptySet())
    private val liveEnabled = MutableStateFlow(false)
    private val live = MutableStateFlow<Map<HydroSensor, Double>>(emptyMap())

    // UI дивиться лише на цей потік: список із координатора оновлюється і тоді, коли користувач
    // натиснув кнопку в шторці, а не в застосунку.
    val uiState: StateFlow<NotificationsUiState> = combine(
        coordinator.alerts, coordinator.settings, filter, liveEnabled, live
    ) { alerts, settings, filter, liveOn, live ->
        NotificationsUiState(settings, alerts, filter, liveOn, live)
    }.combine(overload) { s, o -> s.copy(overload = o) }
        .combine(coordinator.suppressed) { s, n -> s.copy(suppressed = n) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, NotificationsUiState())

    private var liveJob: Job? = null

    fun sendNow(category: AlertCategory) {
        val (title, text) = template(category)
        coordinator.fire(category, title, text)
    }

    fun scheduleIn(category: AlertCategory, delayMs: Long) {
        val (title, text) = template(category)
        coordinator.schedule(category, title, text, delayMs)
    }

    fun confirm(id: Int) = coordinator.confirm(id)

    fun snooze(id: Int) = coordinator.snooze(id)

    fun remove(id: Int) = coordinator.remove(id)

    fun setEnabled(enabled: Boolean) {
        coordinator.setEnabled(enabled)
        if (!enabled) setLive(false)
    }

    fun setCategory(category: AlertCategory, enabled: Boolean) {
        coordinator.setCategory(category, enabled)
        if (!enabled && category == AlertCategory.SENSOR) setLive(false)
    }

    fun toggleFilter(category: AlertCategory) =
        filter.update { if (category in it) it - category else it + category }

    fun setOverload(enabled: Boolean) {
        overload.value = enabled
    }

    // Живе сповіщення: поки екран відкритий, збираємо датчики й оновлюємо одне й те саме сповіщення в шторці.
    fun setLive(enabled: Boolean) {
        liveEnabled.value = enabled
        liveJob?.cancel()
        if (!enabled) {
            coordinator.stopLive()
            return
        }
        liveJob = viewModelScope.launch {
            var lastPublish: Long? = null
            var lastAlarm: Long? = null
            merge(*LIVE_SENSORS.filter { it in source.supported }.map { s ->
                source.readings(s).catch { }
            }.toTypedArray()).collect { r ->
                if (!SensorValidator.isValid(r.sensor, r.value)) return@collect
                live.update { it + (r.sensor to r.value) }
                if (lastPublish == null || r.timestampMs - lastPublish!! >= LIVE_PERIOD_MS) {
                    lastPublish = r.timestampMs
                    coordinator.publishLive(liveText(live.value))
                }
                // Подія за даними: перевантаження струмом → аварійне сповіщення, не частіше за раз на 30 с.
                if (
                    r.sensor == HydroSensor.CURRENT && r.value >= CURRENT_ALARM_KA &&
                    (lastAlarm == null || r.timestampMs - lastAlarm!! >= ALARM_COOLDOWN_MS)
                ) {
                    lastAlarm = r.timestampMs
                    coordinator.fire(
                        AlertCategory.EMERGENCY, "Перевантаження генератора",
                        "Струм статора ${fmt(r.value)} кА перевищує допустимі ${fmt(CURRENT_ALARM_KA)} кА."
                    )
                }
            }
        }
    }

    private fun template(category: AlertCategory): Pair<String, String> = when (category) {
        AlertCategory.EMERGENCY -> "Рівень води перевищив НПР" to
            "Київське водосховище: 103,4 м при НПР 102,8 м. Перевірте положення затворів водозливу."
        AlertCategory.REMINDER -> "Регламентний обхід" to
            "Огляд водозливної греблі, дренажних галерей і приводів затворів №3–5."
        AlertCategory.SENSOR -> "Показання датчиків" to
            liveText(live.value).ifEmpty { "Живі дані ще не надходили — увімкніть «Живі дані»." }
    }

    private fun liveText(values: Map<HydroSensor, Double>) = LIVE_SENSORS
        .filter { it in values }
        .joinToString(" · ") { "${it.title} ${fmt(values.getValue(it))} ${it.unit}" }

    private fun fmt(v: Double) = "%.1f".format(java.util.Locale.US, v)

    override fun onCleared() {
        // Живе сповіщення ongoing: без оновлення воно б зависло в шторці зі застарілими цифрами.
        coordinator.stopLive()
    }
}
