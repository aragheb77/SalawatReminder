package app.salahreminder.ui

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.salahreminder.domain.Prayer
import app.salahreminder.engine.hijri.HijriCalendar
import app.salahreminder.engine.prayer.PrayerTimeEngine
import app.salahreminder.engine.qibla.Qibla
import app.salahreminder.engine.reminders.ReminderPlanner
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun TodayScreen(m: AppModel, onSetLocation: () -> Unit) {
    val s = m.settings
    val zone = ZoneId.of(s.location.zoneId)
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = Instant.now() } }
    val today = now.atZone(zone).toLocalDate()
    val engine = remember { PrayerTimeEngine() }
    val day = remember(today, s.location, s.calc) { engine.day(today, s.location, s.calc) }
    val tomorrowFajr = remember(today, s.location, s.calc) { engine.day(today.plusDays(1), s.location, s.calc).starts[Prayer.FAJR] }
    val next: Pair<Prayer, Instant>? = Prayer.values().firstNotNullOfOrNull { p -> day.starts[p]?.takeIf { it.isAfter(now) }?.let { p to it } }
        ?: tomorrowFajr?.let { Prayer.FAJR to it }
    val fmt = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withZone(zone)
    val h = HijriCalendar.at(now, zone, day.sunset, s.hijriBoundary, s.hijriOffsetDays)

    Page {
        Header(tr("Today", "اليوم"))
        if (!s.locationSet) Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text(tr("Set your location to get accurate prayer times. Prayer reminders stay off until you do.", "حدّد موقعك للحصول على مواقيت دقيقة. تبقى تذكيرات الصلاة متوقفة حتى تفعل."))
                Button(onClick = onSetLocation) { Text(tr("Set location", "تحديد الموقع")) }
            }
        }
        Text("${h.day} ${hijriMonth(h.month)} ${h.year} · $today · ${s.location.name}")
        Text("${s.calc.method} · ${s.calc.madhab} · " + tr("calculated, may differ from local announcements", "حسابي وقد يختلف عن الإعلان المحلي"),
            style = MaterialTheme.typography.bodySmall)
        if (next != null) {
            val d = Duration.between(now, next.second)
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)) {
                Column(Modifier.padding(16.dp)) {
                    Text(tr("Next prayer", "الصلاة القادمة"), color = MaterialTheme.colorScheme.onPrimary)
                    Text("${pName(next.first)} · ${fmt.format(next.second)}", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onPrimary)
                    Text(tr("in ", "بعد ") + "${d.toHours()}" + tr("h ", " س ") + "${d.toMinutes() % 60}" + tr("m", " د"), color = MaterialTheme.colorScheme.onPrimary)
                }
            }
        } else Text(tr("Prayer times cannot be determined for this location and date. Try another calculation method or location.",
            "تعذّر تحديد المواقيت لهذا الموقع والتاريخ. جرّب طريقة حساب أو موقعًا آخر."))
        Prayer.values().forEach { p ->
            val start = day.starts[p]; val end = day.ends[p]
            val key = ReminderPlanner.completionKey(today, p)
            val isDone = key in m.done
            val active = start != null && end != null && !now.isBefore(start) && now.isBefore(end)
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(pName(p) + if (active) "  ●" else "", style = MaterialTheme.typography.titleMedium)
                        Text("${start?.let { fmt.format(it) } ?: "—"} → ${end?.let { fmt.format(it) } ?: tr("unavailable", "غير متاح")}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (s.trackingEnabled) {
                        if (isDone) TextButton(onClick = { m.toggleDone(today, p) }) { Text("✓ " + tr("Done · undo", "تمّت · تراجع")) }
                        else Button(enabled = start != null && !now.isBefore(start), onClick = { m.toggleDone(today, p) }) { Text(tr("I prayed", "أكّدت الصلاة")) }
                    }
                }
            }
        }
    }
}

@Composable
fun HistoryScreen(m: AppModel) {
    val zone = ZoneId.of(m.settings.location.zoneId)
    val today = LocalDate.now(zone)
    var confirm by remember { mutableStateOf(false) }
    Page {
        Header(tr("History", "السجل"))
        if (!m.settings.trackingEnabled) Text(tr("Tracking is turned off in Settings > Notifications.", "التتبع متوقف من الإعدادات > الإشعارات."))
        (0..13).forEach { i ->
            val d = today.minusDays(i.toLong())
            val n = Prayer.values().count { ReminderPlanner.completionKey(d, it) in m.done }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(d.toString()); Text("$n / 5" + if (n == 5) "  ✓" else "")
            }
        }
        OutlinedButton(onClick = { confirm = true }) { Text(tr("Delete history", "حذف السجل")) }
    }
    if (confirm) Confirm(tr("Delete history?", "حذف السجل؟"), tr("All stored confirmations will be removed.", "ستُحذف كل التأكيدات المخزّنة."),
        tr("Delete", "حذف"), { m.clearHistory(); confirm = false }, { confirm = false })
}

