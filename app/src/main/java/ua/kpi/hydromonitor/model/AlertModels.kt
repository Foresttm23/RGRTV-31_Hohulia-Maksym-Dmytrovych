package ua.kpi.hydromonitor.model

enum class AlertPriority { HIGH, DEFAULT, LOW }

enum class AlertCategory(
    val title: String,
    val description: String,
    val channelId: String,
    val priority: AlertPriority,
    val sound: Boolean
) {
    EMERGENCY("Аварійні", "Рівень води, перевантаження генератора", "hydro_emergency", AlertPriority.HIGH, true),
    REMINDER("Нагадування", "Регламентні обходи, планові роботи", "hydro_reminder", AlertPriority.DEFAULT, true),
    SENSOR("Датчики", "Оперативні температура, напруга, струм", "hydro_sensor", AlertPriority.LOW, false)
}

enum class AlertState(val title: String) {
    SCHEDULED("Заплановано"), ACTIVE("Активне"), SNOOZED("Відкладено"), CONFIRMED("Підтверджено")
}

data class AlertItem(
    val id: Int,
    val category: AlertCategory,
    val title: String,
    val text: String,
    val state: AlertState,
    val createdAtMs: Long,
    // Для SCHEDULED/SNOOZED — коли спрацює; інакше null.
    val dueAtMs: Long? = null
)

data class NotificationSettings(
    val enabled: Boolean = true,
    val categories: Set<AlertCategory> = AlertCategory.entries.toSet()
) {
    fun allows(category: AlertCategory) = enabled && category in categories
}
