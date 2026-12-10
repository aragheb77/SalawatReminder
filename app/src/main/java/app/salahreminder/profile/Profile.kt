package app.salahreminder.profile

import app.salahreminder.domain.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

@Serializable
data class FullPayload(
    val calc: CalcSettings? = null,
    val global: ReminderConfig? = null,
    val overrides: Map<Prayer, ReminderOverride>? = null,
    val tracking: Boolean? = null,
    val language: AppLanguage? = null,
    val globalSound: NotificationSound? = null,
    val prayerSounds: Map<Prayer, NotificationSound>? = null,
    val hijriOffsetDays: Int? = null,
    val hijriBoundary: DayBoundary? = null,
    val alarms: List<CustomAlarm>? = null,
)

@Serializable data class AlarmsPayload(val alarms: List<CustomAlarm>)

/** Versioned envelope. Location is intentionally NOT part of any payload. */
@Serializable
data class Envelope(
    val format: String = ProfileCodec.FORMAT,
    val schemaVersion: Int = ProfileCodec.SCHEMA,
    val minReaderVersion: Int = 1,
    val kind: String,
    val createdAt: String,
    val appVersion: String,
    val includes: List<String> = emptyList(),
    val full: FullPayload? = null,
    val alarmCollection: AlarmsPayload? = null,
)

enum class DupChoice { SKIP, KEEP_BOTH, REPLACE }
enum class AlarmMode { MERGE, REPLACE_ALL }
class DiffLine(val category: String, val changed: Boolean, val present: Boolean)

object ProfileCodec {
    const val FORMAT = "salah-reminder-settings"
    const val SCHEMA = 1
    const val MAX_BYTES = 1_000_000
    const val MAX_ALARMS = 500
    const val KIND_FULL = "full_profile"
    const val KIND_ALARMS = "alarm_collection"
    const val C_NOTIF = "notifications"; const val C_CALC = "calculation"
    const val C_HIJRI = "hijri"; const val C_ALARMS = "alarms"

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

    fun exportFull(s: AppSettings, alarms: List<CustomAlarm>, cats: Set<String>, appVersion: String): String =
        json.encodeToString(Envelope.serializer(), Envelope(
            kind = KIND_FULL, createdAt = Instant.now().toString(), appVersion = appVersion, includes = cats.sorted(),
            full = FullPayload(
                calc = s.calc.takeIf { C_CALC in cats },
                global = s.global.takeIf { C_NOTIF in cats }, overrides = s.overrides.takeIf { C_NOTIF in cats },
                tracking = s.trackingEnabled.takeIf { C_NOTIF in cats },
                language = s.language.takeIf { C_NOTIF in cats },
                globalSound = s.globalSound.takeIf { C_NOTIF in cats },
                prayerSounds = s.prayerSounds.takeIf { C_NOTIF in cats },
                hijriOffsetDays = s.hijriOffsetDays.takeIf { C_HIJRI in cats },
                hijriBoundary = s.hijriBoundary.takeIf { C_HIJRI in cats },
                alarms = alarms.takeIf { C_ALARMS in cats },
            )))

    fun exportAlarms(alarms: List<CustomAlarm>, appVersion: String): String =
        json.encodeToString(Envelope.serializer(), Envelope(
            kind = KIND_ALARMS, createdAt = Instant.now().toString(), appVersion = appVersion,
            includes = listOf(C_ALARMS), alarmCollection = AlarmsPayload(alarms)))

    /** Returns the envelope or a human-readable rejection reason. The input is untrusted. */
    fun parse(text: String): Pair<Envelope?, String?> {
        if (text.length > MAX_BYTES) return null to "File is too large."
        val env = try { json.decodeFromString(Envelope.serializer(), text) }
        catch (e: Exception) { return null to "This is not a valid settings file." }
        if (env.format != FORMAT) return null to "Unrecognized file format."
        if (env.minReaderVersion > SCHEMA) return null to "This file needs a newer version of the app."
        val alarms: List<CustomAlarm> = when (env.kind) {
            KIND_FULL -> { if (env.full == null || env.alarmCollection != null) return null to "Malformed profile."; env.full.alarms ?: emptyList() }
            KIND_ALARMS -> { if (env.alarmCollection == null || env.full != null) return null to "Malformed alarm collection."; env.alarmCollection.alarms }
            else -> return null to "Unknown file type."
        }
        if (alarms.size > MAX_ALARMS) return null to "Too many alarms."
        if (alarms.map { it.id }.toSet().size != alarms.size) return null to "Duplicate alarm identifiers."
        alarms.forEach { a -> validateAlarm(a)?.let { return null to "Invalid alarm \"${a.title.take(30)}\": $it" } }
        env.full?.let { f ->
            val sounds = listOfNotNull(f.globalSound) + (f.prayerSounds?.values ?: emptyList())
            sounds.forEach {
                if (it.mode == SoundMode.CUSTOM && (it.uri.isNullOrBlank() || it.uri.length > 2048 || !it.uri.startsWith("content://")))
                    return null to "Invalid custom notification sound."
            }
            if (f.hijriOffsetDays != null && f.hijriOffsetDays !in -3..3) return null to "Invalid Hijri offset."
            f.calc?.offsetsMin?.values?.forEach { if (it !in -90..90) return null to "Invalid prayer offset." }
            f.global?.let { if (!cfgOk(it)) return null to "Invalid notification settings." }
            f.overrides?.values?.forEach { o -> if (!cfgOk(o.applyTo(ReminderConfig()))) return null to "Invalid notification settings." }
        }
        return env to null
    }

    private fun cfgOk(c: ReminderConfig) = c.prepMinutes in 0..240 && c.expiryMinutes in 0..240

