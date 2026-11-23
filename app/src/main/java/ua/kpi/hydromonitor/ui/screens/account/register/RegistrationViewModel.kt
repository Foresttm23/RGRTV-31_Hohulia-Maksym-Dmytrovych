package ua.kpi.hydromonitor.ui.screens.account.register

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ua.kpi.hydromonitor.logic.AuthValidator

data class RegistrationUiState(
    val fullName: String = "",
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val fullNameError: String? = null,
    val emailError: String? = null,
    val passwordError: String? = null,
    val confirmPasswordError: String? = null,
    val isSubmitting: Boolean = false,
    val successMessage: String? = null
)

/** Реєстрація оператора ГЕС: валідація полів, відправлення імітується затримкою [submitDelayMs]. */
class RegistrationViewModel(private val submitDelayMs: Long = 800) : ViewModel() {
    private val _uiState = MutableStateFlow(RegistrationUiState())
    val uiState: StateFlow<RegistrationUiState> = _uiState.asStateFlow()

    fun onFullNameChange(v: String) = _uiState.update { it.copy(fullName = v, fullNameError = null, successMessage = null) }
    fun onEmailChange(v: String) = _uiState.update { it.copy(email = v, emailError = null, successMessage = null) }
    fun onPasswordChange(v: String) = _uiState.update { it.copy(password = v, passwordError = null, successMessage = null) }
    fun onConfirmPasswordChange(v: String) =
        _uiState.update { it.copy(confirmPassword = v, confirmPasswordError = null, successMessage = null) }

    fun submit() {
        val s = _uiState.value
        if (s.isSubmitting) return
        val checked = s.copy(
            fullNameError = AuthValidator.validateFullName(s.fullName).errorMessage,
            emailError = AuthValidator.validateEmail(s.email).errorMessage,
            passwordError = AuthValidator.validatePassword(s.password).errorMessage,
            confirmPasswordError = AuthValidator.validateConfirmPassword(s.password, s.confirmPassword).errorMessage
        )
        val hasErrors = listOf(checked.fullNameError, checked.emailError, checked.passwordError, checked.confirmPasswordError)
            .any { it != null }
        if (hasErrors) {
            _uiState.value = checked
            return
        }
        _uiState.value = checked.copy(isSubmitting = true, successMessage = null)
        viewModelScope.launch {
            delay(submitDelayMs)
            _uiState.value = RegistrationUiState(successMessage = "Оператора ${s.fullName.trim()} зареєстровано в системі ГЕС")
        }
    }
}
