package app.salahreminder.data

import android.content.Context
import app.salahreminder.domain.AppSettings
import app.salahreminder.domain.CustomAlarm
import app.salahreminder.domain.Location
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.time.ZoneId

val AppJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

/** Local persistence. Each store writes one JSON blob with commit() so a write is all-or-nothing. */
class SettingsStore(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)
    fun load(): AppSettings = prefs.getString("app", null)
        ?.let { runCatching { AppJson.decodeFromString<AppSettings>(it) }.getOrNull() }
        ?: AppSettings(location = Location(30.0131, 31.2089, "Giza", ZoneId.systemDefault().id))
    fun save(s: AppSettings): Boolean = prefs.edit().putString("app", AppJson.encodeToString(AppSettings.serializer(), s)).commit()
}

class AlarmStore(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("alarms", Context.MODE_PRIVATE)
    private val ser = ListSerializer(CustomAlarm.serializer())
    fun all(): List<CustomAlarm> = prefs.getString("list", null)
        ?.let { runCatching { AppJson.decodeFromString(ser, it) }.getOrNull() } ?: emptyList()
    fun saveAll(list: List<CustomAlarm>): Boolean = prefs.edit().putString("list", AppJson.encodeToString(ser, list)).commit()
    fun get(id: String) = all().firstOrNull { it.id == id }
}

class CompletionStore(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("completion", Context.MODE_PRIVATE)
    fun all(): Set<String> = prefs.getStringSet("done", emptySet()) ?: emptySet()
    fun add(key: String) { prefs.edit().putStringSet("done", all() + key).apply() }
    fun remove(key: String) { prefs.edit().putStringSet("done", all() - key).apply() }
    fun clear() { prefs.edit().clear().apply() }
}

@Serializable
data class Snapshot(val createdAt: String, val reason: String, val settings: AppSettings, val alarms: List<CustomAlarm>)

/** Last 5 pre-change snapshots, used for import undo and manual restore. */
class BackupStore(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("backups", Context.MODE_PRIVATE)
    private val ser = ListSerializer(Snapshot.serializer())
    fun list(): List<Snapshot> = prefs.getString("list", null)
        ?.let { runCatching { AppJson.decodeFromString(ser, it) }.getOrNull() } ?: emptyList()
    fun push(s: Snapshot): Boolean = prefs.edit().putString("list", AppJson.encodeToString(ser, (listOf(s) + list()).take(5))).commit()
    fun popLatest(): Snapshot? {
        val l = list(); val first = l.firstOrNull() ?: return null
        prefs.edit().putString("list", AppJson.encodeToString(ser, l.drop(1))).commit()
        return first
    }
}
