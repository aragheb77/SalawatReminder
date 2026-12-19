package app.salahreminder.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.salahreminder.data.*
import app.salahreminder.domain.*
import app.salahreminder.engine.reminders.ReminderPlanner
import app.salahreminder.scheduler.AlarmScheduler
import java.time.Instant
import java.time.LocalDate
import java.util.Locale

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

    val isArabic get() = Locale.getDefault().language == "ar"
    val versionName: String get() = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "0"

    /** Re-read stores (a notification action may have changed them while the UI was in the background). */
    fun reload() { settings = settingsStore.load(); alarms = alarmStore.all(); done = completionStore.all() }

    var locationNote by mutableStateOf<String?>(null); private set

    /** Reads the real (approximate) location when "automatic location" is on; updates times, Qibla and reminders if it changed. */
    fun refreshLocation(force: Boolean = false) {
        val s0 = settings
        if (!s0.autoLocation || !app.salahreminder.data.LocationHelper.hasPermission(ctx)) return
        if (!force && System.currentTimeMillis() - s0.locationUpdatedAt < 120_000) return
        app.salahreminder.data.LocationHelper.freshOnce(ctx, tr("My location", "موقعي")) { l ->
            val cur = settings
            if (l == null) { locationNote = tr("Could not read your location. Is Location turned on?", "تعذّر قراءة موقعك. هل خدمة الموقع مفعّلة؟"); return@freshOnce }
            locationNote = null
            val moved = app.salahreminder.engine.geo.GeoMath.distanceKm(cur.location.lat, cur.location.lng, l.lat, l.lng)
            val now = System.currentTimeMillis()
            if (app.salahreminder.engine.geo.GeoMath.shouldApply(moved, cur.location.zoneId != l.zoneId, cur.locationSet))
                updateSettings(cur.copy(location = l, locationSet = true, locationUpdatedAt = now))
            else { val upd = cur.copy(locationUpdatedAt = now); if (settingsStore.save(upd)) settings = upd }
        }
    }

    fun finishOnboarding(kids: Boolean, pinHash: String?) =
        updateSettings(settings.copy(onboarded = true, kidsMode = kids, parentPinHash = pinHash ?: settings.parentPinHash))
    fun setKidsMode(on: Boolean) = updateSettings(settings.copy(kidsMode = on))
    fun setParentPin(hash: String) = updateSettings(settings.copy(parentPinHash = hash))
    fun setStars(on: Boolean) = updateSettings(settings.copy(starsEnabled = on))

    fun updateSettings(s: AppSettings) { if (settingsStore.save(s)) settings = s; scheduler.reconcile() }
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
        settings = s; alarms = a; scheduler.reconcile(); return true
    }

    fun undoLast(): Boolean {
        val snap = backups.popLatest() ?: return false
        settingsStore.save(snap.settings); alarmStore.saveAll(snap.alarms)
        settings = snap.settings; alarms = snap.alarms; scheduler.reconcile(); return true
    }
}
