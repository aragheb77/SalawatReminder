package app.salahreminder.engine.hijri

import app.salahreminder.domain.DayBoundary
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField

data class HijriDate(val year: Int, val month: Int, val day: Int)

/**
 * Umm al-Qura via java.time when the platform provides it; if the platform class is unavailable or throws
 * (it must never crash the app), falls back to the tabular civil calendar, which can differ by about a day.
 * Calculated dates can also differ from locally announced ones: use [offsetDays].
 */
object HijriCalendar {
    fun of(date: LocalDate, offsetDays: Int = 0): HijriDate {
        val d = date.plusDays(offsetDays.toLong())
        return try {
            val h = HijrahDate.from(d)
            HijriDate(h.get(ChronoField.YEAR), h.get(ChronoField.MONTH_OF_YEAR), h.get(ChronoField.DAY_OF_MONTH))
        } catch (e: Throwable) { tabular(d) }
    }

    fun at(now: Instant, zone: ZoneId, maghrib: Instant?, boundary: DayBoundary, offsetDays: Int): HijriDate {
        var d = now.atZone(zone).toLocalDate() // not LocalDate.ofInstant: that needs API 33
        if (boundary == DayBoundary.MAGHRIB && maghrib != null && !now.isBefore(maghrib)) d = d.plusDays(1)
        return of(d, offsetDays)
    }

    /** Standard tabular (civil) Islamic calendar algorithm, pure integer math. */
    internal fun tabular(date: LocalDate): HijriDate {
        val jd = date.toEpochDay() + 2440588L
        var l = jd - 1948440L + 10632L
        val n = (l - 1) / 10631L
        l = l - 10631L * n + 354L
        val j = ((10985L - l) / 5316L) * ((50L * l) / 17719L) + (l / 5670L) * ((43L * l) / 15238L)
        l = l - ((30L - j) / 15L) * ((17719L * j) / 50L) - (j / 16L) * ((15238L * j) / 43L) + 29L
        val m = (24L * l) / 709L
        val d = l - (709L * m) / 24L
        val y = 30L * n + j - 30L
        return HijriDate(y.toInt(), m.toInt(), d.toInt())
    }
}
