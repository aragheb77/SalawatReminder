package app.salahreminder.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import app.salahreminder.LocaleHelper
import app.salahreminder.data.Diagnostics
import app.salahreminder.domain.*
import app.salahreminder.engine.hijri.HijriCalendar
import app.salahreminder.engine.prayer.PrayerTimeEngine
import app.salahreminder.engine.qibla.Qibla
import app.salahreminder.engine.reminders.ReminderPlanner
import app.salahreminder.profile.ProfileCodec
import app.salahreminder.scheduler.NotificationHelper
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

fun remaining(d: Duration) = "${d.toHours()}" + tr("h ", " س ") + "${d.toMinutes() % 60}" + tr("m", " د")

@Composable
private fun Ring(progress: Float, size: Dp, content: @Composable ColumnScope.() -> Unit) {
    val track = MaterialTheme.colorScheme.primaryContainer
    val prim = MaterialTheme.colorScheme.primary
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = 20f
            val tl = Offset(w / 2, w / 2); val sz = Size(this.size.width - w, this.size.height - w)
            drawArc(track, -90f, 360f, false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
            drawArc(prim, -90f, 360f * progress, false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, content = content)
    }
}

/** Shared by adult and kids Qibla screens. */
@Composable
fun CompassDial(az: Float, bearing: Float, arrow: Color, size: Dp) {
    val outline = MaterialTheme.colorScheme.outline
    val north = Color(0xFFB3261E)
    Canvas(Modifier.size(size)) {
        val c = center; val rad = this.size.minDimension / 2 - 10f
        drawCircle(outline, rad, c, style = Stroke(6f))
        rotate(-az, c) { drawLine(north, Offset(c.x, c.y - rad), Offset(c.x, c.y - rad + 30f), 9f) }
        rotate(bearing - az, c) {
            drawLine(arrow, c, Offset(c.x, c.y - rad + 40f), 16f, cap = StrokeCap.Round)
            drawCircle(arrow, 18f, Offset(c.x, c.y - rad + 40f))
        }
    }
}

