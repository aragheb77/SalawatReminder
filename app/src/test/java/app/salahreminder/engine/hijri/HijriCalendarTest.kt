package app.salahreminder.engine.hijri

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class HijriCalendarTest {
    @Test fun tabularFallbackMatchesReferenceDates() {
        assertEquals(HijriDate(1445, 9, 1), HijriCalendar.tabular(LocalDate.of(2024, 3, 11)))
        assertEquals(HijriDate(1448, 6, 28), HijriCalendar.tabular(LocalDate.of(2026, 12, 9)))
    }

    @Test fun tabularFallbackAppliesDateOffset() {
        assertEquals(HijriCalendar.tabular(LocalDate.of(2026, 12, 10)), HijriCalendar.tabular(LocalDate.of(2026, 12, 9).plusDays(1)))
    }
}
