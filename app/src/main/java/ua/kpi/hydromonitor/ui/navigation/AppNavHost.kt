package ua.kpi.hydromonitor.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ua.kpi.hydromonitor.model.UserRole
import ua.kpi.hydromonitor.ui.screens.account.access.AuthViewModel
import ua.kpi.hydromonitor.ui.screens.account.access.LoginForm
import ua.kpi.hydromonitor.ui.screens.account.access.activityAuthViewModel

/**
 * Корінь застосунку. Без активної сесії показує лише екран входу; після входу — головний каркас,
 * у якому набір розділів залежить від ролі користувача.
 * [openAlerts] / [alertId] — прийшли з інтенту сповіщення; [intentToken] змінюється з кожним новим інтентом.
 */
@Composable
fun HydroMonitorRoot(
    openAlerts: Boolean = false,
    alertId: Int? = null,
    intentToken: Any? = null,
    authViewModel: AuthViewModel = activityAuthViewModel()
) {
    val state by authViewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(authViewModel) { authViewModel.messageFlow.collect { snackbar.showSnackbar(it) } }

    val session = state.session
    when {
        state.isRestoring -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(Modifier.testTag("session_restoring"))
        }
        session == null -> Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
            Box(Modifier.padding(padding).testTag("login_screen")) { LoginForm(state.form, authViewModel) }
        }
        // key(role): після зміни користувача стек навігації та стан вкладок створюються заново.
        else -> androidx.compose.runtime.key(session.claims.sub, session.role) {
            MainScaffold(session.role, snackbar, openAlerts, alertId, intentToken)
        }
    }

    state.reloginReason?.let { reason ->
        AlertDialog(
            onDismissRequest = authViewModel::dismissRelogin,
            icon = { Icon(Icons.Default.LockClock, null) },
            title = { Text("Потрібен повторний вхід") },
            text = { Text(reason) },
            confirmButton = { TextButton(onClick = authViewModel::dismissRelogin) { Text("До форми входу") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScaffold(
    role: UserRole,
    snackbar: SnackbarHostState,
    openAlerts: Boolean,
    alertId: Int?,
    intentToken: Any?,
    navController: NavHostController = rememberNavController()
) {
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route?.substringBefore('?')
    val currentSection = Destinations.all.firstOrNull { it.route == currentRoute } ?: Destinations.overview
    val bottomSections = Destinations.visibleBottomBar(role)

    // Тап по сповіщенню відкриває вкладку сповіщень, навіть якщо застосунок уже був на іншому розділі.
    LaunchedEffect(intentToken) {
        if (openAlerts || alertId != null) {
            navController.navigate(Destinations.route(Destinations.sensors, Destinations.ALERTS_TAB)) {
                launchSingleTop = true
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(currentSection.title) },
                actions = {
                    IconButton(
                        onClick = { navController.navigateToSection(Destinations.account) },
                        modifier = Modifier.testTag("account_button")
                    ) {
                        Icon(Icons.Default.AccountCircle, contentDescription = "Обліковий запис")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                bottomSections.forEach { section ->
                    NavigationBarItem(
                        selected = section.route == currentRoute,
                        onClick = { navController.navigateToSection(section) },
                        icon = { Icon(section.icon, contentDescription = section.title) },
                        label = { Text(section.title) },
                        modifier = Modifier.testTag("nav_${section.route}")
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Destinations.overview.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            Destinations.all.forEach { section ->
                composable(
                    route = "${section.route}?${Destinations.ARG_TAB}={${Destinations.ARG_TAB}}",
                    arguments = listOf(navArgument(Destinations.ARG_TAB) {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    })
                ) { entry ->
                    // Захист і на рівні маршруту: прихований у меню розділ не відкриється і через інтент.
                    if (section.isAllowed(role)) {
                        SectionScreen(
                            section = section,
                            role = role,
                            requestedTab = entry.arguments?.getString(Destinations.ARG_TAB),
                            alertId = alertId
                        )
                    } else {
                        AccessDenied(role)
                    }
                }
            }
        }
    }
}

private fun NavHostController.navigateToSection(section: Section) {
    navigate(section.route) {
        // Стандартна поведінка нижньої навігації: один екземпляр розділу, стан зберігається між перемиканнями.
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SectionScreen(section: Section, role: UserRole, requestedTab: String?, alertId: Int?) {
    val subScreens = section.visibleSubScreens(role)
    var selected by rememberSaveable(section.route) { mutableIntStateOf(indexOf(subScreens, requestedTab)) }
    LaunchedEffect(requestedTab) {
        if (requestedTab != null) selected = indexOf(subScreens, requestedTab)
    }
    selected = selected.coerceIn(0, subScreens.lastIndex)

    Column(Modifier.fillMaxSize()) {
        if (subScreens.size > 1) {
            PrimaryScrollableTabRow(selectedTabIndex = selected, edgePadding = 16.dp) {
                subScreens.forEachIndexed { index, sub ->
                    Tab(
                        selected = index == selected,
                        onClick = { selected = index },
                        text = { Text(sub.title) },
                        modifier = Modifier.testTag("tab_${sub.key}")
                    )
                }
            }
        }
        Box(Modifier.fillMaxSize()) {
            subScreens[selected].content(alertId)
        }
    }
}

@Composable
private fun AccessDenied(role: UserRole) {
    Column(
        Modifier.fillMaxSize().padding(32.dp).testTag("access_denied"),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Default.Lock, null, tint = MaterialTheme.colorScheme.error)
        Text("Недостатньо прав", style = MaterialTheme.typography.titleLarge)
        Text(
            "Роль «${role.title}» не має доступу до цього розділу.",
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun indexOf(subScreens: List<SubScreen>, key: String?): Int =
    subScreens.indexOfFirst { it.key == key }.coerceAtLeast(0)
