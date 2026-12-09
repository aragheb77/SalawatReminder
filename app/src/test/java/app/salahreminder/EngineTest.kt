package app.salahreminder

import app.salahreminder.domain.*
import app.salahreminder.engine.prayer.PrayerTimeEngine
import app.salahreminder.engine.reminders.ReminderPlanner
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class EngineTest {
    private val cairo = Location(30.0131, 31.2089, "Giza", "Africa/Cairo")
    private val date = LocalDate.of(2026, 12, 9)

    private fun hm(i: Instant?) = i!!.atZone(ZoneId.of("Africa/Cairo")).toLocalTime()

    @Test fun orderingIsSane() {
        val d = PrayerTimeEngine().day(date, cairo, CalcSettings())
        val s = Prayer.values().map { d.starts[it]!! }
        assertEquals(s.sorted(), s)
        assertTrue(d.sunrise!! > d.starts[Prayer.FAJR]!! && d.sunrise!! < d.starts[Prayer.DHUHR]!!)
        Prayer.values().forEach { assertTrue(d.ends[it]!! > d.starts[it]!!) }
    }

    /** Values from an independent Python mirror of the algorithm (NOT an official timetable): +-2 min. Replace with
     *  authority timetables per docs/QA. */
    @Test fun matchesReferenceMirror() {
        val d = PrayerTimeEngine().day(date, cairo, CalcSettings())
        fun close(i: Instant?, h: Int, m: Int) = assertTrue(Math.abs(Duration.between(hm(i), LocalTime.of(h, m)).toMinutes()) <= 2)
        close(d.starts[Prayer.FAJR], 5, 7); close(d.starts[Prayer.DHUHR], 11, 47); close(d.starts[Prayer.ASR], 14, 37)
        close(d.starts[Prayer.MAGHRIB], 16, 55); close(d.starts[Prayer.ISHA], 18, 18)
    }

    @Test fun highLatitudeReturnsNullNotGarbage() {
        val d = PrayerTimeEngine().day(LocalDate.of(2026, 6, 21), Location(69.6, 19.0, "Tromso", "Europe/Oslo"), CalcSettings())
        assertNull(d.starts[Prayer.ISHA])
    }

    @Test fun overrideDoesNotLeakAndInherits() {
        val s = AppSettings(cairo, overrides = mapOf(Prayer.ASR to ReminderOverride(prepEnabled = false)))
        val now = Instant.parse("2026-12-09T00:00:00Z")
        val ev = ReminderPlanner().plan(s, now, emptySet())
        assertTrue(ev.none { it.prayer == Prayer.ASR && it.type == ReminderType.PREPARATION })
        assertTrue(ev.any { it.prayer == Prayer.FAJR && it.type == ReminderType.PREPARATION })
    }

    @Test fun planIsDeterministicAndCompletionSuppresses() {
        val s = AppSettings(cairo); val now = Instant.parse("2026-12-09T00:00:00Z")
        val a = ReminderPlanner().plan(s, now, emptySet()); val b = ReminderPlanner().plan(s, now, emptySet())
        assertEquals(a, b); assertEquals(a.size, a.map { it.key }.toSet().size)
        val c = ReminderPlanner().plan(s, now, setOf(ReminderPlanner.completionKey(date, Prayer.DHUHR)))
        assertTrue(c.none { it.prayer == Prayer.DHUHR && it.prayerDate == date })
    }
}
