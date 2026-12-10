package app.salahreminder.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.salahreminder.data.*
import app.salahreminder.domain.*
import app.salahreminder.engine.reminders.ReminderPlanner
import app.salahreminder.scheduler.AlarmScheduler
import app.salahreminder.scheduler.NotificationHelper
import java.time.Instant
import java.time.LocalDate

/** Single source of truth for UI state. Every mutation persists first, then reconciles OS alarms once. */
class AppModel(val ctx: Context) {
    private val settingsStore = SettingsStore(ctx)
    private val alarmStore = AlarmStore(ctx)
    private val completionStore = CompletionStore(ctx)
    val backups = BackupStore(ctx)
    val scheduler = AlarmScheduler(ctx)

    var settings by mutableStateOf(settingsStore.load()); private set
    var alarms by mutableStateOf(alarmStore.all()); private set
    var done by mutableStateOf(completionStore.all()); private set

    init { LanguageState.current = settings.language }

    val isArabic get() = LanguageState.isArabic()
    val versionName: String get() = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "0"

    /** Re-read stores (a notification action may have changed them while the UI was in the background). */
    fun reload() { settings = settingsStore.load(); LanguageState.current = settings.language; alarms = alarmStore.all(); done = completionStore.all() }

    fun updateLanguage(language: AppLanguage) {
        val updated = settings.copy(language = language)
        if (settingsStore.save(updated)) { settings = updated; LanguageState.current = language; NotificationHelper.createChannels(ctx) }
    }

    fun updateSettings(s: AppSettings) {
        if (settingsStore.save(s)) { settings = s; LanguageState.current = s.language }
        scheduler.reconcile()
    }
    fun saveAlarms(list: List<CustomAlarm>) { if (alarmStore.saveAll(list)) alarms = list; scheduler.reconcile() }

    fun toggleDone(date: LocalDate, p: Prayer) {
        val k = ReminderPlanner.completionKey(date, p)
        if (k in done) completionStore.remove(k) else completionStore.add(k)
        done = completionStore.all(); scheduler.reconcile()
    }
    fun clearHistory() { completionStore.clear(); done = completionStore.all(); scheduler.reconcile() }

    /** Snapshot, then commit both stores, then reschedule. On failure the snapshot is restored. */
    fun commit(reason: String, s: AppSettings, a: List<CustomAlarm>): Boolean {
        backups.push(Snapshot(Instant.now().toString(), reason, settings, alarms))
        val ok = settingsStore.save(s) && alarmStore.saveAll(a)
        if (!ok) { settingsStore.save(settings); alarmStore.saveAll(alarms); return false }
        settings = s; LanguageState.current = s.language; alarms = a; scheduler.reconcile(); return true
    }

    fun undoLast(): Boolean {
        val snap = backups.popLatest() ?: return false
        settingsStore.save(snap.settings); alarmStore.saveAll(snap.alarms)
        settings = snap.settings; LanguageState.current = snap.settings.language; alarms = snap.alarms; scheduler.reconcile(); return true
    }
}
