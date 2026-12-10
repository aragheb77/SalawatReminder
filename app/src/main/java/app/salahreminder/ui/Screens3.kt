package app.salahreminder.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import app.salahreminder.data.Cities
import app.salahreminder.data.LocationHelper
import app.salahreminder.domain.*
import app.salahreminder.scheduler.NotificationHelper
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun SettingsHome(m: AppModel, go: (Route) -> Unit) {
    Page {
        Header(tr("Settings", "الإعدادات"))
        SectionTitle(tr("Language", "اللغة"))
        ChoiceRow(tr("App language", "لغة التطبيق"), m.settings.language, AppLanguage.values().toList(), {
            when (it) { AppLanguage.SYSTEM -> tr("System language", "لغة الجهاز"); AppLanguage.ARABIC -> "العربية"; AppLanguage.ENGLISH -> "English" }
        }) { m.updateLanguage(it) }
        listOf(
            tr("Prayer notifications", "إشعارات الصلاة") to Route.Notifications,
            tr("Calculation method & Hijri", "طريقة الحساب والهجري") to Route.Calc,
            tr("Location", "الموقع") to Route.LocationR,
            tr("Backup & share", "النسخ والمشاركة") to Route.Share,
            tr("Reliability check", "فحص موثوقية الإشعارات") to Route.Health,
            tr("About & privacy", "حول والخصوصية") to Route.About,
        ).forEach { (t, r) -> OutlinedButton(onClick = { go(r) }, modifier = Modifier.fillMaxWidth()) { Text(t) } }
    }
}

@Composable
private fun CfgFields(c: ReminderConfig, trackingOn: Boolean, onChange: (ReminderConfig) -> Unit) {
    ToggleRow(tr("Preparation reminder", "تذكير تحضيري"), c.prepEnabled) { onChange(c.copy(prepEnabled = it)) }
    if (c.prepEnabled) StepperRow(tr("Minutes before prayer", "دقائق قبل الصلاة"), c.prepMinutes, 5, 120, 5) { onChange(c.copy(prepMinutes = it)) }
    ToggleRow(tr("Notify when prayer time starts", "إشعار عند دخول الوقت"), c.startEnabled) { onChange(c.copy(startEnabled = it)) }
    ToggleRow(tr("Reminder before time ends", "تذكير قبل انتهاء الوقت"), c.expiryEnabled) { onChange(c.copy(expiryEnabled = it)) }
    if (c.expiryEnabled) StepperRow(tr("Minutes before end", "دقائق قبل النهاية"), c.expiryMinutes, 5, 120, 5) { onChange(c.copy(expiryMinutes = it)) }
    ToggleRow(tr("Final reminder if not confirmed", "تذكير أخير إن لم تؤكّد"), c.finalEnabled && trackingOn,
        if (!trackingOn) tr("Needs completion tracking", "يتطلب تتبع الصلاة") else null) { onChange(c.copy(finalEnabled = it)) }
}

@Composable
private fun SoundSettingRow(label: String, value: NotificationSound, onChange: (NotificationSound) -> Unit, onPickFile: () -> Unit) {
    ChoiceRow(label, value.mode, SoundMode.values().toList(), {
        when (it) {
            SoundMode.DEFAULT -> tr("Default notification sound", "صوت الإشعار الافتراضي")
            SoundMode.ALARM -> tr("Alarm tone", "نغمة المنبّه")
            SoundMode.CUSTOM -> tr("Choose audio file", "اختيار ملف صوت")
            SoundMode.SILENT -> tr("Silent (notification only)", "صامت (إشعار فقط)")
        }
    }) { mode -> if (mode == SoundMode.CUSTOM) onPickFile() else onChange(NotificationSound(mode)) }
    if (value.mode == SoundMode.CUSTOM) {
        Text(if (value.uri.isNullOrBlank()) tr("No audio file selected.", "لم يتم اختيار ملف صوت.")
            else tr("Custom audio file selected.", "تم اختيار ملف صوت مخصص."), style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = onPickFile) { Text(tr("Choose audio file", "اختيار ملف صوت")) }
    }
}

