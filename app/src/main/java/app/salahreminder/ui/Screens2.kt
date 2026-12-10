package app.salahreminder.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import app.salahreminder.domain.*
import app.salahreminder.profile.ProfileCodec

private val DAYS_EN = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
private val DAYS_AR = listOf("إثنين", "ثلاثاء", "أربعاء", "خميس", "جمعة", "سبت", "أحد")
private fun dayName(i: Int) = tr(DAYS_EN[i - 1], DAYS_AR[i - 1])

@Composable
fun describe(a: CustomAlarm): String {
    val whenTxt = if (a.anchor == AnchorType.CLOCK) "%02d:%02d".format(a.hour, a.minute) else {
        val o = a.offsetMin
        when { o < 0 -> "${-o} " + tr("min before ", "د قبل ") + pName(a.prayer); o > 0 -> "$o " + tr("min after ", "د بعد ") + pName(a.prayer)
            else -> tr("At ", "عند ") + pName(a.prayer) }
    }
    val rep = when (a.repeat) {
        RepeatType.ONCE -> tr("Once on ", "مرة في ") + (a.onceDate ?: "?")
        RepeatType.DAILY -> tr("Daily", "يوميًا")
        RepeatType.WEEKLY -> a.weekdays.sorted().joinToString(", ") { dayName(it) }
        RepeatType.MONTHLY -> tr("Monthly, day ", "شهريًا، اليوم ") + a.dayOfMonth
        RepeatType.EVERY_N_DAYS -> tr("Every ", "كل ") + a.intervalDays + tr(" days", " يوم")
        RepeatType.HIJRI_DATE -> tr("Hijri ", "هجري ") + hijriMonth(a.hijriMonth) + " " + a.hijriDays.sorted().joinToString(",")
        RepeatType.HIJRI_DAYS -> tr("Every Hijri month, days ", "كل شهر هجري، الأيام ") + a.hijriDays.sorted().joinToString(",")
    }
    return "$whenTxt · $rep"
}

@Composable
fun AlarmsScreen(m: AppModel, onEdit: (String?) -> Unit, onShare: () -> Unit) {
    Page {
        Header(tr("Alarms", "التنبيهات"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onEdit(null) }) { Text(tr("New alarm", "تنبيه جديد")) }
            OutlinedButton(onClick = onShare) { Text(tr("Share / import", "مشاركة / استيراد")) }
        }
        if (m.alarms.isEmpty()) Text(tr("No custom alarms yet. Templates: fasting Monday/Thursday, White Days, Suhoor, Quran reading.",
            "لا توجد تنبيهات بعد. قوالب: صيام الإثنين والخميس، الأيام البيض، السحور، ورد القرآن."))
        m.alarms.forEach { a ->
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(a.title, style = MaterialTheme.typography.titleMedium)
                        Text(describe(a), style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = { onEdit(a.id) }) { Text(tr("Edit", "تعديل")) }
                    Switch(checked = a.enabled, onCheckedChange = { v -> m.saveAlarms(m.alarms.map { if (it.id == a.id) it.copy(enabled = v) else it }) })
                }
            }
        }
    }
}