private class CompassState(val azimuth: Float?, val accuracy: Int, val available: Boolean)

@Composable
private fun rememberCompass(lat: Double, lng: Double): CompassState {
    val ctx = LocalContext.current
    var az by remember { mutableStateOf<Float?>(null) }
    var acc by remember { mutableStateOf(SensorManager.SENSOR_STATUS_ACCURACY_HIGH) }
    val sm = remember { ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    val sensor = remember { sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) }
    DisposableEffect(lat, lng) {
        if (sensor == null) return@DisposableEffect onDispose { }
        val decl = GeomagneticField(lat.toFloat(), lng.toFloat(), 0f, System.currentTimeMillis()).declination
        val rot = FloatArray(9); val ori = FloatArray(3)
        var smooth: Float? = null
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(rot, e.values)
                SensorManager.getOrientation(rot, ori)
                val deg = ((Math.toDegrees(ori[0].toDouble()).toFloat() + decl) + 360f) % 360f
                val prev = smooth
                val v = if (prev == null) deg else {
                    val diff = ((deg - prev + 540f) % 360f) - 180f
                    (prev + 0.15f * diff + 360f) % 360f
                }
                smooth = v; az = v
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) { acc = a }
        }
        sm.registerListener(l, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(l) }
    }
    return CompassState(az, acc, sensor != null)
}

@Composable
fun QiblaScreen(m: AppModel) {
    val loc = m.settings.location
    val bearing = remember(loc) { Qibla.bearing(loc.lat, loc.lng).toFloat() }
    val km = remember(loc) { Qibla.distanceKm(loc.lat, loc.lng) }
    val c = rememberCompass(loc.lat, loc.lng)
    val primary = MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.outline
    val red = Color(0xFFB3261E)
    Page {
        Header(tr("Qibla", "القبلة"))
        Text(tr("Direction from true north: ", "الاتجاه من الشمال الحقيقي: ") + "${bearing.toInt()}°  ·  " + "${km.toInt()} " + tr("km to the Kaaba", "كم إلى الكعبة") + "  ·  ${loc.name}")
        val az = c.azimuth
        if (c.available && az != null) {
            val diff = (((bearing - az) + 540f) % 360f) - 180f
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(280.dp)) {
                    val ctr = center; val rad = size.minDimension / 2 - 8f
                    drawCircle(outline, rad, ctr, style = Stroke(4f))
                    rotate(-az, ctr) { drawLine(red, Offset(ctr.x, ctr.y - rad), Offset(ctr.x, ctr.y - rad + 28f), 8f) } // north
                    rotate(bearing - az, ctr) {
                        drawLine(primary, ctr, Offset(ctr.x, ctr.y - rad + 36f), 12f)
                        drawCircle(primary, 14f, Offset(ctr.x, ctr.y - rad + 36f))
                    }
                }
            }
            Text(if (kotlin.math.abs(diff) < 4f) tr("Aligned with the Qibla ✓", "أنت في اتجاه القبلة ✓") else tr("Turn ", "أدر الهاتف ") + "${kotlin.math.abs(diff).toInt()}°" + if (diff > 0) tr(" right", " لليمين") else tr(" left", " لليسار"),
                style = MaterialTheme.typography.titleMedium)
            Text(tr("Hold the phone flat. The red tick is north.", "أمسك الهاتف أفقيًا. العلامة الحمراء هي الشمال."), style = MaterialTheme.typography.bodySmall)
            if (c.accuracy < SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM)
                Text(tr("Compass needs calibration: move the phone in a figure 8. Keep away from metal and magnets.", "البوصلة تحتاج معايرة: حرّك الهاتف على شكل 8 وابتعد عن المعادن والمغناطيس."), color = red)
        } else {
            Text(if (c.available) tr("Waiting for the compass sensor…", "بانتظار حساس البوصلة…")
            else tr("This device has no compass sensor. Use the angle above with a physical compass or a map.", "لا يوجد حساس بوصلة في هذا الجهاز. استخدم الزاوية أعلاه مع بوصلة أو خريطة."))
        }
        Text(tr("Accuracy depends on your device sensors and surroundings. Verify against a known Qibla direction when possible.",
            "تعتمد الدقة على حساسات جهازك ومحيطك. تحقّق من اتجاه معروف للقبلة إن أمكن."), style = MaterialTheme.typography.bodySmall)
    }
}
