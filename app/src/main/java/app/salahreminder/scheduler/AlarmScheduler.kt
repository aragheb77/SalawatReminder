package app.salahreminder.scheduler

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import app.salahreminder.data.AlarmStore
import app.salahreminder.data.CompletionStore
import app.salahreminder.data.SettingsStore
import app.salahreminder.domain.AnchorType
import app.salahreminder.engine.alarms.AlarmPlanner
import app.salahreminder.engine.reminders.ReminderPlanner
import java.time.Instant

/**
 * The only component that touches AlarmManager. reconcile() diffs intended events (prayer reminders + custom alarms)
 * against a ledger, so calling it any number of times never creates duplicates.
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
    fun reconcile(now: Instant = Instant.now()) {
        val want = intended(now)
        val registered: Map<String, Long> = ledger.all.mapNotNull { (k, v) -> (v as? Long)?.let { k to it } }.toMap()
        for ((key, old) in registered) {
            val t = want[key]
            if (t == null || t.toEpochMilli() != old) cancel(key)
        }
        val next = HashMap<String, Long>()
        for ((key, t) in want) {
            val ms = t.toEpochMilli()
            if (registered[key] != ms) schedule(key, ms)
            next[key] = ms
        }
        val e = ledger.edit().clear()
        next.forEach { (k, v) -> e.putLong(k, v) }
        e.apply()
        scheduleHorizon(now)
    }

    fun canScheduleExact() = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()

    private fun eventIntent(key: String) = Intent(ctx, AlarmReceiver::class.java)
        .setAction(AlarmReceiver.ACTION_FIRE).setData(Uri.parse("salah://event/" + Uri.encode(key)))

    private fun schedule(key: String, ms: Long) {
        val pi = PendingIntent.getBroadcast(ctx, 0, eventIntent(key), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        try {
            if (canScheduleExact()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi) // degraded: may be late (Health screen warns)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
        }
    }

    private fun cancel(key: String) {
        PendingIntent.getBroadcast(ctx, 0, eventIntent(key), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE)
            ?.let { am.cancel(it); it.cancel() }
    }

    /** Extends the rolling window before it runs out. Inexact on purpose. */
    private fun scheduleHorizon(now: Instant) {
        val i = Intent(ctx, AlarmReceiver::class.java).setAction(AlarmReceiver.ACTION_RECONCILE).setData(Uri.parse("salah://horizon"))
        val pi = PendingIntent.getBroadcast(ctx, 0, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, now.plusSeconds(24 * 3600).toEpochMilli(), pi)
    }
}
