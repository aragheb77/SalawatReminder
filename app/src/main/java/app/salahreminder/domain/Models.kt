package app.salahreminder.domain

import kotlinx.serialization.Serializable

enum class Prayer { FAJR, DHUHR, ASR, MAGHRIB, ISHA }
enum class AppLanguage { SYSTEM, ARABIC, ENGLISH }
enum class SoundMode { DEFAULT, ALARM, CUSTOM, SILENT }

@Serializable
data class NotificationSound(val mode: SoundMode = SoundMode.DEFAULT, val uri: String? = null)

enum class ReminderType { PREPARATION, START, BEFORE_EXPIRY, FINAL }
enum class Madhab(val shadowFactor: Double) { STANDARD(1.0), HANAFI(2.0) }
enum class IshaEnd { ISLAMIC_MIDNIGHT, MIDPOINT_TO_FAJR, FAJR }
enum class DayBoundary { MIDNIGHT, MAGHRIB }

/** Angles per published conventions. ishaMinutes > 0 means "N minutes after Maghrib" (isha angle ignored). */
enum class CalcMethod(val fajr: Double, val isha: Double, val ishaMinutes: Int = 0) {
    MWL(18.0, 17.0), EGYPT(19.5, 17.5), KARACHI(18.0, 18.0), UMM_AL_QURA(18.5, 0.0, 90),
    DUBAI(18.2, 18.2), QATAR(18.0, 0.0, 90), KUWAIT(18.0, 17.5), SINGAPORE(20.0, 18.0),
    TURKEY(18.0, 17.0), ISNA(15.0, 15.0)
}

@Serializable
data class CalcSettings(
    val method: CalcMethod = CalcMethod.EGYPT,
    val madhab: Madhab = Madhab.STANDARD,
    val ishaEnd: IshaEnd = IshaEnd.ISLAMIC_MIDNIGHT,
    val offsetsMin: Map<Prayer, Int> = emptyMap(),
)

@Serializable
data class Location(val lat: Double, val lng: Double, val name: String, val zoneId: String)

@Serializable
data class ReminderConfig(
    val prepEnabled: Boolean = true, val prepMinutes: Int = 15,
    val startEnabled: Boolean = true,
    val expiryEnabled: Boolean = true, val expiryMinutes: Int = 10,
    val finalEnabled: Boolean = true,
)

/** Per-field overrides: null = inherit the global value. */
@Serializable
data class ReminderOverride(
    val prepEnabled: Boolean? = null, val prepMinutes: Int? = null,
    val startEnabled: Boolean? = null,
    val expiryEnabled: Boolean? = null, val expiryMinutes: Int? = null,
    val finalEnabled: Boolean? = null,
) {
    fun applyTo(b: ReminderConfig) = ReminderConfig(
        prepEnabled ?: b.prepEnabled, prepMinutes ?: b.prepMinutes, startEnabled ?: b.startEnabled,
        expiryEnabled ?: b.expiryEnabled, expiryMinutes ?: b.expiryMinutes, finalEnabled ?: b.finalEnabled,
    )
}

@Serializable
data class AppSettings(
    val location: Location,
    val calc: CalcSettings = CalcSettings(),
    val global: ReminderConfig = ReminderConfig(),
    val overrides: Map<Prayer, ReminderOverride> = emptyMap(),
    val trackingEnabled: Boolean = true,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val globalSound: NotificationSound = NotificationSound(),
    val prayerSounds: Map<Prayer, NotificationSound> = emptyMap(),
    val locationSet: Boolean = false, // false until the user picks/detects a location (placeholder is used meanwhile)
    val hijriOffsetDays: Int = 0,
    val hijriBoundary: DayBoundary = DayBoundary.MIDNIGHT,
) {
    fun soundFor(prayer: Prayer): NotificationSound = prayerSounds[prayer] ?: globalSound
}