@Composable
fun AlarmEditor(m: AppModel, id: String?, onClose: () -> Unit) {
    val existing = m.alarms.firstOrNull { it.id == id }
    var a by remember { mutableStateOf(existing ?: CustomAlarm(id = ProfileCodec.newId(), title = "")) }
    var error by remember { mutableStateOf<String?>(null) }
    var del by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val soundPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            a = a.copy(soundKey = "custom", soundUri = uri.toString())
        }
    }
    fun preset(title: String, f: (CustomAlarm) -> CustomAlarm) { a = f(a.copy(title = a.title.ifBlank { title })) }

    Page {
        Header(if (existing == null) tr("New alarm", "تنبيه جديد") else tr("Edit alarm", "تعديل التنبيه"), onClose)
        OutlinedTextField(a.title, { a = a.copy(title = it.take(100)) }, label = { Text(tr("Title", "العنوان")) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(a.message, { a = a.copy(message = it.take(500)) }, label = { Text(tr("Message (optional)", "الرسالة (اختياري)")) }, modifier = Modifier.fillMaxWidth())
        SectionTitle(tr("Quick templates", "قوالب سريعة"))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = { preset(tr("Fasting: Mon & Thu", "صيام الإثنين والخميس")) { it.copy(anchor = AnchorType.PRAYER, prayer = Prayer.FAJR, offsetMin = -45, repeat = RepeatType.WEEKLY, weekdays = setOf(1, 4)) } }) { Text(tr("Mon & Thu", "الإثنين والخميس")) }
            OutlinedButton(onClick = { preset(tr("White Days", "الأيام البيض")) { it.copy(anchor = AnchorType.PRAYER, prayer = Prayer.FAJR, offsetMin = -45, repeat = RepeatType.HIJRI_DAYS, hijriDays = setOf(13, 14, 15)) } }) { Text(tr("White Days", "الأيام البيض")) }
            OutlinedButton(onClick = { preset(tr("Suhoor", "السحور")) { it.copy(anchor = AnchorType.PRAYER, prayer = Prayer.FAJR, offsetMin = -60, repeat = RepeatType.HIJRI_DATE, hijriMonth = 9, hijriDays = (1..30).toSet()) } }) { Text(tr("Ramadan Suhoor", "سحور رمضان")) }
            OutlinedButton(onClick = { preset(tr("Quran reading", "ورد القرآن")) { it.copy(anchor = AnchorType.PRAYER, prayer = Prayer.FAJR, offsetMin = 15, repeat = RepeatType.DAILY) } }) { Text(tr("Quran daily", "ورد يومي")) }
        }
        SectionTitle(tr("When", "متى"))
        ChoiceRow(tr("Based on", "الاعتماد على"), a.anchor, AnchorType.values().toList(),
            { if (it == AnchorType.CLOCK) tr("Clock time", "وقت محدد") else tr("A prayer", "صلاة") }) { a = a.copy(anchor = it) }
        if (a.anchor == AnchorType.CLOCK) {
            StepperRow(tr("Hour", "الساعة"), a.hour, 0, 23) { a = a.copy(hour = it) }
            StepperRow(tr("Minute", "الدقيقة"), a.minute, 0, 59) { a = a.copy(minute = it) }
        } else {
            ChoiceRow(tr("Prayer", "الصلاة"), a.prayer, Prayer.values().toList(), { NotificationHelper2.name(it) }) { a = a.copy(prayer = it) }
            StepperRow(tr("Offset (− before, + after)", "الإزاحة (− قبل، + بعد)"), a.offsetMin, -180, 180, 5, " min") { a = a.copy(offsetMin = it) }
        }
        SectionTitle(tr("Repeat", "التكرار"))
        ChoiceRow(tr("Type", "النوع"), a.repeat, RepeatType.values().toList(), {
            when (it) { RepeatType.ONCE -> tr("Once", "مرة واحدة"); RepeatType.DAILY -> tr("Daily", "يوميًا"); RepeatType.WEEKLY -> tr("Weekly", "أسبوعيًا")
                RepeatType.MONTHLY -> tr("Monthly", "شهريًا"); RepeatType.EVERY_N_DAYS -> tr("Every N days", "كل عدد أيام")
                RepeatType.HIJRI_DATE -> tr("Hijri date (month + days)", "تاريخ هجري"); RepeatType.HIJRI_DAYS -> tr("Every Hijri month", "كل شهر هجري") }
        }) { a = a.copy(repeat = it) }
        when (a.repeat) {
            RepeatType.ONCE -> OutlinedTextField(a.onceDate ?: "", { a = a.copy(onceDate = it.ifBlank { null }) }, label = { Text("yyyy-MM-dd") }, modifier = Modifier.fillMaxWidth())
            RepeatType.WEEKLY -> ChipRow((1..7).toList(), a.weekdays, { dayName(it) }) { d -> a = a.copy(weekdays = if (d in a.weekdays) a.weekdays - d else a.weekdays + d) }
            RepeatType.MONTHLY -> StepperRow(tr("Day of month", "يوم الشهر"), a.dayOfMonth, 1, 31) { a = a.copy(dayOfMonth = it) }
            RepeatType.EVERY_N_DAYS -> {
                StepperRow(tr("Every (days)", "كل (أيام)"), a.intervalDays, 1, 365) { a = a.copy(intervalDays = it) }
                OutlinedTextField(a.startDate ?: "", { a = a.copy(startDate = it.ifBlank { null }) }, label = { Text(tr("Start date yyyy-MM-dd", "تاريخ البدء")) }, modifier = Modifier.fillMaxWidth())
            }
            RepeatType.HIJRI_DATE, RepeatType.HIJRI_DAYS -> {
                if (a.repeat == RepeatType.HIJRI_DATE)
                    ChoiceRow(tr("Hijri month", "الشهر الهجري"), a.hijriMonth.coerceAtLeast(1), (1..12).toList(), { hijriMonth(it) }) { a = a.copy(hijriMonth = it) }
                Text(tr("Hijri days", "الأيام الهجرية"))
                ChipRow((1..30).toList(), a.hijriDays, { "$it" }) { d -> a = a.copy(hijriDays = if (d in a.hijriDays) a.hijriDays - d else a.hijriDays + d) }
                Text(tr("Hijri dates are calculated (Umm al-Qura). Adjust the day offset in Settings if your country announces a different date.",
                    "التواريخ الهجرية حسابية (أم القرى). عدّل الإزاحة من الإعدادات إن أعلنت دولتك تاريخًا مختلفًا."), style = MaterialTheme.typography.bodySmall)
            }
            else -> {}
        }
        if (a.repeat != RepeatType.ONCE && a.repeat != RepeatType.EVERY_N_DAYS) {
            OutlinedTextField(a.startDate ?: "", { a = a.copy(startDate = it.ifBlank { null }) }, label = { Text(tr("From date (optional) yyyy-MM-dd", "من تاريخ (اختياري)")) }, modifier = Modifier.fillMaxWidth())
        }
        if (a.repeat != RepeatType.ONCE)
            OutlinedTextField(a.endDate ?: "", { a = a.copy(endDate = it.ifBlank { null }) }, label = { Text(tr("Until date (optional) yyyy-MM-dd", "حتى تاريخ (اختياري)")) }, modifier = Modifier.fillMaxWidth())
        SectionTitle(tr("Alert", "التنبيه"))
        ChoiceRow(tr("Sound", "الصوت"), a.soundKey, listOf("default", "alarm", "custom", "silent"),
            { when (it) { "default" -> tr("Notification sound", "صوت الإشعار"); "alarm" -> tr("Alarm sound", "صوت المنبّه")
                "custom" -> tr("Custom audio file", "ملف صوت مخصص"); else -> tr("Silent (notification only)", "صامت (إشعار فقط)") } }) {
            if (it == "custom") soundPicker.launch(arrayOf("audio/*")) else a = a.copy(soundKey = it, soundUri = null)
        }
        if (a.soundKey == "custom") {
            Text(if (a.soundUri.isNullOrBlank()) tr("No audio file selected.", "لم يتم اختيار ملف صوت.")
                else tr("Custom audio file selected.", "تم اختيار ملف صوت مخصص."), style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { soundPicker.launch(arrayOf("audio/*")) }) { Text(tr("Choose audio file", "اختيار ملف صوت")) }
        }
        ToggleRow(tr("Vibrate", "اهتزاز"), a.vibrate) { a = a.copy(vibrate = it) }
        ToggleRow(tr("Enabled", "مفعّل"), a.enabled) { a = a.copy(enabled = it) }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(onClick = {
            val err = ProfileCodec.validateAlarm(a)
            if (err != null) error = tr("Please check the fields: ", "تحقّق من الحقول: ") + err
            else { m.saveAlarms(if (existing == null) m.alarms + a else m.alarms.map { if (it.id == a.id) a else it }); onClose() }
        }, modifier = Modifier.fillMaxWidth()) { Text(tr("Save", "حفظ")) }
        if (existing != null) {
            OutlinedButton(onClick = { m.saveAlarms(m.alarms + a.copy(id = ProfileCodec.newId(), title = a.title + tr(" (copy)", " (نسخة)"))); onClose() }, modifier = Modifier.fillMaxWidth()) { Text(tr("Duplicate", "نسخ")) }
            OutlinedButton(onClick = { del = true }, modifier = Modifier.fillMaxWidth()) { Text(tr("Delete", "حذف")) }
        }
    }
    if (del) Confirm(tr("Delete alarm?", "حذف التنبيه؟"), a.title, tr("Delete", "حذف"),
        { m.saveAlarms(m.alarms.filter { it.id != a.id }); del = false; onClose() }, { del = false })
}

/** Composable-free prayer name lookup for lambdas that are not @Composable. */
object NotificationHelper2 {
    fun name(p: Prayer) = when (p) {
        Prayer.FAJR -> tr("Fajr", "الفجر"); Prayer.DHUHR -> tr("Dhuhr", "الظهر"); Prayer.ASR -> tr("Asr", "العصر")
        Prayer.MAGHRIB -> tr("Maghrib", "المغرب"); Prayer.ISHA -> tr("Isha", "العشاء")
    }
}
