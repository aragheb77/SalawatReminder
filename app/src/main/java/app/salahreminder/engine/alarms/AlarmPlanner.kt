package app.salahreminder.engine.alarms

import app.salahreminder.domain.*
import app.salahreminder.engine.hijri.HijriCalendar
import app.salahreminder.engine.hijri.HijriDate
import app.salahreminder.engine.prayer.PrayerTimeEngine
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class AlarmEvent(val key: String, val alarmId: String, val date: LocalDate, val triggerAt: Instant)

class AlarmPlanner(private val engine: PrayerTimeEngine = PrayerTimeEngine()) {
    fun plan(s: AppSettings, alarms: List<CustomAlarm>, now: Instant, horizon: Duration = Duration.ofHours(48)): List<AlarmEvent> {
        val active = alarms.filter { it.enabled }
        if (active.isEmpty()) return emptyList()
        val zone = ZoneId.of(s.location.zoneId)
        val today = LocalDate.ofInstant(now, zone)
        val limit = now.plus(horizon)
        val out = mutableListOf<AlarmEvent>()
        for (offset in -1L..2L) {
            val date = today.plusDays(offset)
            val day = engine.day(date, s.location, s.calc)
            for (a in active) {
                val trig: Instant = when (a.anchor) {
                    AnchorType.CLOCK -> date.atTime(a.hour, a.minute).atZone(zone).toInstant()
                    AnchorType.PRAYER -> day.starts[a.prayer]?.plus(Duration.ofMinutes(a.offsetMin.toLong()))
                } ?: continue
                if (!trig.isAfter(now) || trig.isAfter(limit)) continue
                val hijri = HijriCalendar.at(trig, zone, day.sunset, s.hijriBoundary, s.hijriOffsetDays)
                if (!occurs(a, date, hijri)) continue
                out += AlarmEvent("ALARM|${a.id}|$date", a.id, date, trig)
            }
        }
        return out.sortedBy { it.triggerAt }
    }

    companion object {
        fun occurs(a: CustomAlarm, date: LocalDate, hijri: HijriDate): Boolean = try {
            if (date.toString() in a.excluded) false
            else if (a.startDate != null && date.isBefore(LocalDate.parse(a.startDate))) false
            else if (a.endDate != null && date.isAfter(LocalDate.parse(a.endDate))) false
            else when (a.repeat) {
                RepeatType.ONCE -> a.onceDate == date.toString()
                RepeatType.DAILY -> true
                RepeatType.WEEKLY -> date.dayOfWeek.value in a.weekdays
                RepeatType.MONTHLY -> date.dayOfMonth == minOf(a.dayOfMonth, date.lengthOfMonth())
                RepeatType.EVERY_N_DAYS -> {
                    val start = a.startDate?.let { LocalDate.parse(it) }
                    if (start == null || a.intervalDays < 1) false
                    else { val d = ChronoUnit.DAYS.between(start, date); d >= 0 && d % a.intervalDays == 0L }
                }
                RepeatType.HIJRI_DATE -> hijri.month == a.hijriMonth && hijri.day in a.hijriDays
                RepeatType.HIJRI_DAYS -> hijri.day in a.hijriDays
            }
        } catch (e: Exception) { false }
    }
}
