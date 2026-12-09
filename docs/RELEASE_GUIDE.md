# From this repo to Google Play

1. **First build.** Push to GitHub (the included workflow builds and runs unit tests with Gradle 8.11.1 and uploads a debug APK), or open in Android Studio and sync. Fix any compile error shown; versions in the Gradle files were chosen without network access.
2. **Identity.** Change `applicationId` in `app/build.gradle.kts` (it is permanent once uploaded). Replace the icon in `res/drawable/ic_fg.xml` with final artwork if desired.
3. **Test** with `docs/TEST_PLAN.md` on at least 3 real devices (include one Xiaomi/Huawei/Oppo-class and one Samsung). Record results.
4. **Signing.** Create an upload keystore (`keytool -genkeypair -v -keystore upload.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000`), back it up safely, create `keystore.properties` (storeFile, storePassword, keyAlias, keyPassword) in the repo root, and never commit either file. Enroll in Play App Signing.
5. **Build the bundle:** `gradle :app:bundleRelease` -> `app/build/outputs/bundle/release/app-release.aab`.
6. **Play Console.** Create the app; complete: Data safety (no data collected/shared, per `docs/PLAY_COMPLIANCE.md`), privacy policy URL (`docs/PRIVACY_POLICY.md` hosted publicly), content rating, target audience (not children), ads declaration (no ads), store listing (`docs/STORE_LISTING.md`), and the **exact alarm permission declaration** with a short screen recording of reminders/alarms working.
7. **Testing track.** Upload to Internal testing first, then Closed testing. Check the current Play requirements for new developer accounts (a minimum tester count and duration may apply) before applying for production.
8. **Production** after the above is clean. Keep versionCode increasing for every upload.
