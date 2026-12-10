package app.salahreminder.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.salahreminder.domain.AppLanguage
import app.salahreminder.domain.Prayer
import app.salahreminder.scheduler.NotificationHelper
import java.util.Locale

/** App-local language preference. SYSTEM follows the device language; ARABIC/ENGLISH are independent. */
object LanguageState {
    var current: AppLanguage = AppLanguage.SYSTEM
    fun isArabic(): Boolean = when (current) {
        AppLanguage.ARABIC -> true
        AppLanguage.ENGLISH -> false
        AppLanguage.SYSTEM -> Locale.getDefault().language == "ar"
    }
}

/** Bilingual helper used by the existing Compose screens. */
fun tr(en: String, ar: String) = if (LanguageState.isArabic()) ar else en

val HIJRI_MONTHS_EN = listOf("Muharram", "Safar", "Rabi' al-awwal", "Rabi' al-thani", "Jumada al-awwal", "Jumada al-thani",
    "Rajab", "Sha'ban", "Ramadan", "Shawwal", "Dhu al-Qi'dah", "Dhu al-Hijjah")
val HIJRI_MONTHS_AR = listOf("محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
    "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة")
fun hijriMonth(m: Int) = tr(HIJRI_MONTHS_EN, HIJRI_MONTHS_AR).getOrElse(m - 1) { "?" }
private fun tr(en: List<String>, ar: List<String>) = if (LanguageState.isArabic()) ar else en

@Composable fun pName(p: Prayer) = NotificationHelper.prayerName(LocalContext.current, p)

@Composable
fun Page(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
}

@Composable
fun Header(title: String, onBack: (() -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) TextButton(onClick = onBack) { Text(tr("Back", "رجوع")) }
        Text(title, style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable fun SectionTitle(t: String) = Text(t, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp, bottom = 2.dp))

@Composable
fun ToggleRow(label: String, checked: Boolean, sub: String? = null, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(label); if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall) }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun StepperRow(label: String, value: Int, min: Int, max: Int, step: Int = 1, unit: String = "", onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        OutlinedButton(onClick = { onChange((value - step).coerceAtLeast(min)) }) { Text("−") }
        Text("$value$unit", Modifier.padding(horizontal = 10.dp))
        OutlinedButton(onClick = { onChange((value + step).coerceAtMost(max)) }) { Text("+") }
    }
}

@Composable
fun <T> ChoiceRow(label: String, value: T, options: List<T>, name: (T) -> String, onChange: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Box {
            OutlinedButton(onClick = { open = true }) { Text(name(value)) }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEach { o -> DropdownMenuItem(text = { Text(name(o)) }, onClick = { open = false; onChange(o) }) }
            }
        }
    }
}

@Composable
fun ChipRow(items: List<Int>, selected: Set<Int>, label: (Int) -> String, onToggle: (Int) -> Unit) {
    items.chunked(8).forEach { row ->
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            row.forEach { i -> FilterChip(selected = i in selected, onClick = { onToggle(i) }, label = { Text(label(i)) }) }
        }
    }
}

@Composable
fun Confirm(title: String, text: String, ok: String, onOk: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(onDismissRequest = onCancel, title = { Text(title) }, text = { Text(text) },
        confirmButton = { TextButton(onClick = onOk) { Text(ok) } },
        dismissButton = { TextButton(onClick = onCancel) { Text(tr("Cancel", "إلغاء")) } })
}