@Composable
fun NotificationsScreen(m: AppModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val s = m.settings
    var confirm by remember { mutableStateOf(false) }
    var pickingGlobal by remember { mutableStateOf(false) }
    var pickingPrayer by remember { mutableStateOf<Prayer?>(null) }
    val soundPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val selected = NotificationSound(SoundMode.CUSTOM, uri.toString())
            if (pickingGlobal) m.updateSettings(m.settings.copy(globalSound = selected))
            else pickingPrayer?.let { p -> m.updateSettings(m.settings.copy(prayerSounds = m.settings.prayerSounds + (p to selected))) }
        }
        pickingGlobal = false
        pickingPrayer = null
    }
    fun pickGlobalSound() { pickingGlobal = true; pickingPrayer = null; soundPicker.launch(arrayOf("audio/*")) }
    fun pickPrayerSound(p: Prayer) { pickingGlobal = false; pickingPrayer = p; soundPicker.launch(arrayOf("audio/*")) }
    Page {
        Header(tr("Prayer notifications", "إشعارات الصلاة"), onBack)
        ToggleRow(tr("Track prayer completion", "تتبّع إتمام الصلاة"), s.trackingEnabled,
            tr("Optional. Off hides confirm buttons and final reminders.", "اختياري. عند الإيقاف تختفي أزرار التأكيد والتذكير الأخير.")) { m.updateSettings(s.copy(trackingEnabled = it)) }
        SectionTitle(tr("Global defaults (all prayers)", "الإعدادات العامة (لكل الصلوات)"))
        CfgFields(s.global, s.trackingEnabled) { m.updateSettings(s.copy(global = it)) }
        SoundSettingRow(tr("Global notification sound", "صوت الإشعارات العام"), s.globalSound,
            { m.updateSettings(s.copy(globalSound = it)) }, { pickGlobalSound() })
        OutlinedButton(onClick = { confirm = true }) { Text(tr("Apply global to all prayers", "تطبيق العامة على كل الصلوات")) }
        SectionTitle(tr("Per prayer (overrides)", "لكل صلاة (تخصيص)"))
        Text(tr("Changing a global value never touches a prayer's own customized fields.", "تغيير القيمة العامة لا يمسّ الحقول المخصّصة لكل صلاة."), style = MaterialTheme.typography.bodySmall)
        Prayer.values().forEach { p ->
            val ov = s.overrides[p] ?: ReminderOverride()
            val custom = ov != ReminderOverride()
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(pName(p), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text(if (custom) tr("Customized", "مخصّص") else tr("Uses global", "يتبع العامة"), style = MaterialTheme.typography.bodySmall)
                        if (custom) TextButton(onClick = { m.updateSettings(s.copy(overrides = s.overrides - p)) }) { Text(tr("Reset", "إعادة")) }
                    }
                    ToggleRow(tr("Use global sound", "استخدام الصوت العام"), p !in s.prayerSounds) {
                        m.updateSettings(if (it) s.copy(prayerSounds = s.prayerSounds - p)
                            else s.copy(prayerSounds = s.prayerSounds + (p to NotificationSound())))
                    }
                    if (p in s.prayerSounds) SoundSettingRow(tr("Prayer sound", "صوت الصلاة"), s.prayerSounds[p] ?: s.globalSound,
                        { m.updateSettings(s.copy(prayerSounds = s.prayerSounds + (p to it))) }, { pickPrayerSound(p) })
                    CfgFields(ov.applyTo(s.global), s.trackingEnabled) { nc ->
                        val g = s.global
                        val o = ReminderOverride(
                            prepEnabled = nc.prepEnabled.takeIf { it != g.prepEnabled }, prepMinutes = nc.prepMinutes.takeIf { it != g.prepMinutes },
                            startEnabled = nc.startEnabled.takeIf { it != g.startEnabled },
                            expiryEnabled = nc.expiryEnabled.takeIf { it != g.expiryEnabled }, expiryMinutes = nc.expiryMinutes.takeIf { it != g.expiryMinutes },
                            finalEnabled = nc.finalEnabled.takeIf { it != g.finalEnabled })
                        m.updateSettings(s.copy(overrides = if (o == ReminderOverride()) s.overrides - p else s.overrides + (p to o)))
                    }
                }
            }
        }
    }
    if (confirm) Confirm(tr("Apply global to all?", "تطبيق العامة على الكل؟"),
        tr("All per-prayer customizations will be removed.", "ستُحذف كل التخصيصات الخاصة بكل صلاة."), tr("Apply", "تطبيق"),
        { m.updateSettings(s.copy(overrides = emptyMap())); confirm = false }, { confirm = false })
}

