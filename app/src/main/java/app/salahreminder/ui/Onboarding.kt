package app.salahreminder.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import app.salahreminder.LocaleHelper
import app.salahreminder.data.Pin
import kotlinx.coroutines.delay

/**
 * First run: language, then a neutral age question that only selects the interface (under 13 = Kids mode).
 * The age itself is NOT stored: only the resulting mode. Kids mode requires a parent PIN. This is self-declared
 * and is a convenience, not child-safety enforcement.
 */
@Composable
fun Onboarding(m: AppModel, onFinished: () -> Unit) {
    val ctx = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    var age by rememberSaveable { mutableIntStateOf(18) }
    var kids by rememberSaveable { mutableStateOf(false) }
    var pinHash by rememberSaveable { mutableStateOf<String?>(null) }
    var pin1 by rememberSaveable { mutableStateOf("") }
    var pin2 by rememberSaveable { mutableStateOf("") }

    fun finish() { m.finishOnboarding(kids, pinHash); onFinished() }
    LaunchedEffect(m.settings.locationSet, step) { if (step == 3 && m.settings.locationSet) finish() }

    when (step) {
        0 -> Page {
            Header(tr("Welcome", "مرحبًا"))
            Text(tr("Prayer times, reminders and Qibla. No account, no ads, no tracking.", "مواقيت الصلاة وتذكيرات والقبلة. بلا حساب ولا إعلانات ولا تتبع."))
            ChoiceRow(tr("Language", "اللغة"), LocaleHelper.get(ctx), listOf("system", "en", "ar"),
                { when (it) { "en" -> "English"; "ar" -> "العربية"; else -> tr("System", "لغة الجهاز") } }) {
                LocaleHelper.set(ctx, it); (ctx as? android.app.Activity)?.recreate() }
            Button(onClick = { step = 1 }, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text(tr("Next", "التالي")) }
        }
        1 -> Page {
            Header(tr("Who will use the app?", "من سيستخدم التطبيق؟"))
            Text(tr("We will set up the screen that fits.", "سنجهّز الواجهة المناسبة."))
            StepperRow(tr("Age", "العمر"), age, 3, 99) { age = it }
            Button(onClick = { kids = age < 13; step = if (kids) 2 else 3 }, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text(tr("Next", "التالي")) }
            TextButton(onClick = { step = 0 }) { Text(tr("Back", "رجوع")) }
        }
        2 -> Page {
            Header(tr("Parent step", "خطوة الوالدين"))
            Text(tr("Please ask a parent to finish this step. Create a 4-digit PIN. It is needed to leave Kids mode or open settings.",
                "يرجى أن يُكمل أحد الوالدين هذه الخطوة. أنشئ رمزًا من 4 أرقام. يلزم للخروج من وضع الأطفال أو فتح الإعدادات."))
            OutlinedTextField(pin1, { pin1 = it.filter(Char::isDigit).take(4) }, label = { Text(tr("PIN", "الرمز")) }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(pin2, { pin2 = it.filter(Char::isDigit).take(4) }, label = { Text(tr("Repeat PIN", "أعد الرمز")) }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), modifier = Modifier.fillMaxWidth())
            Text(tr("If you forget the PIN, clear the app's data in Android settings (this resets everything).", "إن نسيت الرمز فامسح بيانات التطبيق من إعدادات أندرويد (يعيد كل شيء للبداية)."), style = MaterialTheme.typography.bodySmall)
            Button(enabled = Pin.valid(pin1) && pin1 == pin2, onClick = { pinHash = Pin.create(pin1); pin1 = ""; pin2 = ""; step = 3 },
                modifier = Modifier.fillMaxWidth().height(56.dp)) { Text(tr("Save PIN", "حفظ الرمز")) }
            TextButton(onClick = { step = 1 }) { Text(tr("Back", "رجوع")) }
        }
        else -> Box(Modifier.fillMaxSize()) {
            LocationScreen(m) { step = if (kids) 2 else 1 }
            TextButton(onClick = { finish() }, modifier = Modifier.align(Alignment.BottomCenter)) { Text(tr("Skip for now", "تخطّي الآن")) }
        }
    }
}

/** Asks for the parent PIN. Five wrong tries lock the dialog for 30 seconds. */
@Composable
fun PinDialog(storedHash: String?, onDismiss: () -> Unit, onVerified: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var tries by remember { mutableIntStateOf(0) }
    var locked by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    LaunchedEffect(locked) { if (locked) { delay(30_000); locked = false; tries = 0 } }
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text(tr("Parent PIN", "رمز الوالدين")) },
        text = { Column {
            OutlinedTextField(pin, { pin = it.filter(Char::isDigit).take(4); error = false }, singleLine = true, enabled = !locked,
                visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
            if (locked) Text(tr("Too many tries. Wait 30 seconds.", "محاولات كثيرة. انتظر 30 ثانية."), color = MaterialTheme.colorScheme.error)
            else if (error) Text(tr("Wrong PIN", "رمز خاطئ"), color = MaterialTheme.colorScheme.error)
        } },
        confirmButton = { TextButton(enabled = !locked && pin.length == 4, onClick = {
            if (Pin.verify(pin, storedHash)) onVerified() else { error = true; pin = ""; tries++; if (tries >= 5) locked = true }
        }) { Text(tr("OK", "موافق")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel", "إلغاء")) } })
}

@Composable
fun PinSetupDialog(onDismiss: () -> Unit, onDone: (String) -> Unit) {
    var a by remember { mutableStateOf("") }
    var b by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(tr("Create a parent PIN", "إنشاء رمز للوالدين")) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(a, { a = it.filter(Char::isDigit).take(4) }, label = { Text(tr("PIN (4 digits)", "الرمز (4 أرقام)")) }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
            OutlinedTextField(b, { b = it.filter(Char::isDigit).take(4) }, label = { Text(tr("Repeat PIN", "أعد الرمز")) }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
        } },
        confirmButton = { TextButton(enabled = Pin.valid(a) && a == b, onClick = { onDone(Pin.create(a)) }) { Text(tr("Save", "حفظ")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel", "إلغاء")) } })
}
