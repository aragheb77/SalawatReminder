# Test plan (pass/fail)

Automated (run in CI / `gradle :app:testDebugUnitTest`): ordering and windows of prayer times; null (not garbage) at high latitude; override inheritance; deterministic keys; completion suppression; Qibla bearings for 4 cities; recurrence rules (weekly, Hijri days, monthly clamp, ranges, exceptions); profile export excludes location; malformed/oversized/duplicate-id files rejected; alarm import never alters existing alarms; full import leaves location and unticked categories unchanged.

## Required before release (manual, real devices)
| # | Scenario | Pass condition |
|---|---|---|
| 1 | Compare prayer times for 10 cities x 3 methods against the official authority timetable | within 1 minute (document the exceptions); fix or document differences |
| 2 | Airplane mode, restart app | times and reminders unchanged, no network use |
| 3 | Schedule Start reminder 2 min ahead (adjust a +offset), lock screen, wait | notification within 60 s on Pixel/Samsung/Xiaomi (record results per device) |
| 4 | Doze: screen off 30+ min then reminder | delivered within tolerance, or Health screen shows the exact-alarm/battery warning |
| 5 | Reboot; update the APK; change time zone; change clock manually | Health "Next scheduled" matches the expected events within 1 min of the event |
| 6 | Revoke notification permission, then re-grant | no crash; Health shows warning; reminders resume after grant |
| 7 | Tap "I prayed" in notification and in app | later reminders for that prayer-day do not fire; Undo restores them |
| 8 | Global change after a per-prayer override | override fields unchanged; "Apply global to all" asks confirmation |
| 9 | Alarms: weekly, monthly, once, every-N, Hijri date, White Days, prayer-linked, clock, midnight-crossing (Isha +60) | each fires on the expected dates only |
| 10 | Export full profile (categories off/on), export 1 and 3 alarms, share via messenger, open on second device | type identified correctly, preview matches file, location absent |
| 11 | Import alarms with a duplicate | duplicate defaults to Skip; Keep both and Replace work; existing alarms untouched |
| 12 | Import full profile in Replace mode, then Undo | previous state fully restored, reminders rescheduled |
| 13 | Corrupt file, wrong format, huge file, newer minReaderVersion | rejected with a clear message and no change |
| 14 | Qibla on 3 phones vs a known reference direction | within about 5 degrees after calibration; phone without compass shows the fallback message |
| 15 | Arabic and English, RTL layout, large font | no clipped text or reversed controls |
| 16 | 24 h idle battery check (Settings > Battery) | app usage under about 1 percent; no foreground service; no location updates |
