package ua.kpi.hydromonitor.model

data class Vec3(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f)

enum class GaugePalette(val title: String, val primary: Long, val warn: Long) {
    WATER("Вода", 0xFF1E88E5, 0xFFE53935),
    ENERGY("Енергія", 0xFFF9A825, 0xFFD81B60),
    CONTRAST("Контраст", 0xFF2E7D32, 0xFFEF6C00)
}

// sizeScale — частка доступної ширини, яку займає компонент; rangeDeg — кут, якому відповідає край шкали.
data class GaugeStyle(
    val palette: GaugePalette = GaugePalette.WATER,
    val sizeScale: Float = 0.8f,
    val rangeDeg: Float = 30f,
    val ticks: Boolean = true
)
