package app.salahreminder

import app.salahreminder.engine.hijri.HijriCalendar
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class HijriFallbackTest {
    @Test fun tabularIsCloseToUmmAlQura() {
        val t = HijriCalendar.tabular(LocalDate.of(2024, 3, 11)) // 1 Ramadan 1445 (Umm al-Qura)
        assertEquals(1445, t.year); assertEquals(9, t.month); assertTrue(t.day in 1..2)
        val u = HijriCalendar.of(LocalDate.of(2026, 12, 9))
        assertTrue(u.year == 1448 && u.month in 6..7)
    }
}
