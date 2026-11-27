package ua.kpi.hydromonitor.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import ua.kpi.hydromonitor.model.Permission
import ua.kpi.hydromonitor.model.UserRole
import ua.kpi.hydromonitor.ui.screens.overview.level.WaterLevelScreen
import ua.kpi.hydromonitor.ui.screens.analytics.forecast.CascadeForecastScreen
import ua.kpi.hydromonitor.ui.screens.account.access.SecureAccessScreen
import ua.kpi.hydromonitor.ui.screens.analytics.network.NetworkErrorsScreen
import ua.kpi.hydromonitor.ui.screens.sensors.streams.SensorStreamsScreen
import ua.kpi.hydromonitor.ui.screens.cascade.list.HydroObjectListScreen
import ua.kpi.hydromonitor.ui.screens.cascade.search.HydroObjectSearchScreen
import ua.kpi.hydromonitor.ui.screens.cascade.map.HydroMapScreen
import ua.kpi.hydromonitor.ui.screens.sensors.panel.SensorPanelScreen
import ua.kpi.hydromonitor.ui.screens.sensors.alerts.NotificationsScreen
import ua.kpi.hydromonitor.ui.screens.analytics.charts.EnergyChartsScreen
import ua.kpi.hydromonitor.ui.screens.control.calculator.HydroCalculatorScreen
import ua.kpi.hydromonitor.ui.screens.sensors.tilt.TiltScreen
import ua.kpi.hydromonitor.ui.screens.overview.dashboard.DashboardScreen
import ua.kpi.hydromonitor.ui.screens.account.register.AuthRegistrationScreen
import ua.kpi.hydromonitor.ui.screens.overview.gates.GateStatusScreen
import ua.kpi.hydromonitor.ui.screens.control.balance.WaterBalanceScreen
import ua.kpi.hydromonitor.ui.screens.control.spillway.SpillwayControlScreen
import ua.kpi.hydromonitor.ui.screens.overview.operations.OperationsScreen
import ua.kpi.hydromonitor.ui.screens.analytics.gauges.ReservoirJournalScreen

/** Підекран розділу. [content] отримує id тривоги, якщо застосунок відкрили зі сповіщення. */
class SubScreen(
    val key: String,
    val title: String,
    val requiredPermission: Permission? = null,
    val content: @Composable (alertId: Int?) -> Unit
)

/** Розділ нижньої навігації. [requiredPermission] = null — розділ доступний будь-якій ролі. */
class Section(
    val route: String,
    val title: String,
    val icon: ImageVector,
    val subScreens: List<SubScreen>,
    val requiredPermission: Permission? = null
) {
    fun isAllowed(role: UserRole): Boolean = requiredPermission == null || role.has(requiredPermission)

    fun visibleSubScreens(role: UserRole): List<SubScreen> =
        subScreens.filter { it.requiredPermission == null || role.has(it.requiredPermission) }
}

object Destinations {
    const val ARG_TAB = "tab"
    const val ACCOUNT = "account"

    val overview = Section(
        route = "overview",
        title = "Огляд",
        icon = Icons.Default.Dashboard,
        subScreens = listOf(
            SubScreen("dashboard", "Дашборд") { DashboardScreen() },
            SubScreen("level", "Рівень води") { WaterLevelScreen() },
            SubScreen("locks", "Шлюзи") { GateStatusScreen() },
            SubScreen("operations", "Журнал операцій") { OperationsScreen() }
        )
    )

    val cascade = Section(
        route = "cascade",
        title = "Каскад",
        icon = Icons.Default.Hub,
        subScreens = listOf(
            SubScreen("list", "Об'єкти") { HydroObjectListScreen() },
            SubScreen("search", "Пошук") { HydroObjectSearchScreen() },
            SubScreen("map", "Мапа") { HydroMapScreen() }
        )
    )

    val control = Section(
        route = "control",
        title = "Керування",
        icon = Icons.Default.Tune,
        subScreens = listOf(
            SubScreen("spillway", "Затвори") { SpillwayControlScreen() },
            SubScreen("balance", "Водний баланс") { WaterBalanceScreen() },
            SubScreen("calculator", "Калькулятор") { HydroCalculatorScreen() }
        ),
        requiredPermission = Permission.CONTROL_GATES
    )

    val analytics = Section(
        route = "analytics",
        title = "Аналітика",
        icon = Icons.Default.Analytics,
        subScreens = listOf(
            SubScreen("charts", "Графіки") { EnergyChartsScreen() },
            SubScreen("inflow", "Прогноз притоку") { CascadeForecastScreen() },
            SubScreen("gauges", "Гідропости") { ReservoirJournalScreen() },
            SubScreen("network", "Діагностика мережі") { NetworkErrorsScreen() }
        )
    )

    val sensors = Section(
        route = "sensors",
        title = "Датчики",
        icon = Icons.Default.Sensors,
        subScreens = listOf(
            SubScreen("panel", "Панель") { SensorPanelScreen() },
            SubScreen("streams", "Потоки") { SensorStreamsScreen() },
            SubScreen("tilt", "Вібрація агрегату") { TiltScreen() },
            SubScreen(ALERTS_TAB, "Сповіщення") { alertId -> NotificationsScreen(alertId) }
        )
    )

    val account = Section(
        route = ACCOUNT,
        title = "Обліковий запис",
        icon = Icons.Default.AccountCircle,
        subScreens = listOf(
            SubScreen("access", "Сесія і доступ") { SecureAccessScreen() },
            SubScreen("register", "Реєстрація оператора") { AuthRegistrationScreen() }
        )
    )

    val bottomBar = listOf(overview, cascade, control, analytics, sensors)
    val all = bottomBar + account

    fun visibleBottomBar(role: UserRole): List<Section> = bottomBar.filter { it.isAllowed(role) }

    const val ALERTS_TAB = "alerts"

    fun route(section: Section, tab: String? = null): String =
        if (tab == null) section.route else "${section.route}?$ARG_TAB=$tab"
}
