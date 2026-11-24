package ua.kpi.hydromonitor

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import ua.kpi.hydromonitor.di.appContainer

/** UI-тести: керування затворами та журнал операцій у Room. */
@RunWith(AndroidJUnit4::class)
class OperationsJournalUiTest {

    private val container get() = ApplicationProvider.getApplicationContext<HydroMonitorApp>().appContainer

    @get:Rule(order = 0)
    val cleanState = object : ExternalResource() {
        override fun before() = reset()
        override fun after() = reset()

        private fun reset() = runBlocking {
            container.authRepository.logout()
            container.hydroRecordRepository.clearAllRecords()
        }
    }

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private fun loginAs(username: String, password: String) {
        compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag("login_screen")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("$username / $password").performClick()
        compose.onNodeWithText("Увійти").performClick()
        compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag("dashboard")).fetchSemanticsNodes().isNotEmpty() }
        // Snackbar «Вхід виконано…» перекриває низ екрана, де розташовані кнопки.
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasText("Вхід виконано", substring = true)).fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun engineerTogglesEmergencyRelease() {
        loginAs("engineer", "Engineer#2026")

        compose.onNodeWithTag("nav_control").performClick()
        compose.onNodeWithTag("tab_spillway").performClick()
        compose.onNodeWithTag("emergency_button").performScrollTo().performClick()

        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText("Скасувати аварійний скид", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("1000", substring = true).assertExists()
    }

    @Test
    fun noteIsSavedToJournal() {
        loginAs("observer", "Observer#2026")
        compose.onNodeWithTag("tab_operations").performClick()

        compose.onNodeWithTag("note_input").performTextInput("Обхід машинного залу без зауважень")
        compose.onNodeWithTag("note_add").performClick()

        compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("record")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Обхід машинного залу без зауважень").assertExists()
    }
}
