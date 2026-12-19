package app.salahreminder.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.salahreminder.domain.Prayer
import app.salahreminder.engine.prayer.PrayerTimeEngine
import app.salahreminder.engine.qibla.Qibla
import app.salahreminder.engine.reminders.ReminderPlanner
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

private val Gold = Color(0xFFFFC93C)

@Composable
fun Star(sz: Dp, color: Color = Gold) {
    Canvas(Modifier.size(sz)) {
        val r = this.size.minDimension / 2; val c = center
        val p = Path()
        for (i in 0 until 10) {
            val a = Math.PI / 5 * i - Math.PI / 2; val rad = if (i % 2 == 0) r else r * 0.45f
            val x = (c.x + rad * cos(a)).toFloat(); val y = (c.y + rad * sin(a)).toFloat()
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close(); drawPath(p, color)
    }
}

@Composable
private fun Mascot(sz: Dp) {
    val bg = MaterialTheme.colorScheme.background
    val dark = Color(0xFF1B2A41)
    Canvas(Modifier.size(sz)) {
        val w = size.width; val h = size.height
        drawCircle(Gold, w * 0.38f, Offset(w * 0.48f, h * 0.5f))
        drawCircle(bg, w * 0.32f, Offset(w * 0.70f, h * 0.40f))
        drawCircle(dark, 5f, Offset(w * 0.36f, h * 0.50f)); drawCircle(dark, 5f, Offset(w * 0.52f, h * 0.55f))
        drawArc(dark, 20f, 140f, false, Offset(w * 0.32f, h * 0.52f), Size(w * 0.26f, h * 0.2f), style = Stroke(6f, cap = StrokeCap.Round))
    }
}

@Composable
fun KidsRoot(m: AppModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var pin by remember { mutableStateOf(false) }
    Scaffold(containerColor = MaterialTheme.colorScheme.background, bottomBar = {
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(tr("Today", "اليوم"), tr("Qibla", "القبلة"), tr("My stars", "نجومي")).forEachIndexed { i, t ->
                if (tab == i) Button(onClick = { tab = i }, modifier = Modifier.weight(1f).height(56.dp)) { Text(t) }
                else OutlinedButton(onClick = { tab = i }, modifier = Modifier.weight(1f).height(56.dp), border = BorderStroke(2.dp, MaterialTheme.colorScheme.outline)) { Text(t) }
            }
        }
    }) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) { 0 -> KidToday(m); 1 -> KidQibla(m); else -> KidStars(m) }
            TextButton(onClick = { pin = true }, modifier = Modifier.align(Alignment.TopStart).padding(4.dp)) { Text(tr("Parents", "الوالدان")) }
        }
    }
    if (pin) PinDialog(m.settings.parentPinHash, { pin = false }) { pin = false; m.setKidsMode(false) }
}

