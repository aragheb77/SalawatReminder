package app.salahreminder.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import app.salahreminder.CrashReporter
import app.salahreminder.LocaleHelper

class MainActivity : ComponentActivity() {
    private val pending = mutableStateOf<Uri?>(null)
    private lateinit var model: AppModel

    override fun attachBaseContext(newBase: Context) { super.attachBaseContext(LocaleHelper.wrap(newBase)) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val savedCrash = CrashReporter.read(this)
        if (savedCrash == null) model = AppModel(applicationContext)
        handle(intent)
        setContent {
            var crashReport by remember { mutableStateOf(savedCrash) }
            val dark = isSystemInDarkTheme()
            MaterialTheme(colorScheme = if (dark) darkColorScheme(primary = Color(0xFF6FD2BC)) else lightColorScheme(primary = Color(0xFF0F5C4D))) {
                Surface {
                    if (crashReport != null) {
                        CrashReportScreen(
                            report = crashReport.orEmpty(),
                            onContinue = {
                                CrashReporter.clear(this@MainActivity)
                                crashReport = null
                                model = AppModel(applicationContext)
                            }
                        )
                    } else {
                        // Theme, first-run onboarding (age check) and the adult / Kids interface live inside SalawatRoot.
                        SalawatRoot(model, pending)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); handle(intent) }
    private fun handle(i: Intent?) { if (i != null && i.action == Intent.ACTION_VIEW) i.data?.let { pending.value = it } }

    override fun onResume() {
        super.onResume()
        if (!::model.isInitialized) return
        // Best-effort: OS restrictions or OEM-specific failures are logged, never crash the foreground Activity.
        runCatching { model.reload(); model.refreshLocation(); model.scheduler.reconcile(force = true) }
            .onFailure { Log.e("MainActivity", "Resume work failed", it) }
    }
}


@Composable
private fun CrashReportScreen(report: String, onContinue: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("The app recovered from a previous crash", style = MaterialTheme.typography.headlineSmall)
        Text(
            "A fatal error was saved locally. Copy this report and send it to the developer so the problem can be diagnosed.",
            style = MaterialTheme.typography.bodyMedium
        )
        Button(
            onClick = { clipboard.setText(AnnotatedString(report)) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Copy crash report")
        }
        OutlinedButton(onClick = onContinue, modifier = Modifier.fillMaxWidth()) {
            Text("Continue to app (clear report)")
        }
        Text(
            text = report,
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            style = MaterialTheme.typography.bodySmall
        )
    }
}
