package app.salahreminder.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import app.salahreminder.domain.CustomAlarm
import app.salahreminder.profile.*
import app.salahreminder.profile.ProfileCodec.C_ALARMS
import app.salahreminder.profile.ProfileCodec.C_CALC
import app.salahreminder.profile.ProfileCodec.C_HIJRI
import app.salahreminder.profile.ProfileCodec.C_NOTIF
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate

private fun catLabel(c: String) = when (c) {
    C_NOTIF -> tr("Notification settings", "إعدادات الإشعارات"); C_CALC -> tr("Calculation method & adjustments", "طريقة الحساب والتعديلات")
    C_HIJRI -> tr("Hijri settings", "إعدادات الهجري"); else -> tr("Custom alarms", "التنبيهات المخصصة")
}

fun readCapped(ctx: Context, uri: Uri): String? = try {
    ctx.contentResolver.openInputStream(uri)?.use { ins ->
        val out = ByteArrayOutputStream(); val buf = ByteArray(8192); var total = 0
        while (true) { val n = ins.read(buf); if (n < 0) break; total += n; if (total > ProfileCodec.MAX_BYTES) return null; out.write(buf, 0, n) }
        out.toString("UTF-8")
    }
} catch (e: Exception) { null }

private fun shareFile(ctx: Context, name: String, text: String) {
    val dir = File(ctx.cacheDir, "exports").apply { mkdirs() }
    dir.listFiles()?.forEach { it.delete() }
    val f = File(dir, name); f.writeText(text)
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
    val i = Intent(Intent.ACTION_SEND).setType("application/json").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    ctx.startActivity(Intent.createChooser(i, null))
}

@Composable
fun ShareScreen(m: AppModel, onImport: (Uri) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var cats by remember { mutableStateOf(setOf(C_NOTIF, C_CALC, C_HIJRI, C_ALARMS)) }
    var sel by remember { mutableStateOf(setOf<String>()) }
    var pending by remember { mutableStateOf<String?>(null) }
    var msg by remember { mutableStateOf<String?>(null) }
    var restore by remember { mutableStateOf(false) }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val t = pending; pending = null
        if (uri != null && t != null) msg = if (runCatching { ctx.contentResolver.openOutputStream(uri)?.use { it.write(t.toByteArray()) } }.isSuccess) tr("Saved.", "تم الحفظ.") else tr("Could not save.", "تعذّر الحفظ.")
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) onImport(uri) }
    val stamp = LocalDate.now().toString()

    Page {
        Header(tr("Backup & share", "النسخ والمشاركة"), onBack)
        Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) {
            Text(tr("Share complete settings", "مشاركة الإعدادات الكاملة"), style = MaterialTheme.typography.titleMedium)
            Text(tr("For moving to another device or restoring. The receiver reviews everything before anything changes. Your location is never included.",
                "للنقل إلى جهاز آخر أو الاستعادة. يراجع المستلم كل شيء قبل أي تغيير. موقعك لا يُضمَّن أبدًا."), style = MaterialTheme.typography.bodySmall)
            listOf(C_NOTIF, C_CALC, C_HIJRI, C_ALARMS).forEach { c ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = c in cats, onCheckedChange = { cats = if (it) cats + c else cats - c }); Text(catLabel(c))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = cats.isNotEmpty(), onClick = { shareFile(ctx, "salah-settings-$stamp.json", ProfileCodec.exportFull(m.settings, m.alarms, cats, m.versionName)) }) { Text(tr("Share", "مشاركة")) }
                OutlinedButton(enabled = cats.isNotEmpty(), onClick = { pending = ProfileCodec.exportFull(m.settings, m.alarms, cats, m.versionName); saver.launch("salah-settings-$stamp.json") }) { Text(tr("Save file", "حفظ ملف")) }
            }
        } }
        Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) {
            Text(tr("Share selected alarms", "مشاركة تنبيهات مختارة"), style = MaterialTheme.typography.titleMedium)
            Text(tr("Only the alarms you tick. The receiver's prayer settings, calculation, location and other alarms are never changed.",
                "التنبيهات المحددة فقط. لا تتغير إعدادات الصلاة أو الحساب أو الموقع أو التنبيهات الأخرى عند المستلم."), style = MaterialTheme.typography.bodySmall)
            if (m.alarms.isEmpty()) Text(tr("You have no alarms yet.", "لا توجد تنبيهات."))
            m.alarms.forEach { a ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = a.id in sel, onCheckedChange = { sel = if (it) sel + a.id else sel - a.id })
                    Column { Text(a.title); Text(describe(a), style = MaterialTheme.typography.bodySmall) }
                }
            }
            val chosen: List<CustomAlarm> = m.alarms.filter { it.id in sel }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = chosen.isNotEmpty(), onClick = { shareFile(ctx, "salah-alarms-$stamp.json", ProfileCodec.exportAlarms(chosen, m.versionName)) }) { Text(tr("Share", "مشاركة")) }
                OutlinedButton(enabled = chosen.isNotEmpty(), onClick = { pending = ProfileCodec.exportAlarms(chosen, m.versionName); saver.launch("salah-alarms-$stamp.json") }) { Text(tr("Save file", "حفظ ملف")) }
            }
            Text(tr("Sounds are not included: the receiver uses the matching built-in sound option.", "الأصوات غير مضمّنة: يستخدم المستلم خيار الصوت المطابق المدمج."), style = MaterialTheme.typography.bodySmall)
        } }
        Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) {
            Text(tr("Import a file", "استيراد ملف"), style = MaterialTheme.typography.titleMedium)
            Text(tr("You will see a full review first. Nothing changes until you confirm.", "ستظهر مراجعة كاملة أولًا ولا يتغير شيء قبل تأكيدك."), style = MaterialTheme.typography.bodySmall)
            Button(onClick = { picker.launch(arrayOf("application/json", "application/octet-stream", "text/plain", "*/*")) }) { Text(tr("Choose file", "اختيار ملف")) }
            val last = m.backups.list().firstOrNull()
            if (last != null) {
                Text(tr("Latest backup: ", "آخر نسخة احتياطية: ") + last.createdAt.take(16).replace('T', ' ') + " (" + last.reason + ")", style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { restore = true }) { Text(tr("Restore previous settings", "استعادة الإعدادات السابقة")) }
            }
        } }
        msg?.let { Text(it) }
    }
    if (restore) Confirm(tr("Restore previous settings?", "استعادة الإعدادات السابقة؟"),
        tr("Current settings and alarms will be replaced by the latest backup.", "ستُستبدل الإعدادات والتنبيهات الحالية بآخر نسخة احتياطية."), tr("Restore", "استعادة"),
        { restore = false; msg = if (m.undoLast()) tr("Restored.", "تمت الاستعادة.") else tr("No backup.", "لا توجد نسخة.") }, { restore = false })
}

