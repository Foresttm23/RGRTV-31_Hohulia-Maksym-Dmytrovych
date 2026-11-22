package ua.kpi.hydromonitor.model

enum class EnergyZone(val title: String, val short: String) {
    TURBINES("Гідроагрегати", "ГА"),
    SPILLWAY("Водозлив і затвори", "Затвори"),
    SWITCHYARD("ОРУ і трансформатори", "ОРУ"),
    AUXILIARY("Допоміжні системи", "Допом.")
}

// Одна година споживання власних потреб ГЕС, МВт·год по зонах.
data class EnergySample(val timeMs: Long, val zones: Map<EnergyZone, Double>) {
    fun total(selected: Set<EnergyZone>) = selected.sumOf { zones[it] ?: 0.0 }
}

enum class EnergyRange(val title: String, val hours: Int, val bucketHours: Int) {
    DAY("24 год", 24, 1), THREE_DAYS("3 доби", 72, 3), WEEK("7 діб", 168, 6)
}

// Стовпчик/точка графіка: сума споживання за bucketHours годин.
data class EnergyBucket(val startMs: Long, val hours: Int, val value: Double)

data class EnergyStats(val total: Double, val average: Double, val peak: EnergyBucket?, val min: EnergyBucket?)

// scale ≥ 1 — у скільки разів збільшено; offset — частка [0..1] початку видимого вікна від усієї довжини.
data class ZoomState(val scale: Float = 1f, val offset: Float = 0f) {
    private val span get() = 1f / scale

    fun visible(count: Int): IntRange {
        if (count == 0) return IntRange.EMPTY
        val from = (offset.coerceIn(0f, 1f - span) * count).toInt().coerceIn(0, count - 1)
        val to = ((offset.coerceIn(0f, 1f - span) + span) * count).toInt().coerceIn(from + 1, count)
        return from until to
    }

    // Масштабування навколо точки focus (частка видимого вікна), щоб точка під пальцями лишалась на місці.
    fun zoomBy(factor: Float, focus: Float = 0.5f): ZoomState {
        val newScale = (scale * factor).coerceIn(MIN_SCALE, MAX_SCALE)
        val anchor = offset + focus * span
        val newSpan = 1f / newScale
        return ZoomState(newScale, (anchor - focus * newSpan).coerceIn(0f, 1f - newSpan))
    }

    fun panBy(deltaFraction: Float) = copy(offset = (offset + deltaFraction * span).coerceIn(0f, 1f - span))

    companion object {
        const val MIN_SCALE = 1f
        const val MAX_SCALE = 8f
    }
}
