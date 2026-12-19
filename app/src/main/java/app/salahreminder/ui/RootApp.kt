package app.salahreminder.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import app.salahreminder.domain.CustomAlarm

sealed interface Dest {
    object Today : Dest; object Alarms : Dest; object Qibla : Dest; object More : Dest
    object Reminders : Dest; object Advanced : Dest; object Calc : Dest; object Location : Dest; object Diagnostics : Dest
    object Share : Dest; object History : Dest; object About : Dest; object NewAlarm : Dest
    class AlarmEdit(val id: String?, val template: CustomAlarm?) : Dest
    class Import(val uri: Uri) : Dest
}

/** Single entry point: pick the theme and interface from the saved mode. Call this from MainActivity.setContent. */
@Composable
fun SalawatRoot(m: AppModel, pending: MutableState<Uri?>) {
    val ctx = LocalContext.current
    val s = m.settings
    // Decided once: existing users who already chose a location skip first-run onboarding.
    var onboarding by rememberSaveable { mutableStateOf(!s.onboarded && !s.locationSet) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { m.scheduler.reconcile() }
    LaunchedEffect(onboarding) {
        if (!onboarding && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    LaunchedEffect(onboarding) { if (!onboarding) m.refreshLocation() }
    SalawatTheme(kids = s.kidsMode && !onboarding) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            when {
                onboarding -> Onboarding(m) { onboarding = false }
                s.kidsMode -> KidsRoot(m)
                else -> AdultRoot(m, pending)
            }
        }
    }
}

@Composable
private fun AdultRoot(m: AppModel, pending: MutableState<Uri?>) {
    var dest by remember { mutableStateOf<Dest>(Dest.Today) }
    val incoming = pending.value
    LaunchedEffect(incoming) { if (incoming != null) { dest = Dest.Import(incoming); pending.value = null } }
    val top = dest is Dest.Today || dest is Dest.Alarms || dest is Dest.Qibla || dest is Dest.More
    BackHandler(enabled = !top) {
        dest = when (dest) {
            is Dest.AlarmEdit, Dest.NewAlarm -> Dest.Alarms
            is Dest.Import -> Dest.Share
            Dest.Advanced -> Dest.Reminders
            else -> Dest.More
        }
    }
    Scaffold(containerColor = MaterialTheme.colorScheme.background, bottomBar = {
        if (top) NavigationBar {
            listOf(Triple(Dest.Today, tr("Today", "اليوم"), "◷"), Triple(Dest.Alarms, tr("Alarms", "التنبيهات"), "♪"),
                Triple(Dest.Qibla, tr("Qibla", "القبلة"), "◎"), Triple(Dest.More, tr("More", "المزيد"), "≡")).forEach { (d, label, icon) ->
                NavigationBarItem(selected = dest == d, onClick = { dest = d }, icon = { Text(icon) }, label = { Text(label) })
            }
        }
    }) { pad ->
        Box(Modifier.padding(pad)) {
            when (val d = dest) {
                Dest.Today -> TodayScreen(m, onNewAlarm = { dest = Dest.NewAlarm }, onQibla = { dest = Dest.Qibla }, onSetLocation = { dest = Dest.Location })
                Dest.Alarms -> AlarmsScreen(m, { id -> dest = if (id == null) Dest.NewAlarm else Dest.AlarmEdit(id, null) }) { dest = Dest.Share }
                Dest.Qibla -> QiblaScreen(m) { dest = Dest.Location }
                Dest.More -> MoreHub(m) { dest = it }
                Dest.Reminders -> RemindersScreen(m, { dest = Dest.Advanced }) { dest = Dest.More }
                Dest.Advanced -> NotificationsScreen(m) { dest = Dest.Reminders }
                Dest.Calc -> CalcScreen(m) { dest = Dest.More }
                Dest.Location -> LocationScreen(m) { dest = Dest.More }
                Dest.Diagnostics -> DiagnosticsScreen(m) { dest = Dest.More }
                Dest.Share -> ShareScreen(m, { dest = Dest.Import(it) }) { dest = Dest.More }
                Dest.History -> HistoryScreen(m) { dest = Dest.More }
                Dest.About -> AboutScreen(m) { dest = Dest.More }
                Dest.NewAlarm -> NewAlarmTemplates({ t -> dest = Dest.AlarmEdit(null, t) }) { dest = Dest.Alarms }
                is Dest.AlarmEdit -> AlarmEditor(m, d.id, d.template) { dest = Dest.Alarms }
                is Dest.Import -> ImportScreen(m, d.uri) { dest = Dest.Share }
            }
        }
    }
}
