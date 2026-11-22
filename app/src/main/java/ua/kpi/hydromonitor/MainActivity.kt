package ua.kpi.hydromonitor

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import ua.kpi.hydromonitor.data.notify.EXTRA_ALERT_ID
import ua.kpi.hydromonitor.data.notify.EXTRA_OPEN_ALERTS
import ua.kpi.hydromonitor.ui.navigation.HydroMonitorRoot
import ua.kpi.hydromonitor.ui.theme.HydroMonitorTheme

class MainActivity : ComponentActivity() {
    // singleTop + onNewIntent: тап по сповіщенню, коли застосунок уже відкритий, не створює новий екземпляр.
    private val launchIntent = mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        launchIntent.value = intent
        setContent {
            HydroMonitorTheme {
                val i = launchIntent.value
                HydroMonitorRoot(
                    openAlerts = i?.getBooleanExtra(EXTRA_OPEN_ALERTS, false) == true,
                    alertId = i?.getIntExtra(EXTRA_ALERT_ID, -1)?.takeIf { it >= 0 },
                    intentToken = i
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        launchIntent.value = intent
    }
}
