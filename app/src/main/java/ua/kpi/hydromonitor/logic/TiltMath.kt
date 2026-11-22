package ua.kpi.hydromonitor.logic

import ua.kpi.hydromonitor.model.Vec3
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.sqrt

data class Tilt(val rollDeg: Double, val pitchDeg: Double)

object TiltMath {
    // Крен (вісь Y) і тангаж (вісь X) за вектором сили тяжіння. atan2 з модулем двох інших осей, а не з однією
    // віссю, дає коректний результат у всьому діапазоні ±90° без ділення на нуль, коли телефон стоїть сторчма.
    fun fromAccel(a: Vec3): Tilt {
        val x = a.x.toDouble()
        val y = a.y.toDouble()
        val z = a.z.toDouble()
        return Tilt(
            rollDeg = Math.toDegrees(atan2(x, sqrt(y * y + z * z))),
            pitchDeg = Math.toDegrees(atan2(y, sqrt(x * x + z * z)))
        )
    }

    // Повний кут між нормаллю екрана й вертикаллю.
    fun totalDeg(a: Vec3): Double {
        val norm = sqrt((a.x * a.x + a.y * a.y + a.z * a.z).toDouble())
        return if (norm < 1e-6) 0.0 else Math.toDegrees(acos((a.z / norm).coerceIn(-1.0, 1.0)))
    }

    // Експоненційний фільтр низьких частот: alpha=1 — без згладжування, менше alpha — плавніше, але повільніше.
    fun lowPass(previous: Double?, next: Double, alpha: Float): Double =
        if (previous == null) next else previous + alpha * (next - previous)
}
