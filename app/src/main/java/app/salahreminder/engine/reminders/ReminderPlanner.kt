package app.salahreminder.engine.reminders

import app.salahreminder.domain.*
import app.salahreminder.engine.prayer.PrayerTimeEngine
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class PlannedEvent(
    /** Deterministic identity: TYPE|PRAYER|DATE. Same inputs always give the same key (duplicate prevention). */
    val key: String, val type: ReminderType, val prayer: Prayer, val prayerDate: LocalDate, val triggerAt: Instant,
)

class ReminderPlanner(private val engine: PrayerTimeEngine = PrayerTimeEngine()) {
    fun plan(
        s: AppSettings, now: Instant, completed: Set<String>, horizon: Duration = Duration.ofHours(48),
    ): List<PlannedEvent> {
        val zone = ZoneId.of(s.location.zoneId)
        val today = LocalDate.ofInstant(now, zone)
        val limit = now.plus(horizon)
        val out = mutableListOf<PlannedEvent>()
        for (offset in -1L..2L) { // yesterday's Isha can end after midnight
            val date = today.plusDays(offset)
            val day = engine.day(date, s.location, s.calc)
            for (p in Prayer.values()) {
                if (s.trackingEnabled && completionKey(date, p) in completed) continue
                val cfg = s.overrides[p]?.applyTo(s.global) ?: s.global
                val start = day.starts[p]; val end = day.ends[p]
                fun add(type: ReminderType, at: Instant?, enabled: Boolean) {
                    if (!enabled || at == null || !at.isAfter(now) || at.isAfter(limit)) return
                    out += PlannedEvent("${type.name}|${p.name}|$date", type, p, date, at)
                }
                add(ReminderType.PREPARATION, start?.minus(Duration.ofMinutes(cfg.prepMinutes.toLong())), cfg.prepEnabled && cfg.prepMinutes > 0)
                add(ReminderType.START, start, cfg.startEnabled)
                add(ReminderType.BEFORE_EXPIRY, end?.minus(Duration.ofMinutes(cfg.expiryMinutes.toLong())), cfg.expiryEnabled && cfg.expiryMinutes > 0)
                add(ReminderType.FINAL, end, cfg.finalEnabled && s.trackingEnabled)
            }
        }
        return out.sortedBy { it.triggerAt }
    }

    companion object {
        fun completionKey(date: LocalDate, p: Prayer) = "$date|${p.name}"
        fun parseKey(key: String): Triple<ReminderType, Prayer, LocalDate>? = runCatching {
            val (t, p, d) = key.split("|")
            Triple(ReminderType.valueOf(t), Prayer.valueOf(p), LocalDate.parse(d))
        }.getOrNull()
    }
}
