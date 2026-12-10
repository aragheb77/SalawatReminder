package app.salahreminder.domain

import kotlinx.serialization.Serializable

enum class AnchorType { CLOCK, PRAYER }
enum class RepeatType { ONCE, DAILY, WEEKLY, MONTHLY, EVERY_N_DAYS, HIJRI_DATE, HIJRI_DAYS }

/** Dates are ISO strings (yyyy-MM-dd) to keep the file format simple and strict. */
@Serializable
data class CustomAlarm(
    val id: String,
    val title: String,
    val message: String = "",
    val enabled: Boolean = true,
    val anchor: AnchorType = AnchorType.CLOCK,
    val hour: Int = 6, val minute: Int = 0,
    val prayer: Prayer = Prayer.FAJR, val offsetMin: Int = 0,
    val repeat: RepeatType = RepeatType.DAILY,
    val weekdays: Set<Int> = emptySet(),          // ISO: 1=Mon .. 7=Sun
    val dayOfMonth: Int = 1, val intervalDays: Int = 1,
    val onceDate: String? = null, val startDate: String? = null, val endDate: String? = null,
    val hijriMonth: Int = 0, val hijriDays: Set<Int> = emptySet(),
    val excluded: Set<String> = emptySet(),
    val soundKey: String = "default",             // default | alarm | silent | custom
    val soundUri: String? = null,
    val vibrate: Boolean = true,
) {
    /**
     * Import identity for a named alarm rule, ignoring id/enabled and the clock time.
     * A time change is treated as an update to the same alarm during REPLACE;
     * KEEP_BOTH still allows the user to retain both configurations explicitly.
     */
    fun fingerprint(): String = listOf(
        title.trim().lowercase(), anchor, prayer, offsetMin, repeat, weekdays.sorted(), dayOfMonth,
        intervalDays, onceDate, startDate, endDate, hijriMonth, hijriDays.sorted(),
    ).joinToString("|")
}
