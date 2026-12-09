package app.salahreminder.engine.prayer

import app.salahreminder.domain.*
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

class PrayerDay(
    val date: LocalDate,
    val starts: Map<Prayer, Instant?>,
    /** End of each prayer's valid time under the selected convention; null = cannot be determined reliably. */
    val ends: Map<Prayer, Instant?>,
    val sunrise: Instant?, val sunset: Instant?,
)

class PrayerTimeEngine {
    fun day(date: LocalDate, loc: Location, calc: CalcSettings): PrayerDay {
        val d = SolarCalculator.compute(date, loc.lat, loc.lng, calc.method, calc.madhab)
        val n = SolarCalculator.compute(date.plusDays(1), loc.lat, loc.lng, calc.method, calc.madhab)
        fun adj(p: Prayer, i: Instant?) = i?.plus(Duration.ofMinutes((calc.offsetsMin[p] ?: 0).toLong()))
        val starts = mapOf(
            Prayer.FAJR to adj(Prayer.FAJR, d.fajr), Prayer.DHUHR to adj(Prayer.DHUHR, d.dhuhr),
            Prayer.ASR to adj(Prayer.ASR, d.asr), Prayer.MAGHRIB to adj(Prayer.MAGHRIB, d.sunset),
            Prayer.ISHA to adj(Prayer.ISHA, d.isha),
        )
        fun mid(a: Instant?, b: Instant?) = if (a == null || b == null) null
        else a.plusMillis(Duration.between(a, b).toMillis() / 2)
        val ishaEnd = when (calc.ishaEnd) {
            IshaEnd.ISLAMIC_MIDNIGHT -> mid(d.sunset, n.sunrise)
            IshaEnd.MIDPOINT_TO_FAJR -> mid(d.sunset, n.fajr)
            IshaEnd.FAJR -> n.fajr
        }
        val ends = mapOf(
            Prayer.FAJR to d.sunrise, Prayer.DHUHR to starts[Prayer.ASR], Prayer.ASR to d.sunset,
            Prayer.MAGHRIB to starts[Prayer.ISHA], Prayer.ISHA to ishaEnd,
        )
        return PrayerDay(date, starts, ends, d.sunrise, d.sunset)
    }
}
