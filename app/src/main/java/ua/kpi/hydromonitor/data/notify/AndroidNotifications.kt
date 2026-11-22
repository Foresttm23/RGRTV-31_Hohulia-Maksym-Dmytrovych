package ua.kpi.hydromonitor.data.notify

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ua.kpi.hydromonitor.MainActivity
import ua.kpi.hydromonitor.R
import ua.kpi.hydromonitor.logic.AlertCoordinator
import ua.kpi.hydromonitor.logic.AlertScheduler
import ua.kpi.hydromonitor.logic.NotificationGateway
import ua.kpi.hydromonitor.logic.SNOOZE_MS
import ua.kpi.hydromonitor.logic.SettingsBackend
import ua.kpi.hydromonitor.model.AlertCategory
import ua.kpi.hydromonitor.model.AlertItem
import ua.kpi.hydromonitor.model.AlertPriority
import ua.kpi.hydromonitor.model.AlertState
import ua.kpi.hydromonitor.model.NotificationSettings
import java.util.concurrent.TimeUnit

const val EXTRA_OPEN_ALERTS = "open_alerts"
const val EXTRA_ALERT_ID = "alert_id"

private const val ACTION_CONFIRM = "ua.kpi.hydromonitor.alert.CONFIRM"
private const val ACTION_SNOOZE = "ua.kpi.hydromonitor.alert.SNOOZE"
private const val GROUP_KEY = "hydro_alerts"
private const val LIVE_ID = 1
private const val SUMMARY_ID = 2

class AndroidNotificationGateway(private val context: Context) : NotificationGateway {
    private val manager = NotificationManagerCompat.from(context)

