# Salah Reminder v0.2.0 (feature-complete candidate, NOT yet compiled)

Native Kotlin + Jetpack Compose. Package `app.salahreminder` (change `applicationId` before first upload).

## Features
Prayer times (offline, 10 conventions, Hanafi/majority Asr, minute offsets, configurable Isha end, unavailable instead of wrong), Hijri (Umm al-Qura + offset + Maghrib boundary), global + per-prayer notification settings with override badges and reset, four reminder types, "I prayed" tracking and history, custom alarms (clock/prayer-linked; once, daily, weekly, monthly, every N days, Hijri date, Hijri days; ranges; exceptions; templates), Qibla compass (rotation-vector sensor, true-north correction, calibration hint, no-sensor fallback), manual city list + one-shot coarse location, full-profile and selected-alarm export (file + share sheet), import with validation, preview, duplicate handling, mandatory confirmation, backup and undo, reliability check screen, EN/AR with RTL.

## Known limits (honest list)
- Never compiled or run by me (no SDK/network). First sync may need small fixes. Use the CI workflow or Android Studio.
- UI strings use an interim `tr(en, ar)` helper rather than string resources; migrate before adding more languages.
- Persistence is SharedPreferences+JSON (atomic commit), not Room. Fine for MVP volumes; migrate if data grows.
- City list is ~50 bundled cities; detect-location assumes the device time zone.
- Prayer times validated only against an independent mirror implementation; compare with official timetables (TEST_PLAN #1).
- Not implemented: Moonsighting Committee and Tehran methods, high-latitude angle rules, custom sound files, embedded sounds in files, widgets, more languages, multi-module split.
- Custom alarms play a notification (or alarm-stream sound), not a full-screen ringing alarm.

See `docs/` for Play compliance, privacy policy, store listing, test plan, release guide.
