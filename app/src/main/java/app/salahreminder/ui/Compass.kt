package app.salahreminder.ui

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlin.math.abs
import kotlin.math.sqrt

/** Pure helpers (unit-tested on the JVM). */
object CompassMath {
    fun normalize(d: Float) = ((d % 360f) + 360f) % 360f
    /** Signed shortest rotation from [a] to [b], in -180..180. */
    fun diff(a: Float, b: Float): Float = ((b - a + 540f) % 360f) - 180f
    fun smooth(prev: Float?, v: Float, alpha: Float = 0.15f): Float = if (prev == null) normalize(v) else normalize(prev + alpha * diff(prev, v))
    /** Earth's field is roughly 25-65 microtesla; far outside means magnets/metal/interference. */
    fun fieldOk(microTesla: Float) = microTesla in 20f..70f
    /** Phone held upright (screen facing the user) rather than flat. */
    fun isUpright(pitchDeg: Float) = abs(pitchDeg) > 50f
    fun aligned(qibla: Float, azimuth: Float, tolerance: Float = 5f) = abs(diff(azimuth, qibla)) <= tolerance
}

class CompassState(
    val azimuth: Float?, val available: Boolean, val reliable: Boolean, val fieldUt: Float?, val upright: Boolean,
)

/**
 * Heading in degrees from TRUE north. Fixes: picks the measurement axis from the phone's tilt (flat vs upright),
 * measures the magnetic field strength to detect interference, and reports "unreliable" instead of a wrong direction.
 * Screen rotation is not compensated: the Qibla screens lock portrait.
 */
@Composable
fun rememberCompass(lat: Double, lng: Double): CompassState {
    val ctx = LocalContext.current
    var az by remember { mutableStateOf<Float?>(null) }
    var field by remember { mutableStateOf<Float?>(null) }
    var acc by remember { mutableIntStateOf(SensorManager.SENSOR_STATUS_ACCURACY_HIGH) }
    var upright by remember { mutableStateOf(false) }
    val sm = remember { ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    val rotSensor = remember { sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) }
    val magSensor = remember { sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) }
    DisposableEffect(lat, lng) {
        if (rotSensor == null) return@DisposableEffect onDispose { }
        val decl = GeomagneticField(lat.toFloat(), lng.toFloat(), 0f, System.currentTimeMillis()).declination
        val rot = FloatArray(9); val rot2 = FloatArray(9); val ori = FloatArray(3)
        var smooth: Float? = null
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(rot, e.values)
                SensorManager.getOrientation(rot, ori)
                val pitch = Math.toDegrees(ori[1].toDouble()).toFloat()
                val up = CompassMath.isUpright(pitch)
                val m = if (up) { SensorManager.remapCoordinateSystem(rot, SensorManager.AXIS_X, SensorManager.AXIS_Z, rot2); rot2 } else rot
                SensorManager.getOrientation(m, ori)
                smooth = CompassMath.smooth(smooth, CompassMath.normalize(Math.toDegrees(ori[0].toDouble()).toFloat() + decl))
                az = smooth; upright = up
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) { acc = a }
        }
        val ml = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val v = sqrt(e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2])
                field = field?.let { it + 0.2f * (v - it) } ?: v
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        sm.registerListener(l, rotSensor, SensorManager.SENSOR_DELAY_UI)
        if (magSensor != null) sm.registerListener(ml, magSensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(l); sm.unregisterListener(ml) }
    }
    val f = field
    val reliable = acc >= SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM && (f == null || CompassMath.fieldOk(f))
    return CompassState(az, rotSensor != null, reliable, f, upright)
}

/** Locks portrait while a compass screen is shown. */
@Composable
fun LockPortrait() {
    val a = LocalContext.current as? android.app.Activity
    DisposableEffect(Unit) {
        val old = a?.requestedOrientation
        a?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        onDispose { if (old != null) a.requestedOrientation = old }
    }
}
