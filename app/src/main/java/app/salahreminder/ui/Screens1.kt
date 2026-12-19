package app.salahreminder.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import app.salahreminder.domain.Prayer
import app.salahreminder.engine.reminders.ReminderPlanner
import java.time.LocalDate
import java.time.ZoneId

/** Today and Qibla moved to Screens4.kt / KidsScreens.kt. */
@Composable
fun HistoryScreen(m: AppModel, onBack: (() -> Unit)? = null) {
    val zone = ZoneId.of(m.settings.location.zoneId)
    val today = LocalDate.now(zone)
    var confirm by remember { mutableStateOf(false) }
    Page {
        Header(tr("History", "السجل"), onBack)
        if (!m.settings.trackingEnabled) Text(tr("Tracking is turned off in Reminders.", "التتبع متوقف من التذكيرات."))
        (0..13).forEach { i ->
            val d = today.minusDays(i.toLong())
            val n = Prayer.values().count { ReminderPlanner.completionKey(d, it) in m.done }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(d.toString()); Text("$n / 5" + if (n == 5) "  ✓" else "")
            }
        }
        OutlinedButton(onClick = { confirm = true }) { Text(tr("Delete history", "حذف السجل")) }
    }
    if (confirm) Confirm(tr("Delete history?", "حذف السجل؟"), tr("All stored confirmations will be removed.", "ستُحذف كل التأكيدات المخزّنة."),
        tr("Delete", "حذف"), { m.clearHistory(); confirm = false }, { confirm = false })
}
