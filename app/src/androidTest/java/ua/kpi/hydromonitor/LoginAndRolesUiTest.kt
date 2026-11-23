package ua.kpi.hydromonitor

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import ua.kpi.hydromonitor.di.appContainer

/**
 * UI-тести: обов'язковий вхід, доступ до розділу «Керування» за роллю, валідація калькулятора, вихід.
 * Перед кожним тестом збережений токен видаляється, щоб застосунок стартував з екрана входу.
 */
@RunWith(AndroidJUnit4::class)
class LoginAndRolesUiTest {

    private val container get() = ApplicationProvider.getApplicationContext<HydroMonitorApp>().appContainer

    // order = 0: токен видаляється до запуску Activity, інакше вона встигла б відновити стару сесію.
    @get:Rule(order = 0)
    val clearSession = object : ExternalResource() {
        override fun before() = runBlocking { container.authRepository.logout() }
        override fun after() = runBlocking { container.authRepository.logout() }
    }

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private fun loginAs(username: String, password: String) {
        compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag("login_screen")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("$username / $password").performClick()
        compose.onNodeWithText("Увійти").performClick()
        compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag("dashboard")).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun appStartsOnLoginScreenWithoutSession() {
        compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag("login_screen")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Вхід до SCADA ГЕС").assertIsDisplayed()
        compose.onNodeWithTag("nav_overview").assertDoesNotExist()
    }

    @Test
    fun observerDoesNotSeeControlSection() {
        loginAs("observer", "Observer#2026")

        compose.onNodeWithTag("nav_overview").assertIsDisplayed()
        compose.onNodeWithTag("nav_control").assertDoesNotExist()
    }

    @Test
    fun engineerOpensCalculatorAndSeesValidationError() {
        loginAs("engineer", "Engineer#2026")

        compose.onNodeWithTag("nav_control").performClick()
        compose.onNodeWithTag("tab_calculator").performClick()
        compose.onNodeWithTag("calc_EFFICIENCY").performTextClearance()
        compose.onNodeWithTag("calc_EFFICIENCY").performTextInput("150")
        compose.onNodeWithTag("calc_button").performClick()

        compose.onNode(hasText("Допустимо від 1 до 100 %")).assertExists()
    }

    @Test
    fun logoutReturnsToLoginScreen() {
        loginAs("admin", "Admin#2026")

        compose.onNodeWithTag("account_button").performClick()
        compose.onNodeWithText("Вийти", substring = true).performClick()

        compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag("login_screen")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("nav_overview").assertDoesNotExist()
    }

}
