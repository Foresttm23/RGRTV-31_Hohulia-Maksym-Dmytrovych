package ua.kpi.hydromonitor.logic

/** Перевірка полів калькулятора. Повертає текст помилки або null, якщо значення коректне. */
object CalculatorValidator {
    fun head(raw: String): String? = number(raw, min = 0.1, max = 300.0, unit = "м")
    fun flow(raw: String): String? = number(raw, min = 0.0, max = 50_000.0, unit = "м³/с")
    fun efficiency(raw: String): String? = number(raw, min = 1.0, max = 100.0, unit = "%")
    fun hours(raw: String): String? = number(raw, min = 0.0, max = 24.0, unit = "год")

    fun parse(raw: String): Double? = raw.trim().replace(',', '.').toDoubleOrNull()

    private fun number(raw: String, min: Double, max: Double, unit: String): String? {
        if (raw.isBlank()) return "Введіть значення"
        val value = parse(raw) ?: return "Потрібне число"
        if (value.isNaN() || value < min || value > max) return "Допустимо від ${fmt(min)} до ${fmt(max)} $unit"
        return null
    }

    private fun fmt(v: Double) = if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()
}