@Composable
fun ImportScreen(m: AppModel, uri: Uri, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var loaded by remember(uri) { mutableStateOf(false) }
    var env by remember(uri) { mutableStateOf<Envelope?>(null) }
    var err by remember(uri) { mutableStateOf<String?>(null) }
    LaunchedEffect(uri) {
        val text = withContext(Dispatchers.IO) { readCapped(ctx, uri) }
        if (text == null) err = "File too large or unreadable." else { val (e, r) = ProfileCodec.parse(text); env = e; err = r }
        loaded = true
    }
    Page {
        Header(tr("Review before importing", "مراجعة قبل الاستيراد"), onClose)
        val e = env
        when {
            !loaded -> Text(tr("Reading file…", "جارٍ قراءة الملف…"))
            e == null -> { Text((err ?: "Invalid file.") + " " + tr("Nothing was changed.", "لم يتغير شيء."), color = MaterialTheme.colorScheme.error); Button(onClick = onClose) { Text(tr("Close", "إغلاق")) } }
            else -> ReviewBody(m, e, onClose)
        }
    }
}

@Composable
private fun ColumnScope.ReviewBody(m: AppModel, env: Envelope, onClose: () -> Unit) {
    val isFull = env.kind == ProfileCodec.KIND_FULL
    val full = env.full
    val alarms: List<CustomAlarm> = if (isFull) full?.alarms ?: emptyList() else env.alarmCollection?.alarms ?: emptyList()
    val diff = if (isFull && full != null) ProfileCodec.diff(m.settings, m.alarms, full) else emptyList()
    val present = diff.filter { it.present }.map { it.category }.toSet()
    var replaceMode by remember { mutableStateOf(false) }
    var cats by remember { mutableStateOf(setOf(C_ALARMS).intersect(present)) }
    var sel by remember { mutableStateOf(alarms.map { it.id }.toSet()) }
    var dup by remember { mutableStateOf(mapOf<String, DupChoice>()) }
    var ack by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Boolean?>(null) }
    val mode = if (isFull && replaceMode) AlarmMode.REPLACE_ALL else AlarmMode.MERGE
    val alarmsActive = !isFull || C_ALARMS in cats

    Text(if (isFull) tr("Complete settings profile", "ملف إعدادات كامل") else tr("Alarm collection", "مجموعة تنبيهات") + " (${alarms.size})", style = MaterialTheme.typography.titleMedium)
    Text(tr("Created ", "أُنشئ ") + env.createdAt.take(10) + " · v" + env.appVersion, style = MaterialTheme.typography.bodySmall)

    if (isFull) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!replaceMode) Button(onClick = {}) { Text(tr("Merge (safe)", "دمج (آمن)")) } else OutlinedButton(onClick = { replaceMode = false; cats = setOf(C_ALARMS).intersect(present) }) { Text(tr("Merge (safe)", "دمج (آمن)")) }
            if (replaceMode) Button(onClick = {}) { Text(tr("Replace", "استبدال")) } else OutlinedButton(onClick = { replaceMode = true; cats = present }) { Text(tr("Replace", "استبدال")) }
        }
        Text(if (replaceMode) tr("Replace: ticked categories overwrite your current ones.", "استبدال: الفئات المحددة تحل محل الحالية.")
        else tr("Merge: only alarms are added. Your settings stay as they are unless you tick a category.", "دمج: تُضاف التنبيهات فقط وتبقى إعداداتك ما لم تحدد فئة."), style = MaterialTheme.typography.bodySmall)
        diff.forEach { d ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(enabled = d.present, checked = d.category in cats, onCheckedChange = { cats = if (it) cats + d.category else cats - d.category })
                Column {
                    Text(catLabel(d.category))
                    Text(if (!d.present) tr("Not included in file: unchanged", "غير موجود في الملف: دون تغيير") else if (d.changed) tr("Will change", "سيتغير") else tr("No change", "دون تغيير"), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Text(tr("Location, permissions and language: not included, unchanged.", "الموقع والأذونات واللغة: غير مضمّنة ودون تغيير."), style = MaterialTheme.typography.bodySmall)
    } else {
        Text(tr("Only the selected alarms will be added. Your prayer settings, calculation, location and existing alarms stay unchanged.",
            "ستُضاف التنبيهات المحددة فقط. إعدادات الصلاة والحساب والموقع وتنبيهاتك الحالية دون تغيير."), style = MaterialTheme.typography.bodySmall)
    }

    var added = 0; var replaced = 0; var removed = 0
    if (alarmsActive) {
        SectionTitle(tr("Alarms in file", "التنبيهات في الملف"))
        alarms.forEach { a ->
            val d = ProfileCodec.duplicateOf(m.alarms, a)
            val choice = dup[a.id] ?: DupChoice.SKIP
            val chosen = a.id in sel
            if (chosen) {
                if (mode == AlarmMode.REPLACE_ALL) added++
                else if (d == null || choice == DupChoice.KEEP_BOTH) added++ else if (choice == DupChoice.REPLACE) replaced++
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = chosen, onCheckedChange = { sel = if (it) sel + a.id else sel - a.id })
                Column(Modifier.weight(1f)) {
                    Text(a.title); Text(describe(a), style = MaterialTheme.typography.bodySmall)
                    if (a.message.isNotBlank()) Text(a.message, style = MaterialTheme.typography.bodySmall)
                    if (d != null && mode == AlarmMode.MERGE) Text(tr("Possible duplicate of: ", "مكرّر محتمل لـ: ") + d.title, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                if (d != null && mode == AlarmMode.MERGE) TextButton(onClick = { dup = dup + (a.id to DupChoice.values()[(choice.ordinal + 1) % 3]) }) {
                    Text(when (choice) { DupChoice.SKIP -> tr("Skip", "تخطّي"); DupChoice.KEEP_BOTH -> tr("Keep both", "إبقاء الاثنين"); DupChoice.REPLACE -> tr("Replace", "استبدال") })
                }
            }
        }
        if (mode == AlarmMode.REPLACE_ALL) removed = m.alarms.size
        Text(tr("Alarms: $added to add, $replaced to replace, $removed existing to remove.", "التنبيهات: $added ستُضاف، $replaced ستُستبدل، $removed حالية ستُحذف."), style = MaterialTheme.typography.titleSmall)
    }
    val changedCats = diff.filter { it.category in cats && it.changed && it.category != C_ALARMS }
    val destructive = changedCats.isNotEmpty() || removed > 0 || replaced > 0
    if (destructive) {
        Text(tr("Warning: this changes or removes existing settings/alarms. A backup is made first and you can undo.", "تحذير: سيغيّر أو يحذف إعدادات/تنبيهات حالية. تُؤخذ نسخة احتياطية أولًا ويمكنك التراجع."), color = MaterialTheme.colorScheme.error)
        Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = ack, onCheckedChange = { ack = it }); Text(tr("I understand and accept these changes", "أفهم وأوافق على هذه التغييرات")) }
    }
    val nothing = (isFull && cats.isEmpty()) || (!isFull && sel.isEmpty()) || (isFull && alarmsActive && cats == setOf(C_ALARMS) && sel.isEmpty())
    if (result == null) {
        Button(enabled = !nothing && (!destructive || ack), modifier = Modifier.fillMaxWidth(), onClick = {
            result = if (isFull && full != null) {
                val (s2, a2) = ProfileCodec.applyFull(m.settings, m.alarms, full, cats, mode, sel, dup)
                m.commit("import-profile", s2, a2)
            } else m.commit("import-alarms", m.settings, ProfileCodec.mergeAlarms(m.alarms, alarms, sel, dup))
        }) { Text(tr("Apply import", "تطبيق الاستيراد")) }
        OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text(tr("Cancel: change nothing", "إلغاء: دون أي تغيير")) }
    } else {
        Text(if (result == true) tr("Import applied. Reminders were rescheduled.", "تم الاستيراد وأُعيدت جدولة التذكيرات.") else tr("Import failed. Your previous settings were kept.", "فشل الاستيراد وبقيت إعداداتك السابقة."))
        if (result == true) OutlinedButton(onClick = { m.undoLast(); onClose() }) { Text(tr("Undo import", "تراجع عن الاستيراد")) }
        Button(onClick = onClose) { Text(tr("Done", "تم")) }
    }
}
