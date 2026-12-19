package app.salahreminder.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import app.salahreminder.data.AlarmStore
import app.salahreminder.data.CompletionStore
import app.salahreminder.data.Diagnostics
import app.salahreminder.data.SettingsStore
import app.salahreminder.domain.Prayer
import app.salahreminder.engine.reminders.ReminderPlanner
import java.time.LocalDate

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        try {
            if (i.action == ACTION_RECONCILE) { AlarmScheduler(c).reconcile(force = true); return }
            val key = i.data?.lastPathSegment ?: return
            if (key.startsWith("ALARM|")) {
                val id = key.split("|").getOrNull(1) ?: return
                val a = AlarmStore(c).get(id) ?: return
                if (a.enabled) NotificationHelper.showAlarm(c, key, a)
                Diagnostics.recordFired(c, key)
                return
            }
            val (type, prayer, date) = ReminderPlanner.parseKey(key) ?: return
            val s = SettingsStore(c).load()
            // Last-moment guard: never notify for a prayer the user already confirmed.
            if (s.trackingEnabled && ReminderPlanner.completionKey(date, prayer) in CompletionStore(c).all()) return
            NotificationHelper.show(c, key, type, prayer, date.toString(), s.trackingEnabled)
            Diagnostics.recordFired(c, key)
        } catch (e: Exception) {
            Diagnostics.recordError(c, "fire: $e")
        } finally {
            // Extend the rolling window after every event; never let an error break the chain.
            if (i.action != ACTION_RECONCILE) runCatching { AlarmScheduler(c).reconcile(force = false) }
        }
    }
    companion object {
        const val ACTION_FIRE = "app.salahreminder.FIRE"
        const val ACTION_RECONCILE = "app.salahreminder.RECONCILE"
    }
}

class ConfirmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val prayer = runCatching { Prayer.valueOf(i.getStringExtra(EXTRA_PRAYER) ?: return) }.getOrNull() ?: return
        val date = runCatching { LocalDate.parse(i.getStringExtra(EXTRA_DATE)) }.getOrNull() ?: return
        CompletionStore(c).add(ReminderPlanner.completionKey(date, prayer))
        NotificationManagerCompat.from(c).cancel(i.getIntExtra(EXTRA_NOTIF_ID, 0))
        runCatching { AlarmScheduler(c).reconcile(force = false) } // cancels remaining reminders for this prayer-day
    }
    companion object {
        const val ACTION_CONFIRM = "app.salahreminder.CONFIRM"
        const val EXTRA_PRAYER = "prayer"; const val EXTRA_DATE = "date"; const val EXTRA_NOTIF_ID = "nid"
    }
}

/** Boot, app update, time/zone/locale change, exact-alarm permission change: register everything again. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        runCatching {
            if (i.action == Intent.ACTION_TIMEZONE_CHANGED) {
                val st = SettingsStore(c); val s = st.load(); val z = java.time.ZoneId.systemDefault().id
                if (s.autoLocation && s.location.zoneId != z) st.save(s.copy(location = s.location.copy(zoneId = z)))
            }
            AlarmScheduler(c).reconcile(force = true)
        }.onFailure { Diagnostics.recordError(c, "reschedule ${i.action}: $it") }
    }
}
