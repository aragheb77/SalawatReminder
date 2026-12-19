# 0.3.2 (merged into your repo)

**Crash on older Android (root cause found in this repo):** `LocalDate.ofInstant` (API 33+) was still used in Screens1, ReminderPlanner, AlarmPlanner and HijriCalendar. On phones older than Android 13 the app crashed when the first screen was composed. All four are replaced with `instant.atZone(zone).toLocalDate()`, the Hijri code falls back to the tabular calendar if the platform class throws, and CI now fails on any "NewApi" lint finding.

**Notifications stopping after days:** scheduler asks the OS whether each alarm still exists (PendingIntent NO_CREATE) and re-registers missing ones; forced full re-registration on boot/update/time & zone change/app open; 6-hour renewal and re-arm after every fired event; 12-hour WorkManager safety net; errors logged in Diagnostics, never break the chain. Android 12/12L get `SCHEDULE_EXACT_ALARM` (maxSdk 32).

**Compass:** tilt-aware axis, magnetic-field check, "unreliable" state, portrait lock, refreshes with the real location.

**Location:** "Automatic location" reads a fresh approximate location each time the app opens (foreground only) and updates times, Qibla, Hijri and reminders if you moved ~5 km or changed time zone. Picking a city turns it off.

**Sunrise:** shown as the end of Fajr (Today, Kids mode, Fajr notifications).

**New interface:** adult theme + Kids theme; 4 tabs; Today with progress ring; Reminders presets; template-first new alarm; More hub; Reliability check with real registered-alarm counts, repair and copy-report. First run: language, neutral age question (under 13 -> Kids mode + parent PIN; age is not stored). Kids mode: mascot, "I prayed!" with a star-burst celebration, Qibla, My stars.

**Kept from your repo:** namespace/applicationId `com.aragheb77.salawatreminder` (R import fixed in NotificationHelper), CrashReporter and the crash-report screen, the launch smoke test, your `fingerprint()` change (alarm time change = same alarm on REPLACE), your MoreTests.

**CI:** workflow split into a gating `build` job (unit tests, APK, NewApi lint gate) and a non-blocking `emulator-smoke` job (KVM enabled, API 29 AOSP x86_64). The stray `.gethub/` folder (old workflow copy) was removed.

**Not done yet:** simplified import screen, sentence-style alarm editor, custom fonts, dark Kids theme, string resources instead of `tr()`.