    fun validateAlarm(a: CustomAlarm): String? {
        if (a.id.isBlank() || a.id.length > 64) return "bad id"
        if (a.title.isBlank() || a.title.length > 100) return "bad title"
        if (a.message.length > 500) return "message too long"
        if (a.hour !in 0..23 || a.minute !in 0..59) return "bad time"
        if (a.offsetMin !in -720..720) return "bad offset"
        if (a.weekdays.any { it !in 1..7 }) return "bad weekday"
        if (a.dayOfMonth !in 1..31) return "bad day of month"
        if (a.intervalDays !in 1..365) return "bad interval"
        if (a.hijriMonth !in 0..12 || a.hijriDays.any { it !in 1..30 }) return "bad Hijri value"
        if (a.soundKey !in setOf("default", "alarm", "silent", "custom")) return "unsupported sound"
        if (a.soundKey == "custom" && (a.soundUri.isNullOrBlank() || a.soundUri.length > 2048 || !a.soundUri.startsWith("content://"))) return "missing or invalid custom sound"
        if (a.excluded.size > 400) return "too many exceptions"
        try {
            listOfNotNull(a.onceDate, a.startDate, a.endDate).forEach { LocalDate.parse(it) }
            a.excluded.forEach { LocalDate.parse(it) }
        } catch (e: Exception) { return "bad date" }
        when (a.repeat) {
            RepeatType.ONCE -> if (a.onceDate == null) return "missing date"
            RepeatType.WEEKLY -> if (a.weekdays.isEmpty()) return "no weekdays"
            RepeatType.EVERY_N_DAYS -> if (a.startDate == null) return "missing start date"
            RepeatType.HIJRI_DATE -> if (a.hijriMonth == 0 || a.hijriDays.isEmpty()) return "missing Hijri date"
            RepeatType.HIJRI_DAYS -> if (a.hijriDays.isEmpty()) return "missing Hijri days"
            else -> {}
        }
        return null
    }

    fun newId() = UUID.randomUUID().toString()

    /** Present categories compared with the current state: what would actually change. */
    fun diff(cur: AppSettings, curAlarms: List<CustomAlarm>, f: FullPayload): List<DiffLine> = listOf(
        DiffLine(C_NOTIF, (f.global != null && f.global != cur.global) || (f.overrides != null && f.overrides != cur.overrides) ||
            (f.tracking != null && f.tracking != cur.trackingEnabled) || (f.language != null && f.language != cur.language) ||
            (f.globalSound != null && f.globalSound != cur.globalSound) || (f.prayerSounds != null && f.prayerSounds != cur.prayerSounds),
            f.global != null || f.overrides != null || f.tracking != null || f.language != null || f.globalSound != null || f.prayerSounds != null),
        DiffLine(C_CALC, f.calc != null && f.calc != cur.calc, f.calc != null),
        DiffLine(C_HIJRI, (f.hijriOffsetDays != null && f.hijriOffsetDays != cur.hijriOffsetDays) ||
            (f.hijriBoundary != null && f.hijriBoundary != cur.hijriBoundary), f.hijriOffsetDays != null || f.hijriBoundary != null),
        DiffLine(C_ALARMS, f.alarms != null && f.alarms.isNotEmpty(), f.alarms != null),
    )

    fun duplicateOf(cur: List<CustomAlarm>, a: CustomAlarm): CustomAlarm? = cur.firstOrNull { it.fingerprint() == a.fingerprint() }

    /** Add-only by default; existing alarms are touched only for an explicit REPLACE choice. */
    fun mergeAlarms(cur: List<CustomAlarm>, imported: List<CustomAlarm>, selected: Set<String>, dup: Map<String, DupChoice>): List<CustomAlarm> {
        val out = cur.toMutableList()
        for (a in imported) {
            if (a.id !in selected) continue
            val existing = duplicateOf(cur, a)
            when {
                existing == null -> out += a.copy(id = newId())
                (dup[a.id] ?: DupChoice.SKIP) == DupChoice.SKIP -> {}
                dup[a.id] == DupChoice.KEEP_BOTH -> out += a.copy(id = newId())
                else -> { val i = out.indexOfFirst { it.id == existing!!.id }; if (i >= 0) out[i] = a.copy(id = existing!!.id) }
            }
        }
        return out
    }

    fun applyFull(
        cur: AppSettings, curAlarms: List<CustomAlarm>, f: FullPayload, cats: Set<String>,
        mode: AlarmMode, selected: Set<String>, dup: Map<String, DupChoice>,
    ): Pair<AppSettings, List<CustomAlarm>> {
        var s = cur
        if (C_NOTIF in cats) s = s.copy(global = f.global ?: s.global, overrides = f.overrides ?: s.overrides,
            trackingEnabled = f.tracking ?: s.trackingEnabled, language = f.language ?: s.language,
            globalSound = f.globalSound ?: s.globalSound, prayerSounds = f.prayerSounds ?: s.prayerSounds)
        if (C_CALC in cats && f.calc != null) s = s.copy(calc = f.calc)
        if (C_HIJRI in cats) s = s.copy(hijriOffsetDays = f.hijriOffsetDays ?: s.hijriOffsetDays, hijriBoundary = f.hijriBoundary ?: s.hijriBoundary)
        var alarms = curAlarms
        if (C_ALARMS in cats && f.alarms != null) {
            alarms = if (mode == AlarmMode.REPLACE_ALL) f.alarms.filter { it.id in selected }.map { it.copy(id = newId()) }
            else mergeAlarms(curAlarms, f.alarms, selected, dup)
        }
        return s to alarms // location is never modified by an import
    }
}