@Composable
fun TodayScreen(m: AppModel, onNewAlarm: () -> Unit = {}, onQibla: () -> Unit = {}, onSetLocation: () -> Unit) {
    val s = m.settings
    val zone = ZoneId.of(s.location.zoneId)
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = Instant.now() } }
    val today = now.atZone(zone).toLocalDate()
    val engine = remember { PrayerTimeEngine() }
    val day = remember(today, s.location, s.calc) { engine.day(today, s.location, s.calc) }
    val tomorrowFajr = remember(today, s.location, s.calc) { engine.day(today.plusDays(1), s.location, s.calc).starts[Prayer.FAJR] }
    val fmt = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withZone(zone)
    val h = HijriCalendar.at(now, zone, day.sunset, s.hijriBoundary, s.hijriOffsetDays)
    val current: Prayer? = Prayer.values().firstOrNull { p ->
        val st = day.starts[p]; val en = day.ends[p]; st != null && en != null && !now.isBefore(st) && now.isBefore(en) }
    val next: Pair<Prayer, Instant>? = Prayer.values().firstNotNullOfOrNull { p -> day.starts[p]?.takeIf { it.isAfter(now) }?.let { p to it } }
        ?: tomorrowFajr?.let { Prayer.FAJR to it }

    Page {
        Text(tr("As-salamu alaykum", "السلام عليكم"), style = MaterialTheme.typography.headlineMedium)
        Text("${h.day} ${hijriMonth(h.month)} ${h.year} · $today · ${s.location.name}", style = MaterialTheme.typography.bodyMedium)
        if (s.autoLocation) Text("◎ " + tr("Auto location", "موقع تلقائي") + (if (s.locationUpdatedAt > 0) " · " + tr("updated ", "حُدّث قبل ") + ((System.currentTimeMillis() - s.locationUpdatedAt) / 60000) + tr(" min ago", " د") else ""), style = MaterialTheme.typography.bodySmall)
        m.locationNote?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        if (!s.locationSet) Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("Set your location for accurate times. Prayer reminders stay off until you do.", "حدّد موقعك للحصول على مواقيت دقيقة. تبقى تذكيرات الصلاة متوقفة حتى تفعل."))
                Button(onClick = onSetLocation) { Text(tr("Set location", "تحديد الموقع")) }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (current != null) {
                    val st = day.starts[current]!!; val en = day.ends[current]!!
                    val prog = (Duration.between(st, now).seconds.toFloat() / Duration.between(st, en).seconds).coerceIn(0f, 1f)
                    Ring(prog, 190.dp) {
                        Text(pName(current), style = MaterialTheme.typography.headlineMedium)
                        Text((if (current == Prayer.FAJR) tr("ends at sunrise in ", "ينتهي عند الشروق بعد ") else tr("ends in ", "ينتهي بعد ")) + remaining(Duration.between(now, en)), style = MaterialTheme.typography.bodySmall)
                    }
                    if (s.trackingEnabled) {
                        val key = ReminderPlanner.completionKey(today, current)
                        if (key in m.done) TextButton(onClick = { m.toggleDone(today, current) }) { Text("✓ " + tr("Done · undo", "تمّت · تراجع")) }
                        else Button(onClick = { m.toggleDone(today, current) }, modifier = Modifier.fillMaxWidth().height(60.dp)) {
                            Text(tr("Confirm ", "أكّد صلاة ") + pName(current), style = MaterialTheme.typography.labelLarge) }
                    }
                } else if (next != null) {
                    Ring(0f, 190.dp) {
                        Text(pName(next.first), style = MaterialTheme.typography.headlineMedium)
                        Text(fmt.format(next.second), style = MaterialTheme.typography.titleMedium)
                        Text(tr("in ", "بعد ") + remaining(Duration.between(now, next.second)), style = MaterialTheme.typography.bodySmall)
                    }
                } else Text(tr("Prayer times cannot be determined for this location and date. Try another method or location.",
                    "تعذّر تحديد المواقيت لهذا الموقع والتاريخ. جرّب طريقة حساب أو موقعًا آخر."))
                if (current != null && next != null) Text(tr("Next: ", "التالي: ") + pName(next.first) + " " + fmt.format(next.second), style = MaterialTheme.typography.bodyMedium)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Prayer.values().forEach { p ->
                val key = ReminderPlanner.completionKey(today, p)
                val sym = if (key in m.done) "✓" else if (p == current) "●" else "○"
                Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = if (p == current) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(vertical = 8.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(pName(p), style = MaterialTheme.typography.bodySmall)
                        Text(day.starts[p]?.let { fmt.format(it) } ?: "—", style = MaterialTheme.typography.titleSmall)
                        Text(sym, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
        day.sunrise?.let { sr ->
            val afterSunrise = !now.isBefore(sr) && day.starts[Prayer.DHUHR]?.let { now.isBefore(it) } == true
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Column(Modifier.padding(12.dp)) {
                    Text("☀ " + tr("Sunrise ", "الشروق ") + fmt.format(sr) + tr(" · end of Fajr time", " · انتهاء وقت الفجر"), style = MaterialTheme.typography.titleSmall)
                    if (afterSunrise) Text(tr("The sun has risen: Fajr time has ended.", "طلعت الشمس: انتهى وقت الفجر."), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(onClick = onNewAlarm, label = { Text(tr("New alarm +", "تنبيه جديد +")) })
            AssistChip(onClick = onQibla, label = { Text(tr("Qibla", "اتجاه القبلة")) })
        }
    }
}

@Composable
fun QiblaScreen(m: AppModel, onSetLocation: () -> Unit = {}) {
    LockPortrait()
    LaunchedEffect(Unit) { m.refreshLocation() }
    val loc = m.settings.location
    val bearing = remember(loc) { Qibla.bearing(loc.lat, loc.lng).toFloat() }
    val km = remember(loc) { Qibla.distanceKm(loc.lat, loc.lng) }
    val c = rememberCompass(loc.lat, loc.lng)
    Page {
        Header(tr("Qibla", "القبلة"))
        if (!m.settings.locationSet) {
            Text(tr("Set your location first: the Qibla direction depends on where you are.", "حدّد موقعك أولًا: اتجاه القبلة يعتمد على مكانك."))
            Button(onClick = onSetLocation) { Text(tr("Set location", "تحديد الموقع")) }
            return@Page
        }
        Text(tr("Angle from true north: ", "الزاوية من الشمال الحقيقي: ") + "${bearing.toInt()}°  ·  ${km.toInt()} " + tr("km", "كم") + "  ·  ${loc.name}")
        val az = c.azimuth
        if (c.available && az != null) {
            val ok = c.reliable
            val aligned = ok && CompassMath.aligned(bearing, az)
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                CompassDial(az, bearing, if (!ok) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary, 280.dp)
            }
            val d = CompassMath.diff(az, bearing)
            Text(when {
                !ok -> tr("Compass unreliable right now", "البوصلة غير موثوقة الآن")
                aligned -> tr("Aligned with the Qibla ✓", "أنت في اتجاه القبلة ✓")
                else -> tr("Turn ", "أدر الهاتف ") + "${kotlin.math.abs(d).toInt()}°" + if (d > 0) tr(" right", " لليمين") else tr(" left", " لليسار")
            }, style = MaterialTheme.typography.titleMedium)
            if (!ok) Text(tr("Move the phone in a figure 8 and keep it away from magnets, metal, cases with magnets and car mounts.",
                "حرّك الهاتف على شكل 8 وابتعد عن المغناطيس والمعادن والأغطية المغناطيسية وحوامل السيارة."), color = MaterialTheme.colorScheme.error)
            c.fieldUt?.let { Text(tr("Magnetic field: ", "المجال المغناطيسي: ") + "${it.toInt()} µT " + tr("(normal 25-65)", "(الطبيعي 25-65)"), style = MaterialTheme.typography.bodySmall) }
            Text(if (c.upright) tr("Upright mode: the rear camera direction is measured.", "الوضع القائم: يُقاس اتجاه الكاميرا الخلفية.")
            else tr("Hold the phone flat. The red tick is north.", "أمسك الهاتف أفقيًا. العلامة الحمراء هي الشمال."), style = MaterialTheme.typography.bodySmall)
        } else Text(if (c.available) tr("Waiting for the compass sensor…", "بانتظار حساس البوصلة…")
        else tr("This device has no compass sensor. Use the angle above with a physical compass or a map.", "لا يوجد حساس بوصلة في هذا الجهاز. استخدم الزاوية أعلاه مع بوصلة أو خريطة."))
        Text(tr("Accuracy depends on your phone's sensors and surroundings. Verify against a known direction when possible.",
            "تعتمد الدقة على حساسات هاتفك ومحيطك. تحقّق من اتجاه معروف إن أمكن."), style = MaterialTheme.typography.bodySmall)
    }
}

private val LIGHT = ReminderConfig(prepEnabled = false, startEnabled = true, expiryEnabled = false, finalEnabled = false)
private val BALANCED = ReminderConfig(prepEnabled = true, prepMinutes = 15, startEnabled = true, expiryEnabled = true, expiryMinutes = 10, finalEnabled = false)
private val FULL = BALANCED.copy(finalEnabled = true)

@Composable
private fun PresetCard(title: String, desc: String, selected: Boolean, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface),
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(title, style = MaterialTheme.typography.titleMedium); Text(if (selected) "✓" else "○") }
            Text(desc, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun RemindersScreen(m: AppModel, onAdvanced: () -> Unit, onBack: () -> Unit) {
    val s = m.settings
    val cur = when (s.global) { LIGHT -> 0; BALANCED -> 1; FULL -> 2; else -> -1 }
    val zone = ZoneId.of(s.location.zoneId)
    val fmt = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withZone(zone)
    val asr = remember(s.location, s.calc) { PrayerTimeEngine().day(Instant.now().atZone(zone).toLocalDate(), s.location, s.calc) }
    val cfg = s.overrides[Prayer.ASR]?.applyTo(s.global) ?: s.global
    Page {
        Header(tr("Reminders", "التذكيرات"), onBack)
        Text(tr("Pick what suits you. You can fine-tune later.", "اختر ما يناسبك. يمكنك التخصيص لاحقًا."))
        PresetCard(tr("Light", "خفيف"), tr("One notification when prayer time starts", "إشعار واحد عند دخول وقت الصلاة"), cur == 0) { m.updateSettings(s.copy(global = LIGHT)) }
        PresetCard(tr("Balanced (recommended)", "متوازن (موصى به)"), tr("15 min before, at start, and 10 min before it ends", "قبل الصلاة بـ ١٥ دقيقة، عند الدخول، وقبل الانتهاء بـ ١٠ دقائق"), cur == 1) { m.updateSettings(s.copy(global = BALANCED)) }
        PresetCard(tr("Full", "كامل"), tr("Everything above + a final reminder if you haven't confirmed", "كل ما سبق + تذكير أخير إن لم تؤكّد الصلاة"), cur == 2) { m.updateSettings(s.copy(global = FULL)) }
        if (cur == -1) Text(tr("Currently customized in the advanced settings.", "الإعدادات الحالية مخصّصة من الإعدادات المتقدمة."), style = MaterialTheme.typography.bodySmall)
        ToggleRow(tr("Track prayer completion", "تتبّع إتمام الصلاة"), s.trackingEnabled,
            tr("The Confirm button stops later reminders", "زر «أكّد» يوقف التذكيرات التالية")) { m.updateSettings(s.copy(trackingEnabled = it)) }
        val st = asr.starts[Prayer.ASR]; val en = asr.ends[Prayer.ASR]
        if (st != null) Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Column(Modifier.padding(14.dp)) {
                Text(tr("Preview: ", "معاينة: ") + pName(Prayer.ASR), style = MaterialTheme.typography.titleSmall)
                val lines = mutableListOf<String>()
                if (cfg.prepEnabled && cfg.prepMinutes > 0) lines += fmt.format(st.minusSeconds(cfg.prepMinutes * 60L)) + tr(" get ready", " تحضير")
                if (cfg.startEnabled) lines += fmt.format(st) + tr(" time starts", " دخول الوقت")
                if (en != null && cfg.expiryEnabled && cfg.expiryMinutes > 0) lines += fmt.format(en.minusSeconds(cfg.expiryMinutes * 60L)) + tr(" ending soon", " قرب الانتهاء")
                if (en != null && cfg.finalEnabled && s.trackingEnabled) lines += fmt.format(en) + tr(" final reminder", " تذكير أخير")
                Text(if (lines.isEmpty()) tr("No reminders", "لا تذكيرات") else lines.joinToString(" · "))
            }
        }
        TextButton(onClick = onAdvanced) { Text(tr("Advanced: customize each prayer ‹", "تخصيص متقدّم لكل صلاة ‹") + if (s.overrides.isNotEmpty()) " (${s.overrides.size})" else "") }
    }
}

@Composable
private fun Entry(title: String, sub: String = "", onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) { Text(title, style = MaterialTheme.typography.titleMedium); if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
fun MoreHub(m: AppModel, go: (Dest) -> Unit) {
    val ctx = LocalContext.current
    var pinSetup by remember { mutableStateOf(false) }
    Page {
        Header(tr("More", "المزيد"))
        Entry(tr("Prayer reminders", "تذكيرات الصلاة"), tr("Choose how you are reminded", "اختر طريقة التذكير")) { go(Dest.Reminders) }
        Entry(tr("Backup & share", "النسخ والمشاركة"), tr("Move settings or share alarms", "نقل إعداداتك أو مشاركة تنبيهات")) { go(Dest.Share) }
        Entry(tr("History", "السجل"), tr("Last 14 days", "آخر ١٤ يومًا")) { go(Dest.History) }
        Entry(tr("Location", "الموقع"), m.settings.location.name) { go(Dest.Location) }
        Entry(tr("Calculation method & Hijri", "طريقة الحساب والهجري"), m.settings.calc.method.name.replace('_', ' ')) { go(Dest.Calc) }
        Entry(tr("Reliability check", "فحص الموثوقية"), tr("See if reminders are really registered", "تأكد أن التذكيرات مسجّلة فعلًا")) { go(Dest.Diagnostics) }
        Entry(tr("Kids mode", "وضع الأطفال"), tr("Bright screens with stars. Protected by a parent PIN", "شاشات مرحة بالنجوم. محمي برمز الوالدين")) {
            if (m.settings.parentPinHash == null) pinSetup = true else m.setKidsMode(true) }
        Entry(tr("About & privacy", "حول والخصوصية")) { go(Dest.About) }
        ChoiceRow(tr("Language", "اللغة"), LocaleHelper.get(ctx), listOf("system", "en", "ar"),
            { when (it) { "en" -> "English"; "ar" -> "العربية"; else -> tr("System", "لغة الجهاز") } }) {
            LocaleHelper.set(ctx, it); (ctx as? android.app.Activity)?.recreate() }
    }
    if (pinSetup) PinSetupDialog(onDismiss = { pinSetup = false }) { hash -> pinSetup = false; m.setParentPin(hash); m.setKidsMode(true) }
}

fun templateAlarm(kind: Int): CustomAlarm? = when (kind) {
    0 -> CustomAlarm(ProfileCodec.newId(), tr("Fasting: Mon & Thu", "صيام الإثنين والخميس"), anchor = AnchorType.PRAYER, prayer = Prayer.FAJR, offsetMin = -45, repeat = RepeatType.WEEKLY, weekdays = setOf(1, 4))
    1 -> CustomAlarm(ProfileCodec.newId(), tr("White Days", "الأيام البيض"), anchor = AnchorType.PRAYER, prayer = Prayer.FAJR, offsetMin = -45, repeat = RepeatType.HIJRI_DAYS, hijriDays = setOf(13, 14, 15))
    2 -> CustomAlarm(ProfileCodec.newId(), tr("Suhoor", "السحور"), anchor = AnchorType.PRAYER, prayer = Prayer.FAJR, offsetMin = -60, repeat = RepeatType.HIJRI_DATE, hijriMonth = 9, hijriDays = (1..30).toSet())
    3 -> CustomAlarm(ProfileCodec.newId(), tr("Quran reading", "ورد القرآن"), anchor = AnchorType.PRAYER, prayer = Prayer.FAJR, offsetMin = 15, repeat = RepeatType.DAILY)
    else -> null
}

@Composable
fun NewAlarmTemplates(onPick: (CustomAlarm?) -> Unit, onBack: () -> Unit) {
    val names = listOf(tr("Fasting: Mon & Thu", "صيام الإثنين والخميس"), tr("White Days", "الأيام البيض"), tr("Ramadan Suhoor", "سحور رمضان"), tr("Quran reading", "ورد القرآن"))
    Page {
        Header(tr("New alarm", "تنبيه جديد"), onBack)
        Text(tr("Start with a template, then change anything.", "ابدأ بقالب ثم غيّر ما تشاء."))
        names.chunked(2).forEachIndexed { r, row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEachIndexed { c, n -> Card(onClick = { onPick(templateAlarm(r * 2 + c)) }, modifier = Modifier.weight(1f).height(84.dp)) {
                    Box(Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) { Text(n, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleSmall) } } }
            }
        }
        OutlinedButton(onClick = { onPick(null) }, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text(tr("Custom alarm", "تنبيه مخصص")) }
    }
}

@Composable
fun DiagnosticsScreen(m: AppModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    val clip = LocalClipboardManager.current
    val notif = remember(tick) { NotificationManagerCompat.from(ctx).areNotificationsEnabled() }
    val exact = remember(tick) { m.scheduler.canScheduleExact() }
    val battery = remember(tick) { ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName) }
    val status = remember(tick) { m.scheduler.status() }
    val d = remember(tick) { Diagnostics.snap(ctx) }
    val errors = remember(tick) { Diagnostics.errors(ctx) }
    val fmt = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withZone(ZoneId.of(m.settings.location.zoneId))
    fun at(ms: Long) = if (ms == 0L) "—" else fmt.format(Instant.ofEpochMilli(ms))
    fun ok(b: Boolean) = if (b) "✓ " else "✗ "
    val healthy = notif && status.first == status.second
    Page {
        Header(tr("Reliability check", "فحص الموثوقية"), onBack)
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = if (healthy) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.tertiaryContainer)) {
            Column(Modifier.padding(16.dp)) {
                Text(if (healthy) tr("Reminders are registered with the system ✓", "التذكيرات مسجّلة لدى النظام ✓") else tr("Some reminders are not registered. Tap Repair.", "بعض التذكيرات غير مسجّلة. اضغط إصلاح."), style = MaterialTheme.typography.titleMedium)
                Text(tr("Registered with the system: ", "المسجّلة فعليًا لدى النظام: ") + "${status.second} / ${status.first}")
            }
        }
        Button(onClick = { m.scheduler.reconcile(force = true); tick++ }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(tr("Repair now", "إصلاح الآن")) }
        Text(ok(notif) + tr("Notifications allowed", "الإشعارات مسموحة"))
        if (!notif) OutlinedButton(onClick = { ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)) }) { Text(tr("Open notification settings", "فتح إعدادات الإشعارات")) }
        Text(ok(exact) + tr("Exact alarms allowed", "المنبّهات الدقيقة مسموحة"))
        if (!exact && Build.VERSION.SDK_INT >= 31) OutlinedButton(onClick = { ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${ctx.packageName}"))) }) { Text(tr("Allow exact alarms", "السماح بالمنبّهات الدقيقة")) }
        Text(ok(battery) + tr("Battery restriction removed (recommended)", "مستثنى من توفير البطارية (مستحسن)"))
        if (!battery) OutlinedButton(onClick = { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }) { Text(tr("Open battery settings", "فتح إعدادات البطارية")) }
        SectionTitle(tr("Details", "تفاصيل"))
        Text(tr("Last sync: ", "آخر مزامنة: ") + at(d.syncAt) + "  (" + tr("re-registered ", "أُعيد تسجيل ") + "${d.reRegistered})", style = MaterialTheme.typography.bodySmall)
        Text(tr("Last reminder fired: ", "آخر تذكير أُطلق: ") + at(d.firedAt) + " " + d.firedKey.replace("|", " · "), style = MaterialTheme.typography.bodySmall)
        Text(tr("Location: ", "الموقع: ") + (if (m.settings.autoLocation) tr("automatic", "تلقائي") else tr("manual", "يدوي")) + " · ${m.settings.location.name}", style = MaterialTheme.typography.bodySmall)
        Text("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Build.MANUFACTURER} ${Build.MODEL}", style = MaterialTheme.typography.bodySmall)
        if (errors.isNotEmpty()) {
            SectionTitle(tr("Recent errors", "آخر الأخطاء"))
            errors.takeLast(5).forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { NotificationHelper.showTest(ctx) }) { Text(tr("Test notification", "إشعار تجريبي")) }
            OutlinedButton(onClick = {
                clip.setText(AnnotatedString("Android ${Build.VERSION.RELEASE} API ${Build.VERSION.SDK_INT} ${Build.MANUFACTURER} ${Build.MODEL}\nregistered ${status.second}/${status.first} lastSync ${at(d.syncAt)} lastFired ${at(d.firedAt)}\nnotif=$notif exact=$exact battery=$battery\n" + errors.joinToString("\n")))
            }) { Text(tr("Copy report", "نسخ التقرير")) }
        }
        Text(tr("Some brands (Xiaomi, Huawei, Oppo, Vivo, Samsung) stop background apps aggressively. Allow auto-start / unrestricted battery for this app if reminders are late.",
            "بعض الهواتف (شاومي، هواوي، أوبو، فيفو، سامسونج) توقف التطبيقات الخلفية بقوة. اسمح بالتشغيل التلقائي وعدم تقييد البطارية لهذا التطبيق إن تأخرت التذكيرات."), style = MaterialTheme.typography.bodySmall)
    }
}
