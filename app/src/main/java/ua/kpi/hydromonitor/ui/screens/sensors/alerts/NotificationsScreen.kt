package ua.kpi.hydromonitor.ui.screens.sensors.alerts

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ua.kpi.hydromonitor.di.appContainer
import ua.kpi.hydromonitor.model.AlertCategory
import ua.kpi.hydromonitor.model.AlertItem
import ua.kpi.hydromonitor.model.AlertPriority
import ua.kpi.hydromonitor.model.AlertState
import ua.kpi.hydromonitor.ui.components.EmptyState
import ua.kpi.hydromonitor.ui.components.SectionTitle
import ua.kpi.hydromonitor.ui.components.StatusPill
import ua.kpi.hydromonitor.ui.components.formatClock

@Composable
fun NotificationsScreen(focusAlertId: Int? = null) {
    val context = LocalContext.current
    val viewModel: NotificationsViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                NotificationsViewModel(context.appContainer.alertCoordinator, context.appContainer.sensorSource, context.appContainer.sensorOverload)
            }
        }
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var allowed by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    // Користувач міг змінити дозвіл у системних налаштуваннях і повернутись — перечитуємо при поверненні.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        allowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
    LaunchedEffect(Unit) {
        if (!allowed && Build.VERSION.SDK_INT >= 33) permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    val visible = state.visible

    LazyVerticalGrid(
        columns = GridCells.Adaptive(360.dp),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        fullSpan { SectionTitle("Сповіщення ГЕС", "Канали, планування та дії прямо зі шторки") }
        if (!allowed) fullSpan {
            PermissionBanner(onRequest = {
                if (Build.VERSION.SDK_INT >= 33) permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                else context.startActivity(settingsIntent(context.packageName))
            }, onSettings = { context.startActivity(settingsIntent(context.packageName)) })
        }
        item { SettingsCard(state, viewModel) }
        item { ScenariosCard(state, viewModel) }

        fullSpan { SectionTitle("Журнал сповіщень", "Показано ${visible.size} з ${state.alerts.size} · придушено вимкненими каналами: ${state.suppressed}") }
        fullSpan { FilterRow(state, viewModel) }
        if (visible.isEmpty()) {
            fullSpan { EmptyState("Сповіщень немає. Створіть їх кнопками вище.") }
        } else {
            items(visible, key = { it.id }, span = { GridItemSpan(1) }) { item ->
                AlertCard(item, highlighted = item.id == focusAlertId, vm = viewModel)
            }
        }
    }
}

private fun settingsIntent(pkg: String) =
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

private fun LazyGridScope.fullSpan(content: @Composable () -> Unit) =
    item(span = { GridItemSpan(maxLineSpan) }) { content() }

@Composable
private fun PermissionBanner(onRequest: () -> Unit, onSettings: () -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.NotificationsOff, null, tint = MaterialTheme.colorScheme.error)
                Text(
                    "  Системні сповіщення вимкнені — повідомлення в шторці не з'являтимуться.",
                    Modifier.weight(1f), style = MaterialTheme.typography.bodySmall
                )
            }
            Row {
                TextButton(onClick = onRequest) { Text("Дозволити") }
                TextButton(onClick = onSettings) { Text("Налаштування") }
            }
        }
    }
}

private fun channelLabel(c: AlertCategory) = when (c.priority) {
    AlertPriority.HIGH -> "висока важливість · сигнал тривоги + вібрація"
    AlertPriority.DEFAULT -> "середня важливість · стандартний звук"
    AlertPriority.LOW -> "низька важливість · без звуку"
}

@Composable
private fun SettingsCard(state: NotificationsUiState, vm: NotificationsViewModel) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Сповіщення", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Switch(checked = state.settings.enabled, onCheckedChange = vm::setEnabled)
            }
            Text("Канали (категорії)", style = MaterialTheme.typography.labelMedium)
            AlertCategory.entries.forEach { c ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(c.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("${c.description}\n${channelLabel(c)}", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = c in state.settings.categories,
                        enabled = state.settings.enabled,
                        onCheckedChange = { vm.setCategory(c, it) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ScenariosCard(state: NotificationsUiState, vm: NotificationsViewModel) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Сценарії", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Button(onClick = { vm.sendNow(AlertCategory.EMERGENCY) }, Modifier.fillMaxWidth()) { Text("Аварія: рівень води — зараз") }
            FilledTonalButton(onClick = { vm.scheduleIn(AlertCategory.REMINDER, 10_000) }, Modifier.fillMaxWidth()) {
                Text("Нагадування про обхід — через 10 с")
            }
            FilledTonalButton(onClick = { vm.scheduleIn(AlertCategory.EMERGENCY, 20_000) }, Modifier.fillMaxWidth()) {
                Text("Аварійне заплановане — через 20 с")
            }
            OutlinedButton(onClick = { vm.sendNow(AlertCategory.SENSOR) }, Modifier.fillMaxWidth()) { Text("Знімок датчиків — зараз") }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Живі дані в сповіщенні", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        state.live.entries.sortedBy { it.key.ordinal }.joinToString(" · ") { "${it.key.title} ${"%.1f".format(java.util.Locale.US, it.value)}" }
                            .ifEmpty { "Датчики не опитуються" },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(checked = state.liveEnabled, enabled = state.settings.allows(AlertCategory.SENSOR), onCheckedChange = vm::setLive)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Перевантаження генератора (струм ≥ ${CURRENT_ALARM_KA} кА дасть аварійне сповіщення)",
                    Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium
                )
                Switch(checked = state.overload, onCheckedChange = vm::setOverload)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterRow(state: NotificationsUiState, vm: NotificationsViewModel) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AlertCategory.entries.forEach { c ->
            FilterChip(selected = c in state.filter, onClick = { vm.toggleFilter(c) }, label = { Text(c.title) })
        }
    }
}

@Composable
private fun AlertCard(item: AlertItem, highlighted: Boolean, vm: NotificationsViewModel) {
    val stateColor = when (item.state) {
        AlertState.ACTIVE -> MaterialTheme.colorScheme.error
        AlertState.SCHEDULED -> MaterialTheme.colorScheme.primary
        AlertState.SNOOZED -> Color(0xFFEF6C00)
        AlertState.CONFIRMED -> Color(0xFF2E7D32)
    }
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = if (highlighted) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(item.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                StatusPill(item.state.title, stateColor)
            }
            Text(item.text, style = MaterialTheme.typography.bodySmall)
            val due = item.dueAtMs?.let { " · спрацює о ${formatClock(it)}" }.orEmpty()
            Text(
                "${item.category.title} · створено ${formatClock(item.createdAtMs)}$due",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                when (item.state) {
                    AlertState.ACTIVE, AlertState.SNOOZED -> {
                        TextButton(onClick = { vm.confirm(item.id) }) { Text("Підтвердити") }
                        TextButton(onClick = { vm.snooze(item.id) }) { Text("Відкласти 1 хв") }
                    }
                    AlertState.SCHEDULED -> TextButton(onClick = { vm.remove(item.id) }) { Text("Скасувати") }
                    AlertState.CONFIRMED -> TextButton(onClick = { vm.remove(item.id) }) { Text("Прибрати") }
                }
            }
        }
    }
}