    init {
        // Канали створюються один раз; після створення важливість і звук змінює лише користувач у налаштуваннях системи.
        AlertCategory.entries.forEach { category ->
            val channel = NotificationChannel(category.channelId, category.title, importance(category.priority)).apply {
                description = category.description
                when (category) {
                    AlertCategory.EMERGENCY -> {
                        setSound(
                            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                        )
                        enableVibration(true)
                        vibrationPattern = longArrayOf(0, 400, 200, 400)
                    }
                    AlertCategory.REMINDER -> setSound(
                        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build()
                    )
                    AlertCategory.SENSOR -> setSound(null, null)
                }
            }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun importance(p: AlertPriority) = when (p) {
        AlertPriority.HIGH -> NotificationManager.IMPORTANCE_HIGH
        AlertPriority.DEFAULT -> NotificationManager.IMPORTANCE_DEFAULT
        AlertPriority.LOW -> NotificationManager.IMPORTANCE_LOW
    }

    private fun legacyPriority(p: AlertPriority) = when (p) {
        AlertPriority.HIGH -> NotificationCompat.PRIORITY_HIGH
        AlertPriority.DEFAULT -> NotificationCompat.PRIORITY_DEFAULT
        AlertPriority.LOW -> NotificationCompat.PRIORITY_LOW
    }

    private fun openApp(id: Int?, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(EXTRA_OPEN_ALERTS, true)
            .apply { if (id != null) putExtra(EXTRA_ALERT_ID, id) }
        return PendingIntent.getActivity(context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun action(action: String, id: Int, requestCode: Int): PendingIntent {
        val intent = Intent(context, AlertActionReceiver::class.java).setAction(action).putExtra(EXTRA_ALERT_ID, id)
        return PendingIntent.getBroadcast(context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    @SuppressLint("MissingPermission")
    private fun post(id: Int, notification: android.app.Notification) {
        // Без дозволу POST_NOTIFICATIONS (Android 13+) notify мовчки нічого не робить — не викликаємо його взагалі.
        if (manager.areNotificationsEnabled()) manager.notify(id, notification)
    }

    override fun show(item: AlertItem) {
        val n = NotificationCompat.Builder(context, item.category.channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(item.title)
            .setContentText(item.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(item.text))
            .setPriority(legacyPriority(item.category.priority))
            .setCategory(if (item.category == AlertCategory.EMERGENCY) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_STATUS)
            .setGroup(GROUP_KEY)
            .setAutoCancel(true)
            .setContentIntent(openApp(item.id, item.id * 4))
            .addAction(0, "Підтвердити", action(ACTION_CONFIRM, item.id, item.id * 4 + 1))
            .addAction(0, "Відкласти 1 хв", action(ACTION_SNOOZE, item.id, item.id * 4 + 2))
            .addAction(0, "Деталі", openApp(item.id, item.id * 4 + 3))
            .build()
        post(item.id, n)
    }

    override fun showLive(text: String) {
        val n = NotificationCompat.Builder(context, AlertCategory.SENSOR.channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Датчики ГЕС у реальному часі")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            // Те саме id → оновлення на місці; onlyAlertOnce, щоб кожне оновлення не рипіло знову.
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setContentIntent(openApp(null, LIVE_ID))
            .build()
        post(LIVE_ID, n)
    }

    override fun showSummary(activeCount: Int) {
        val n = NotificationCompat.Builder(context, AlertCategory.REMINDER.channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Сповіщення ГЕС")
            .setContentText("Активних подій: $activeCount")
            .setGroup(GROUP_KEY)
            .setGroupSummary(true)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setContentIntent(openApp(null, SUMMARY_ID))
            .build()
        post(SUMMARY_ID, n)
    }

    override fun cancel(id: Int) = manager.cancel(id)

    override fun cancelLive() = manager.cancel(LIVE_ID)

    override fun cancelSummary() = manager.cancel(SUMMARY_ID)
}

class WorkAlertScheduler(context: Context) : AlertScheduler {
    private val work = WorkManager.getInstance(context)

    override fun schedule(item: AlertItem, delayMs: Long) {
        val data = Data.Builder()
            .putInt("id", item.id)
            .putString("category", item.category.name)
            .putString("title", item.title)
            .putString("text", item.text)
            .putLong("createdAt", item.createdAtMs)
            .build()
        val request = OneTimeWorkRequestBuilder<AlertWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(data)
            .build()
        // REPLACE: повторне відкладення того самого сповіщення підміняє попередній таймер.
        work.enqueueUniqueWork("alert_${item.id}", ExistingWorkPolicy.REPLACE, request)
    }

    override fun cancel(id: Int) {
        work.cancelUniqueWork("alert_$id")
    }
}

class AlertWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val d = inputData
        val item = AlertItem(
            id = d.getInt("id", 0),
            category = AlertCategory.valueOf(d.getString("category") ?: return Result.failure()),
            title = d.getString("title").orEmpty(),
            text = d.getString("text").orEmpty(),
            state = AlertState.SCHEDULED,
            createdAtMs = d.getLong("createdAt", System.currentTimeMillis())
        )
        HydroAlerts.get(applicationContext).onDue(item)
        return Result.success()
    }
}

// Кнопки «Підтвердити» / «Відкласти» у шторці: застосунок може бути закритим, UI не відкривається.
class AlertActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(EXTRA_ALERT_ID, -1)
        if (id < 0) return
        val coordinator = HydroAlerts.get(context)
        when (intent.action) {
            ACTION_CONFIRM -> coordinator.confirm(id)
            ACTION_SNOOZE -> coordinator.snooze(id, SNOOZE_MS)
        }
    }
}

private class PrefsSettingsBackend(context: Context) : SettingsBackend {
    private val prefs = context.getSharedPreferences("hydro_alerts", Context.MODE_PRIVATE)

    override fun load() = NotificationSettings(
        enabled = prefs.getBoolean("enabled", true),
        categories = AlertCategory.entries.filter { prefs.getBoolean("cat_${it.name}", true) }.toSet()
    )

    override fun save(settings: NotificationSettings) {
        prefs.edit().apply {
            putBoolean("enabled", settings.enabled)
            AlertCategory.entries.forEach { putBoolean("cat_${it.name}", it in settings.categories) }
        }.apply()
    }
}

object HydroAlerts {
    @Volatile
    private var instance: AlertCoordinator? = null

    // Один координатор на процес: його спільно використовують екран, воркер і receiver.
    fun get(context: Context): AlertCoordinator = instance ?: synchronized(this) {
        val app = context.applicationContext
        instance ?: AlertCoordinator(AndroidNotificationGateway(app), WorkAlertScheduler(app), PrefsSettingsBackend(app))
            .also { instance = it }
    }
}
