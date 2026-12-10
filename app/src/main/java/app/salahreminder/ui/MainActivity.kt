package app.salahreminder.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.salahreminder.CrashReporter
import app.salahreminder.domain.AppLanguage

sealed interface Route {
    object Today : Route; object Alarms : Route; object Qibla : Route; object History : Route; object Settings : Route
    object Notifications : Route; object Calc : Route; object LocationR : Route; object Health : Route
    object Share : Route; object About : Route
    class AlarmEdit(val id: String?) : Route
    class Import(val uri: Uri) : Route
}

class MainActivity : ComponentActivity() {
    private val pending = mutableStateOf<Uri?>(null)
    private lateinit var model: AppModel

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
                        App(model, pending)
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
        // Refreshing alarms is best-effort: OS restrictions or OEM-specific failures
        // should be logged, not crash the foreground Activity.
        runCatching { model.reload(); model.scheduler.reconcile() }
            .onFailure { Log.e("MainActivity", "Resume reconciliation failed", it) }
    }
}

@Composable
private fun App(m: AppModel, pending: MutableState<Uri?>) {
    val ctx = LocalContext.current
    val languageSetting = m.settings.language // Subscribe App to persisted language changes for immediate top-toggle recomposition.
    val currentArabic = when (languageSetting) { AppLanguage.ARABIC -> true; AppLanguage.ENGLISH -> false; AppLanguage.SYSTEM -> m.isArabic }
    var route by remember { mutableStateOf<Route>(Route.Today) }
    val incoming = pending.value
    LaunchedEffect(incoming) { if (incoming != null) { route = Route.Import(incoming); pending.value = null } }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { m.scheduler.reconcile() }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    val top = route is Route.Today || route is Route.Alarms || route is Route.Qibla || route is Route.History || route is Route.Settings
    BackHandler(enabled = !top) {
        route = when (route) {
            is Route.AlarmEdit -> Route.Alarms
            is Route.Import -> Route.Share
            else -> Route.Settings
        }
    }
    Scaffold(topBar = {
        Row(Modifier.fillMaxWidth().padding(end = 8.dp), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = {
                m.updateLanguage(if (currentArabic) AppLanguage.ENGLISH else AppLanguage.ARABIC)
            }) { Text("🌐 " + if (currentArabic) "EN" else "ع") }
        }
    }, bottomBar = {
        if (top) NavigationBar {
            listOf(
                Triple(Route.Today, tr("Today", "اليوم"), "◷"), Triple(Route.Alarms, tr("Alarms", "التنبيهات"), "♪"),
                Triple(Route.Qibla, tr("Qibla", "القبلة"), "◎"), Triple(Route.History, tr("History", "السجل"), "▤"),
                Triple(Route.Settings, tr("Settings", "الإعدادات"), "⚙"),
            ).forEach { (r, label, icon) ->
                NavigationBarItem(selected = route == r, onClick = { route = r }, icon = { Text(icon) }, label = { Text(label) })
            }
        }
    }) { pad ->
        Box(Modifier.padding(pad)) {
            when (val r = route) {
                Route.Today -> TodayScreen(m) { route = Route.LocationR }
                Route.Alarms -> AlarmsScreen(m, { route = Route.AlarmEdit(it) }) { route = Route.Share }
                Route.Qibla -> QiblaScreen(m)
                Route.History -> HistoryScreen(m)
                Route.Settings -> SettingsHome(m) { route = it }
                Route.Notifications -> NotificationsScreen(m) { route = Route.Settings }
                Route.Calc -> CalcScreen(m) { route = Route.Settings }
                Route.LocationR -> LocationScreen(m) { route = Route.Settings }
                Route.Health -> HealthScreen(m) { route = Route.Settings }
                Route.About -> AboutScreen(m) { route = Route.Settings }
                Route.Share -> ShareScreen(m, { route = Route.Import(it) }) { route = Route.Settings }
                is Route.AlarmEdit -> AlarmEditor(m, r.id) { route = Route.Alarms }
                is Route.Import -> ImportScreen(m, r.uri) { route = Route.Share }
            }
        }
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
