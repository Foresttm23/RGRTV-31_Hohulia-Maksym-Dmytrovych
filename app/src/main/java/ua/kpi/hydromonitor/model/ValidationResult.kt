package ua.kpi.hydromonitor.model

/**
 * Результат валідації полів.
 */
data class ValidationResult(
    val isValid: Boolean,
    val errorMessage: String? = null
)
