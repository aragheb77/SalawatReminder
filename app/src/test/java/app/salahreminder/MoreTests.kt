package app.salahreminder

import app.salahreminder.domain.*
import app.salahreminder.engine.alarms.AlarmPlanner
import app.salahreminder.engine.hijri.HijriDate
import app.salahreminder.engine.qibla.Qibla
import app.salahreminder.profile.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class MoreTests {
    private val loc = Location(30.0131, 31.2089, "Giza", "Africa/Cairo")
    private fun alarm(id: String, title: String = "A", f: (CustomAlarm) -> CustomAlarm = { it }) = f(CustomAlarm(id = id, title = title))

    @Test fun qiblaBearings() {
        assertEquals(135.9, Qibla.bearing(30.0131, 31.2089), 0.5)
        assertEquals(119.0, Qibla.bearing(51.5074, -0.1278), 0.5)
        assertEquals(295.2, Qibla.bearing(-6.2088, 106.8456), 0.5)
        assertEquals(58.5, Qibla.bearing(40.7128, -74.0060), 0.5)
        assertTrue(Qibla.distanceKm(30.0131, 31.2089) in 1200.0..1400.0)
    }

    @Test fun recurrenceRules() {
        val mon = LocalDate.of(2026, 12, 7); val h = HijriDate(1448, 6, 13)
        val weekly = alarm("w") { it.copy(repeat = RepeatType.WEEKLY, weekdays = setOf(1, 4)) }
        assertTrue(AlarmPlanner.occurs(weekly, mon, h)); assertFalse(AlarmPlanner.occurs(weekly, mon.plusDays(1), h))
        val white = alarm("h") { it.copy(repeat = RepeatType.HIJRI_DAYS, hijriDays = setOf(13, 14, 15)) }
        assertTrue(AlarmPlanner.occurs(white, mon, h)); assertFalse(AlarmPlanner.occurs(white, mon, h.copy(day = 12)))
        val monthly = alarm("m") { it.copy(repeat = RepeatType.MONTHLY, dayOfMonth = 31) }
        assertTrue(AlarmPlanner.occurs(monthly, LocalDate.of(2027, 2, 28), h)) // clamps to month end
        val ranged = alarm("r") { it.copy(startDate = "2026-12-10") }
        assertFalse(AlarmPlanner.occurs(ranged, mon, h))
        val excluded = alarm("e") { it.copy(excluded = setOf("2026-12-07")) }
        assertFalse(AlarmPlanner.occurs(excluded, mon, h))
    }

    @Test fun prayerLinkedAlarmIsPlanned() {
        val a = alarm("p") { it.copy(anchor = AnchorType.PRAYER, prayer = Prayer.FAJR, offsetMin = -30) }
        val now = java.time.Instant.parse("2026-12-09T00:00:00Z")
        val ev = AlarmPlanner().plan(AppSettings(loc), listOf(a), now)
        assertTrue(ev.isNotEmpty()); assertEquals(ev.size, ev.map { it.key }.toSet().size)
    }

    @Test fun exportExcludesLocationAndRoundTrips() {
        val text = ProfileCodec.exportFull(AppSettings(loc), listOf(alarm("1", "Suhoor")), setOf(ProfileCodec.C_CALC, ProfileCodec.C_ALARMS), "t")
        assertFalse(text.contains("\"lat\"")); assertFalse(text.contains("Giza"))
        val (env, err) = ProfileCodec.parse(text)
        assertNull(err); assertEquals(ProfileCodec.KIND_FULL, env!!.kind); assertNull(env.full!!.global)
    }

    @Test fun rejectsBadFiles() {
        assertNotNull(ProfileCodec.parse("not json").second)
        assertNotNull(ProfileCodec.parse("{\"format\":\"other\",\"kind\":\"x\",\"createdAt\":\"\",\"appVersion\":\"\"}").second)
        val bad = ProfileCodec.exportAlarms(listOf(alarm("1") { it.copy(hour = 99) }), "t")
        assertNotNull(ProfileCodec.parse(bad).second)
        val dupIds = ProfileCodec.exportAlarms(listOf(alarm("1"), alarm("1")), "t")
        assertNotNull(ProfileCodec.parse(dupIds).second)
        assertNotNull(ProfileCodec.parse("x".repeat(ProfileCodec.MAX_BYTES + 1)).second)
    }

    @Test fun alarmImportNeverTouchesExistingAndHandlesDuplicates() {
        val existing = listOf(alarm("a", "Mon") { it.copy(repeat = RepeatType.WEEKLY, weekdays = setOf(1)) }, alarm("b", "Other"))
        val dupe = alarm("x", "Mon") { it.copy(repeat = RepeatType.WEEKLY, weekdays = setOf(1)) }
        val fresh = alarm("y", "New") { it.copy(hour = 3) }
        val skip = ProfileCodec.mergeAlarms(existing, listOf(dupe, fresh), setOf("x", "y"), emptyMap())
        assertEquals(3, skip.size); assertEquals(existing, skip.take(2))
        val both = ProfileCodec.mergeAlarms(existing, listOf(dupe), setOf("x"), mapOf("x" to DupChoice.KEEP_BOTH))
        assertEquals(3, both.size)
        val rep = ProfileCodec.mergeAlarms(existing, listOf(dupe.copy(hour = 9)), setOf("x"), mapOf("x" to DupChoice.REPLACE))
        assertEquals(2, rep.size); assertEquals("a", rep[0].id); assertEquals(9, rep[0].hour)
        assertEquals(existing, ProfileCodec.mergeAlarms(existing, listOf(fresh), emptySet(), emptyMap()))
    }

    @Test fun fullImportKeepsLocationAndUnselectedCategories() {
        val cur = AppSettings(loc, global = ReminderConfig(prepMinutes = 20))
        val f = FullPayload(calc = CalcSettings(method = CalcMethod.MWL), global = ReminderConfig(prepMinutes = 5))
        val (s, a) = ProfileCodec.applyFull(cur, emptyList(), f, setOf(ProfileCodec.C_CALC), AlarmMode.MERGE, emptySet(), emptyMap())
        assertEquals(CalcMethod.MWL, s.calc.method); assertEquals(20, s.global.prepMinutes); assertEquals(loc, s.location); assertTrue(a.isEmpty())
    }
}
