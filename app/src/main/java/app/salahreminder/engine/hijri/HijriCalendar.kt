package app.salahreminder.engine.hijri

import app.salahreminder.domain.DayBoundary
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField

data class HijriDate(val year: Int, val month: Int, val day: Int)

/** Umm al-Qura via java.time. Calculated dates can differ from locally announced ones: use [offsetDays]. */
object HijriCalendar {
    fun of(date: LocalDate, offsetDays: Int = 0): HijriDate {
        val h = HijrahDate.from(date.plusDays(offsetDays.toLong()))
        return HijriDate(h.get(ChronoField.YEAR), h.get(ChronoField.MONTH_OF_YEAR), h.get(ChronoField.DAY_OF_MONTH))
    }

    fun at(now: Instant, zone: ZoneId, maghrib: Instant?, boundary: DayBoundary, offsetDays: Int): HijriDate {
        var d = LocalDate.ofInstant(now, zone)
        if (boundary == DayBoundary.MAGHRIB && maghrib != null && !now.isBefore(maghrib)) d = d.plusDays(1)
        return of(d, offsetDays)
    }
}
