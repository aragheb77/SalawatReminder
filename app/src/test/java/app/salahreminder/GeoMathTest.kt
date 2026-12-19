package app.salahreminder

import app.salahreminder.engine.geo.GeoMath
import org.junit.Assert.*
import org.junit.Test

class GeoMathTest {
    @Test fun distances() {
        assertEquals(344.0, GeoMath.distanceKm(51.5074, -0.1278, 48.8566, 2.3522), 4.0)    // London-Paris
        assertEquals(4.4, GeoMath.distanceKm(30.0131, 31.2089, 30.0444, 31.2357), 0.6)       // Giza-Cairo
        assertEquals(0.0, GeoMath.distanceKm(10.0, 10.0, 10.0, 10.0), 0.0001)
    }
    @Test fun updatePolicy() {
        assertFalse(GeoMath.shouldApply(1.2, zoneChanged = false, locationSet = true))   // small drift: do not jitter the times
        assertTrue(GeoMath.shouldApply(7.0, zoneChanged = false, locationSet = true))    // moved: update
        assertTrue(GeoMath.shouldApply(0.1, zoneChanged = true, locationSet = true))     // new time zone: update
        assertTrue(GeoMath.shouldApply(0.0, zoneChanged = false, locationSet = false))   // first fix: apply
    }
}
