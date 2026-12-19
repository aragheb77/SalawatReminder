# Google Play compliance checklist (living document)

Legend: [V] verified against Google/Android documentation during Phase 1 research; [C] must be confirmed in Play Console / current policy text before release.

## Exact alarms
- [V] Android 14+: `SCHEDULE_EXACT_ALARM` is denied by default for newly installed apps targeting 13+ that are not calendar/alarm-clock apps.
- [V] Calendar/alarm-clock apps may use `USE_EXACT_ALARM` (auto-granted, not revocable). Play restricts it to those use cases; a Play Console permissions declaration (with a demo video of the core feature) is required.
- Decision (Phase 1): manifest declares `USE_EXACT_ALARM` (core feature = timed prayer reminders + user-defined alarms). The scheduler degrades to inexact `setAndAllowWhileIdle` if exact scheduling is unavailable.
- Fallback if Play rejects the declaration: swap to `SCHEDULE_EXACT_ALARM`, add an in-app screen that sends the user to `ACTION_REQUEST_SCHEDULE_EXACT_ALARM`, keep the existing degraded path. Only the manifest line and one onboarding screen change.
- Declare only ONE of them. Never ship an exact-alarm permission without the declaration.

## Location (implemented: coarse, on tap)
- [V] Policy requires a Play Console declaration to use `ACCESS_FINE_LOCATION`; the app should use coarse location or manual city selection. A "location button" scope is being introduced as recommended minimum for precise location (policy preview, effective date stated as Jan 27, 2027) [C: re-check].
- Implemented: `ACCESS_COARSE_LOCATION` only, one-shot read each time the app is opened while "Automatic location" is on (foreground only), or on tap; no background location; never exported. Declare it in the Play Console permissions/Data safety answers.
- Compass uses the rotation-vector sensor (no permission). `uses-feature` for compass and location are `required=false` so devices without them can still install.
- File sharing uses FileProvider and the system file picker: no storage permissions.

## Other items
- [C] Target API level: `targetSdk = 36` here; confirm the minimum required target for new apps/updates in Play Console at release time.
- [C] Upload an Android App Bundle (.aab); enable Play App Signing.
- [C] Data safety form: planned answer = no data collected or shared (no account, no analytics, no ads, no network). Re-check if any SDK is added.
- [C] Privacy policy URL: publish a short policy even for a no-collection app (stores local settings, optional location used on-device).
- [C] Content rating questionnaire; target audience 13+/all ages (not designed for children).
- [C] Store listing must not claim religious rulings as definitive; describe calculation methods as selectable conventions.
- [C] New personal developer accounts may need a closed-testing period with a minimum number of testers before production: check current requirement.
- No foreground service, no `MANAGE_EXTERNAL_STORAGE`, no SMS/contacts/photos permissions. File sharing will use the Storage Access Framework and `FileProvider`.
- `android:allowBackup="false"` for now (avoids restoring settings/location outside the import-review flow). Revisit in Phase 5.