@Composable
fun KidToday(m: AppModel) {
    val s = m.settings
    val zone = ZoneId.of(s.location.zoneId)
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = Instant.now() } }
    val today = now.atZone(zone).toLocalDate()
    val engine = remember { PrayerTimeEngine() }
    val day = remember(today, s.location, s.calc) { engine.day(today, s.location, s.calc) }
    val current: Prayer? = Prayer.values().firstOrNull { p ->
        val st = day.starts[p]; val en = day.ends[p]; st != null && en != null && !now.isBefore(st) && now.isBefore(en) }
    val next = Prayer.values().firstNotNullOfOrNull { p -> day.starts[p]?.takeIf { it.isAfter(now) }?.let { p to it } }
    val afterSunrise = day.sunrise?.let { !now.isBefore(it) } == true && day.starts[Prayer.DHUHR]?.let { now.isBefore(it) } == true
    fun isDone(p: Prayer) = ReminderPlanner.completionKey(today, p) in m.done
    val stars = Prayer.values().count { isDone(it) }
    var celebrate by remember { mutableIntStateOf(0) }
    Box(Modifier.fillMaxSize()) {
    Page {
        Spacer(Modifier.height(24.dp))
        Text(tr("Hello, champion!", "مرحبًا يا بطل!"), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Mascot(130.dp) }
        Card(Modifier.fillMaxWidth()) {
            Text(when {
                !s.locationSet -> tr("Ask a parent to set the location.", "اطلب من والديك تحديد الموقع.")
                current != null && !isDone(current) -> tr("It is time for ${pName(current)}. Let's pray together!", "حان وقت صلاة ${pName(current)}. هيا نصلّي معًا!")
                current != null -> tr("Well done! You prayed ${pName(current)}.", "أحسنت! صلّيت ${pName(current)}.")
                afterSunrise -> tr("The sun is up! Fajr time has ended.", "طلعت الشمس! انتهى وقت الفجر.")
                next != null -> tr("Next prayer: ", "الصلاة القادمة: ") + pName(next.first) + tr(" in ", " بعد ") + remaining(Duration.between(now, next.second))
                else -> tr("Come back later.", "عد لاحقًا.")
            }, Modifier.padding(18.dp), style = MaterialTheme.typography.titleMedium)
        }
        val canPray = s.locationSet && current != null && !isDone(current)
        Button(enabled = canPray, onClick = { current?.let { m.toggleDone(today, it); celebrate++ } },
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary, contentColor = MaterialTheme.colorScheme.onSecondary,
                disabledContainerColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth().height(76.dp)) {
            Text(tr("I prayed!", "صلّيت!"), fontSize = 26.sp); if (s.starsEnabled) { Spacer(Modifier.width(8.dp)); Star(32.dp, MaterialTheme.colorScheme.onSecondary) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Prayer.values().forEach { p ->
                val done = isDone(p); val cur = p == current
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(58.dp).background(if (done) Gold else Color.White, CircleShape)
                        .border(if (cur) 5.dp else 3.dp, if (cur) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape), contentAlignment = Alignment.Center) {
                        if (done) { if (s.starsEnabled) Star(30.dp, Color.White) else Text("✓", style = MaterialTheme.typography.titleLarge) }
                    }
                    Text(pName(p), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (s.starsEnabled) Text(tr("Stars today: $stars", "نجوم اليوم: $stars"), modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
    }
    CelebrationOverlay(celebrate, s.starsEnabled)
    }
}

@Composable
fun KidQibla(m: AppModel) {
    LockPortrait()
    LaunchedEffect(Unit) { m.refreshLocation() }
    val loc = m.settings.location
    val bearing = remember(loc) { Qibla.bearing(loc.lat, loc.lng).toFloat() }
    val c = rememberCompass(loc.lat, loc.lng)
    Page {
        Spacer(Modifier.height(24.dp))
        Text(tr("Where is the Qibla?", "أين القبلة؟"), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        val az = c.azimuth
        if (!m.settings.locationSet) Text(tr("Ask a parent to set the location first.", "اطلب من والديك تحديد الموقع أولًا."), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        else if (c.available && az != null) {
            val aligned = c.reliable && CompassMath.aligned(bearing, az)
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                CompassDial(az, bearing, if (!c.reliable) MaterialTheme.colorScheme.outline else if (aligned) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary, 300.dp)
            }
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = if (aligned) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surface)) {
                Text(when {
                    !c.reliable -> tr("Wiggle the phone like a number 8!", "حرّك الهاتف على شكل رقم 8!")
                    aligned -> tr("Great job! You are facing the Qibla!", "أحسنت! أنت في اتجاه القبلة!")
                    else -> tr("Turn the phone until the arrow turns green.", "أدر هاتفك حتى يصبح السهم أخضر.")
                }, Modifier.padding(18.dp).fillMaxWidth(), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
            }
            Text(tr("Hold the phone flat.", "أمسك الهاتف مستويًا."), modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
        } else Text(tr("This phone has no compass. Ask a parent for help.", "لا توجد بوصلة في هذا الهاتف. اطلب مساعدة والديك."), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun KidStars(m: AppModel) {
    val zone = ZoneId.of(m.settings.location.zoneId)
    val today = remember { java.time.LocalDate.now(zone) }
    val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
    fun done(d: java.time.LocalDate, p: Prayer) = ReminderPlanner.completionKey(d, p) in m.done
    val total = days.sumOf { d -> Prayer.values().count { done(d, it) } }
    var streak = 0
    for (d in days.reversed()) { if (done(d, Prayer.FAJR)) streak++ else if (d != today) break }
    Page {
        Spacer(Modifier.height(24.dp))
        Text(tr("My stars", "نجومي"), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        if (!m.settings.starsEnabled) { Text(tr("Stars are turned off by your parents.", "أوقف والداك النجوم.")); return@Page }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) { Text("$total", fontSize = 44.sp, style = MaterialTheme.typography.headlineMedium); Spacer(Modifier.width(8.dp)); Star(44.dp) }
                Text(tr("stars this week", "نجمة هذا الأسبوع"))
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                days.forEach { d ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()), style = MaterialTheme.typography.bodySmall)
                        Prayer.values().forEach { p ->
                            Box(Modifier.padding(2.dp).size(20.dp).background(if (done(d, p)) Gold else Color.White, CircleShape).border(2.dp, if (done(d, p)) Gold else MaterialTheme.colorScheme.outline, CircleShape))
                        }
                    }
                }
            }
        }
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
            Text(if (streak >= 3) tr("New badge! Fajr star: $streak days in a row", "شارة جديدة! نجم الفجر: $streak أيام متتالية")
            else tr("Pray Fajr 3 days in a row to get the Fajr star badge!", "صلِّ الفجر ٣ أيام متتالية لتحصل على شارة نجم الفجر!"), Modifier.padding(16.dp), style = MaterialTheme.typography.titleMedium)
        }
        Text(tr("For parents: stars are only encouragement and can be turned off.", "للوالدين: النجوم تشجيع فقط ويمكن إيقافها."), style = MaterialTheme.typography.bodySmall)
    }
}
