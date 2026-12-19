package app.salahreminder

import app.salahreminder.domain.*
import app.salahreminder.engine.prayer.PrayerTimeEngine
import app.salahreminder.engine.reminders.ReminderPlanner
import app.salahreminder.engine.reminders.SyncDiff
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class ReliabilityAndSunriseTest {
    private val want = mapOf("a" to 1000L, "b" to 2000L)

    /** The reported bug: Android wiped the alarms, the app's own ledger survived. Everything must be registered again. */
    @Test fun wipedAlarmsWithSurvivingLedgerAreReRegistered() {
        val r = SyncDiff.diff(want, prev = want, isRegistered = { false }, force = false)
        assertEquals(setOf("a", "b"), r.schedule.keys); assertTrue(r.cancel.isEmpty())
    }
    @Test fun nothingRescheduledWhenSystemStillHoldsThem() {
        assertTrue(SyncDiff.diff(want, want, { true }, false).schedule.isEmpty())
    }
    @Test fun changedTimeIsRescheduledAndStaleIsCancelled() {
        val r = SyncDiff.diff(mapOf("a" to 1500L), prev = want, isRegistered = { true }, force = false)
        assertEquals(setOf("a"), r.schedule.keys); assertEquals(setOf("b"), r.cancel)
    }
    @Test fun forceReRegistersEverything() {
        assertEquals(setOf("a", "b"), SyncDiff.diff(want, want, { true }, true).schedule.keys)
    }

    private val giza = Location(30.0131, 31.2089, "Giza", "Africa/Cairo")

    @Test fun fajrEndsExactlyAtSunrise() {
        val d = PrayerTimeEngine().day(LocalDate.of(2026, 12, 9), giza, CalcSettings())
        assertNotNull(d.sunrise); assertEquals(d.sunrise, d.ends[Prayer.FAJR])
        assertTrue(d.sunrise!! > d.starts[Prayer.FAJR]!!)
    }
    @Test fun fajrOffsetShiftsStartButNeverTheSunriseEnd() {
        val base = PrayerTimeEngine().day(LocalDate.of(2026, 12, 9), giza, CalcSettings())
        val off = PrayerTimeEngine().day(LocalDate.of(2026, 12, 9), giza, CalcSettings(offsetsMin = mapOf(Prayer.FAJR to 5)))
        assertEquals(base.ends[Prayer.FAJR], off.ends[Prayer.FAJR])
        assertEquals(base.starts[Prayer.FAJR]!!.plusSeconds(300), off.starts[Prayer.FAJR])
    }
    @Test fun fajrExpiryReminderIsPlannedBeforeSunrise() {
        val s = AppSettings(giza, global = ReminderConfig(expiryEnabled = true, expiryMinutes = 10))
        val now = Instant.parse("2026-12-09T00:00:00Z")
        val sunrise = PrayerTimeEngine().day(LocalDate.of(2026, 12, 9), giza, CalcSettings()).sunrise!!
        val ev = ReminderPlanner().plan(s, now, emptySet()).first { it.prayer == Prayer.FAJR && it.type == ReminderType.BEFORE_EXPIRY && it.prayerDate == LocalDate.of(2026, 12, 9) }
        assertEquals(sunrise.minusSeconds(600), ev.triggerAt)
    }
}
