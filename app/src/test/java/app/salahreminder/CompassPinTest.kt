package app.salahreminder

import app.salahreminder.data.Pin
import app.salahreminder.ui.CompassMath
import org.junit.Assert.*
import org.junit.Test

class CompassPinTest {
    @Test fun angleWrap() {
        assertEquals(20f, CompassMath.diff(350f, 10f), 0.001f)
        assertEquals(-20f, CompassMath.diff(10f, 350f), 0.001f)
        assertEquals(10f, CompassMath.diff(170f, 180f), 0.001f)
        assertEquals(359f, CompassMath.normalize(-1f), 0.001f)
    }
    @Test fun smoothingCrossesNorthTheShortWay() {
        val v = CompassMath.smooth(359f, 3f, 0.5f)
        assertTrue(v in 0f..3f || v > 359f)
    }
    @Test fun interferenceAndTilt() {
        assertTrue(CompassMath.fieldOk(45f)); assertFalse(CompassMath.fieldOk(120f)); assertFalse(CompassMath.fieldOk(8f))
        assertTrue(CompassMath.isUpright(-85f)); assertFalse(CompassMath.isUpright(10f))
        assertTrue(CompassMath.aligned(136f, 133f)); assertFalse(CompassMath.aligned(136f, 100f))
    }
    @Test fun pinHashing() {
        val s = Pin.create("1234")
        assertTrue(Pin.verify("1234", s)); assertFalse(Pin.verify("1235", s)); assertFalse(Pin.verify("1234", null))
        assertNotEquals(Pin.create("1234"), s) // salted
        assertTrue(Pin.valid("0042")); assertFalse(Pin.valid("12a4")); assertFalse(Pin.valid("123"))
    }
}