@Composable
fun CalcScreen(m: AppModel, onBack: () -> Unit) {
    val s = m.settings; val c = s.calc
    Page {
        Header(tr("Calculation & Hijri", "الحساب والهجري"), onBack)
        Text(tr("Calculation methods are conventions used by different authorities; none is universally correct. Choose the one followed in your country or community.",
            "طرق الحساب اصطلاحات تتبعها جهات مختلفة ولا توجد طريقة صحيحة للجميع. اختر ما تتبعه بلدك أو مجتمعك."), style = MaterialTheme.typography.bodySmall)
        ChoiceRow(tr("Method", "الطريقة"), c.method, CalcMethod.values().toList(), { it.name.replace('_', ' ') }) { m.updateSettings(s.copy(calc = c.copy(method = it))) }
        ChoiceRow(tr("Asr", "العصر"), c.madhab, Madhab.values().toList(), { if (it == Madhab.STANDARD) tr("Majority (shadow ×1)", "الجمهور (ظل ×1)") else tr("Hanafi (shadow ×2)", "الحنفي (ظل ×2)") }) { m.updateSettings(s.copy(calc = c.copy(madhab = it))) }
        ChoiceRow(tr("Isha ends at", "نهاية العشاء"), c.ishaEnd, IshaEnd.values().toList(), {
            when (it) { IshaEnd.ISLAMIC_MIDNIGHT -> tr("Midnight (sunset–sunrise)", "منتصف الليل (غروب–شروق)")
                IshaEnd.MIDPOINT_TO_FAJR -> tr("Midnight (sunset–Fajr)", "منتصف الليل (غروب–فجر)"); IshaEnd.FAJR -> tr("Fajr", "الفجر") } }) { m.updateSettings(s.copy(calc = c.copy(ishaEnd = it))) }
        Text(tr("End-of-time rules differ between schools. Fajr ends at sunrise, Dhuhr at Asr, Asr at sunset, Maghrib at Isha.", "تختلف قواعد نهاية الوقت بين المذاهب. الفجر ينتهي بالشروق، الظهر بالعصر، العصر بالغروب، المغرب بالعشاء."), style = MaterialTheme.typography.bodySmall)
        SectionTitle(tr("Manual adjustment (minutes)", "تعديل يدوي (دقائق)"))
        Prayer.values().forEach { p ->
            StepperRow(pName(p), c.offsetsMin[p] ?: 0, -30, 30, 1, " min") { v -> m.updateSettings(s.copy(calc = c.copy(offsetsMin = if (v == 0) c.offsetsMin - p else c.offsetsMin + (p to v)))) }
        }
        SectionTitle(tr("Hijri calendar", "التقويم الهجري"))
        StepperRow(tr("Day offset", "إزاحة اليوم"), s.hijriOffsetDays, -2, 2, 1, "") { m.updateSettings(s.copy(hijriOffsetDays = it)) }
        ChoiceRow(tr("Hijri day starts at", "يبدأ اليوم الهجري عند"), s.hijriBoundary, DayBoundary.values().toList(),
            { if (it == DayBoundary.MIDNIGHT) tr("Midnight", "منتصف الليل") else tr("Maghrib", "المغرب") }) { m.updateSettings(s.copy(hijriBoundary = it)) }
        Text(tr("Dates are calculated (Umm al-Qura). Religious dates announced by local authorities after moon sighting may differ by a day: use the offset.", "التواريخ حسابية (أم القرى). قد تختلف الإعلانات المحلية بعد رؤية الهلال بيوم: استخدم الإزاحة."), style = MaterialTheme.typography.bodySmall)
        Text(tr("Time zone is taken from your location and device. Highest-latitude locations may have no Fajr/Isha in summer; such times show as unavailable.", "المنطقة الزمنية من موقعك وجهازك. قد لا يتوفر الفجر/العشاء صيفًا في خطوط العرض العالية وتظهر غير متاحة."), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun LocationScreen(m: AppModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var q by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    fun detect() = LocationHelper.detectOnce(ctx, tr("My location", "موقعي")) { l ->
        if (l != null) { m.updateSettings(m.settings.copy(location = l, locationSet = true)); msg = tr("Location updated.", "تم تحديث الموقع.") }
        else msg = tr("Could not get your location. Pick a city instead.", "تعذّر تحديد موقعك. اختر مدينة.")
    }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) detect() else msg = tr("Permission denied. Pick a city instead.", "تم رفض الإذن. اختر مدينة.")
    }
    Page {
        Header(tr("Location", "الموقع"), onBack)
        val l = m.settings.location
        Text(tr("Current: ", "الحالي: ") + "${l.name} (${"%.2f".format(l.lat)}, ${"%.2f".format(l.lng)}) · ${l.zoneId}")
        Button(onClick = { if (LocationHelper.hasPermission(ctx)) detect() else perm.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }) { Text(tr("Detect once (approximate)", "تحديد مرة واحدة (تقريبي)")) }
        Text(tr("Used only when you tap. Never tracked or sent anywhere. Time zone is assumed to be your device's.", "يُستخدم عند الضغط فقط ولا يُتتبع ولا يُرسل. يُفترض أن المنطقة الزمنية هي منطقة جهازك."), style = MaterialTheme.typography.bodySmall)
        msg?.let { Text(it) }
        OutlinedTextField(q, { q = it }, label = { Text(tr("Search city", "ابحث عن مدينة")) }, modifier = Modifier.fillMaxWidth())
        Cities.all.filter { q.isBlank() || it.en.contains(q, true) || it.ar.contains(q) }.take(25).forEach { c ->
            TextButton(onClick = { m.updateSettings(m.settings.copy(location = c.toLocation(m.isArabic), locationSet = true)); msg = tr("Location updated.", "تم تحديث الموقع.") }) {
                Text(if (m.isArabic) c.ar else c.en)
            }
        }
    }
}

@Composable
fun HealthScreen(m: AppModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    val notif = remember(tick) { NotificationManagerCompat.from(ctx).areNotificationsEnabled() }
    val exact = remember(tick) { m.scheduler.canScheduleExact() }
    val battery = remember(tick) { ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName) }
    val upcoming = remember(tick) { m.scheduler.intended().entries.sortedBy { it.value }.take(3) }
    val fmt = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withZone(ZoneId.of(m.settings.location.zoneId))
    fun ok(b: Boolean) = if (b) "✓ " else "✗ "
    Page {
        Header(tr("Reliability check", "فحص الموثوقية"), onBack)
        Text(ok(notif) + tr("Notifications allowed", "الإشعارات مسموحة"))
        if (!notif) Button(onClick = { ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)) }) { Text(tr("Open notification settings", "فتح إعدادات الإشعارات")) }
        Text(ok(exact) + tr("Exact alarms allowed", "المنبّهات الدقيقة مسموحة"))
        if (!exact && Build.VERSION.SDK_INT >= 31) Button(onClick = { ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${ctx.packageName}"))) }) { Text(tr("Allow exact alarms", "السماح بالمنبّهات الدقيقة")) }
        Text(ok(battery) + tr("Battery optimization exempt (recommended)", "مستثنى من توفير البطارية (مستحسن)"))
        if (!battery) OutlinedButton(onClick = { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }) { Text(tr("Open battery optimization list", "فتح قائمة تحسين البطارية")) }
        SectionTitle(tr("Next scheduled", "القادم المجدول"))
        if (upcoming.isEmpty()) Text(tr("Nothing scheduled in the next 48 hours.", "لا شيء مجدول خلال 48 ساعة."))
        upcoming.forEach { Text(it.key.replace("|", " · ") + "  →  " + fmt.format(it.value), style = MaterialTheme.typography.bodySmall) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { NotificationHelper.showTest(ctx) }) { Text(tr("Test notification", "إشعار تجريبي")) }
            OutlinedButton(onClick = { m.scheduler.reconcile(); tick++ }) { Text(tr("Refresh", "تحديث")) }
        }
        Text(tr("Some phone brands (Xiaomi, Huawei, Oppo, Vivo, Samsung) stop background apps aggressively. If reminders are late, allow auto-start / unrestricted battery for this app in system settings. Delivery to the exact second cannot be guaranteed on every device.",
            "بعض الهواتف (شاومي، هواوي، أوبو، فيفو، سامسونج) توقف التطبيقات الخلفية بقوة. إن تأخرت التذكيرات فاسمح بالتشغيل التلقائي وعدم تقييد البطارية لهذا التطبيق. لا يمكن ضمان الدقة للثانية على كل جهاز."), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun AboutScreen(m: AppModel, onBack: () -> Unit) {
    Page {
        Header(tr("About & privacy", "حول والخصوصية"), onBack)
        Text(tr("Version ", "الإصدار ") + m.versionName)
        Text(tr("Privacy: no account, no ads, no analytics, no network use. Settings, alarms and prayer history stay on your device. Location is used only when you tap Detect, and is never shared or exported.",
            "الخصوصية: بلا حساب ولا إعلانات ولا تحليلات ولا اتصال بالشبكة. الإعدادات والتنبيهات وسجل الصلاة تبقى على جهازك. الموقع يُستخدم عند الضغط على تحديد فقط ولا يُشارك ولا يُصدَّر."))
        Text(tr("Disclaimer: prayer times, end-of-time references, Hijri dates and Qibla are calculated aids. They follow selectable conventions and may differ from your local authority. Please verify with your local mosque or religious authority.",
            "تنبيه: المواقيت ونهايات الأوقات والتواريخ الهجرية والقبلة وسائل حسابية تتبع اصطلاحات قابلة للاختيار وقد تختلف عن جهتك المحلية. يرجى التحقق من مسجدك أو جهتك الدينية."))
    }
}
