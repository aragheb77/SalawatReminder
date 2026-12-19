package app.salahreminder.scheduler

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import app.salahreminder.data.AlarmStore
import app.salahreminder.data.CompletionStore
import app.salahreminder.data.Diagnostics
import app.salahreminder.data.SettingsStore
import app.salahreminder.domain.AnchorType
import app.salahreminder.engine.alarms.AlarmPlanner
import app.salahreminder.engine.reminders.ReminderPlanner
import app.salahreminder.engine.reminders.SyncDiff
import java.time.Instant

class SyncReport(val wanted: Int, val registered: Int, val reRegistered: Int, val exact: Boolean)

/**
 * The only component that touches AlarmManager.
 *
 * Fix for "notifications stop after a few days": the old version trusted its own saved list of what it had
 * registered. Android silently wipes alarms (reboot, app update, force-stop) while that list survives, so nothing was
 * ever re-registered. Now every sync asks the SYSTEM (PendingIntent FLAG_NO_CREATE) whether each wanted event still
 * exists, and `force` re-registers everything. Re-registering an identical alarm only replaces it: no duplicates.
 */
class AlarmScheduler(private val ctx: Context) {
    private val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val ledger = ctx.getSharedPreferences("ledger", Context.MODE_PRIVATE)

    fun intended(now: Instant = Instant.now()): Map<String, Instant> {
        val settings = SettingsStore(ctx).load()
        val m = HashMap<String, Instant>()
        // Until the user sets a location, prayer-based events would be wrong, so only clock alarms are scheduled.
        if (settings.locationSet) ReminderPlanner().plan(settings, now, CompletionStore(ctx).all()).forEach { m[it.key] = it.triggerAt }
        val alarms = AlarmStore(ctx).all().let { l -> if (settings.locationSet) l else l.filter { it.anchor == AnchorType.CLOCK } }
        AlarmPlanner().plan(settings, alarms, now).forEach { m[it.key] = it.triggerAt }
        return m
    }

    @Synchronized
    fun reconcile(now: Instant = Instant.now(), force: Boolean = true): SyncReport {
        val want = try { intended(now) } catch (e: Exception) {
            Diagnostics.recordError(ctx, "plan: $e"); return SyncReport(0, 0, 0, canScheduleExact())
        }
        val prev: Map<String, Long> = ledger.all.mapNotNull { (k, v) -> (v as? Long)?.let { k to it } }.toMap()
        val plan = SyncDiff.diff(want.mapValues { it.value.toEpochMilli() }, prev, { isRegistered(it) }, force)
        plan.cancel.forEach { cancel(it) }
        var re = 0
        for ((key, ms) in plan.schedule) {
            try { schedule(key, ms); re++ } catch (e: Exception) { Diagnostics.recordError(ctx, "schedule $key: $e") }
        }
        val ed = ledger.edit().clear()
        want.forEach { (k, v) -> ed.putLong(k, v.toEpochMilli()) }
        ed.apply()
        scheduleHorizon(now)
        val registered = want.keys.count { isRegistered(it) }
        Diagnostics.recordSync(ctx, want.size, registered, re)
        return SyncReport(want.size, registered, re, canScheduleExact())
    }

    /** (wanted, actually registered with the system). */
    fun status(): Pair<Int, Int> { val w = intended(); return w.size to w.keys.count { isRegistered(it) } }

    fun canScheduleExact() = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()

    private fun eventIntent(key: String) = Intent(ctx, AlarmReceiver::class.java)
        .setAction(AlarmReceiver.ACTION_FIRE).setData(Uri.parse("salah://event/" + Uri.encode(key)))

    private fun isRegistered(key: String) =
        PendingIntent.getBroadcast(ctx, 0, eventIntent(key), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE) != null

    private fun schedule(key: String, ms: Long) {
        val pi = PendingIntent.getBroadcast(ctx, 0, eventIntent(key), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        try {
            if (canScheduleExact()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi) // degraded: may be late (Diagnostics shows it)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
        }
    }

    private fun cancel(key: String) {
        PendingIntent.getBroadcast(ctx, 0, eventIntent(key), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE)
            ?.let { am.cancel(it); it.cancel() }
    }

    /** Renews the rolling window every 6 hours (instead of 24), exact when allowed. */
    private fun scheduleHorizon(now: Instant) {
        val i = Intent(ctx, AlarmReceiver::class.java).setAction(AlarmReceiver.ACTION_RECONCILE).setData(Uri.parse("salah://horizon"))
        val pi = PendingIntent.getBroadcast(ctx, 0, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val at = now.plusSeconds(6 * 3600).toEpochMilli()
        try {
            if (canScheduleExact()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } catch (e: SecurityException) { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi) }
    }
}
