package app.salahreminder.engine.prayer

import app.salahreminder.domain.CalcMethod
import app.salahreminder.domain.Madhab
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.*

/** Offline astronomical calculation (Meeus-based solar position). Pure Kotlin, no Android types. */
object SolarCalculator {
    class DayTimes(
        val fajr: Instant?, val sunrise: Instant?, val dhuhr: Instant?,
        val asr: Instant?, val sunset: Instant?, val isha: Instant?,
    )

    private class Sun(val decl: Double, val eqtHours: Double)

    private fun r(d: Double) = Math.toRadians(d)
    private fun n24(x: Double) = ((x % 24.0) + 24.0) % 24.0
    private fun n360(x: Double) = ((x % 360.0) + 360.0) % 360.0

    fun julianDay(date: LocalDate): Double {
        var y = date.year; var m = date.monthValue; val d = date.dayOfMonth
        if (m <= 2) { y -= 1; m += 12 }
        val a = y / 100; val b = 2 - a + a / 4
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + d + b - 1524.5
    }

    private fun sun(jd: Double): Sun {
        val t = (jd - 2451545.0) / 36525.0
        val l0 = n360(280.46646 + 36000.76983 * t + 0.0003032 * t * t)
        val m = n360(357.52911 + 35999.05029 * t - 0.0001537 * t * t)
        val c = (1.914602 - 0.004817 * t - 0.000014 * t * t) * sin(r(m)) +
            (0.019993 - 0.000101 * t) * sin(r(2 * m)) + 0.000289 * sin(r(3 * m))
        val om = 125.04 - 1934.136 * t
        val lam = l0 + c - 0.00569 - 0.00478 * sin(r(om))
        val eps = 23.439291 - 0.0130042 * t + 0.00256 * cos(r(om))
        val ra = Math.toDegrees(atan2(cos(r(eps)) * sin(r(lam)), cos(r(lam))))
        val dec = Math.toDegrees(asin(sin(r(eps)) * sin(r(lam))))
        val e = n360(l0 - 0.0057183 - ra + 180.0) - 180.0
        return Sun(dec, e / 15.0)
    }

    private fun midDay(jd: Double, t: Double) = n24(12.0 - sun(jd + t).eqtHours)

    /** Hours (solar-local) when the sun reaches [angle] degrees below the horizon; NaN if it never does. */
    private fun angleTime(jd: Double, lat: Double, angle: Double, t: Double, ccw: Boolean): Double {
        val dec = sun(jd + t).decl
        val x = (-sin(r(angle)) - sin(r(dec)) * sin(r(lat))) / (cos(r(dec)) * cos(r(lat)))
        if (x < -1.0 || x > 1.0) return Double.NaN
        val v = Math.toDegrees(acos(x)) / 15.0
        return midDay(jd, t) + if (ccw) -v else v
    }

    private fun asrTime(jd: Double, lat: Double, factor: Double, t: Double): Double {
        val dec = sun(jd + t).decl
        val angle = -Math.toDegrees(atan(1.0 / (factor + tan(r(abs(lat - dec))))))
        return angleTime(jd, lat, angle, t, false)
    }

    /** [date] is the LOCAL calendar date at the location. Returns null for events that do not occur (e.g. high latitudes). */
    fun compute(date: LocalDate, lat: Double, lng: Double, method: CalcMethod, madhab: Madhab): DayTimes {
        val jd = julianDay(date) - lng / 360.0
        val base = date.atStartOfDay(ZoneOffset.UTC).toInstant()
        fun inst(h: Double): Instant? =
            if (h.isNaN()) null else base.plusMillis(((h - lng / 15.0) * 3_600_000.0).toLong())
        val sunset = angleTime(jd, lat, 0.833, 18.0 / 24, false)
        val isha = if (method.ishaMinutes > 0) sunset + method.ishaMinutes / 60.0
        else angleTime(jd, lat, method.isha, 18.0 / 24, false)
        return DayTimes(
            fajr = inst(angleTime(jd, lat, method.fajr, 5.0 / 24, true)),
            sunrise = inst(angleTime(jd, lat, 0.833, 6.0 / 24, true)),
            dhuhr = inst(midDay(jd, 12.0 / 24)),
            asr = inst(asrTime(jd, lat, madhab.shadowFactor, 13.0 / 24)),
            sunset = inst(sunset),
            isha = inst(isha),
        )
    }
}
