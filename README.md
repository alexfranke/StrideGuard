# StrideGuard

**StrideGuard** is an Android safety companion for solo runners. Before heading out for a run, tap **Start Monitoring** — StrideGuard tracks your movement in the background using your phone's motion sensors and GPS while you use music or fitness apps. If you stop moving unexpectedly for longer than your configured idle timer, StrideGuard sounds a silent-override alarm to alert you or anyone nearby and **automatically sends an emergency text message** with your GPS coordinates and a clickable Google Maps pin link to your emergency contacts.

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/monitor_active.jpg" alt="Active run monitoring with Live Stats, Slide to Stop, and OpenStreetMap route" width="195"/><br/><sub><b>Active Run &amp; Live Stats</b></sub></td>
    <td align="center"><img src="docs/screenshots/monitor_alert.jpg" alt="Triggered emergency alert with inactive timer and one-tap False Alarm cancel button" width="195"/><br/><sub><b>Alert &amp; False Alarm Cancel</b></sub></td>
    <td align="center"><img src="docs/screenshots/contacts_actions.jpg" alt="Emergency contacts and preconfigured auto-SMS and alarm actions" width="195"/><br/><sub><b>Contacts &amp; Actions</b></sub></td>
    <td align="center"><img src="docs/screenshots/settings_lockscreen.jpg" alt="Idle timer, alarm settings, dark mode, and lock screen diagnostics" width="195"/><br/><sub><b>Settings &amp; Lock Screen</b></sub></td>
  </tr>
</table>

---

## Prebuilt APK Download (Easiest Way to Install)

If you just want to install StrideGuard on an Android phone without compiling code:

- **Direct APK download:** [`releases/StrideGuard.apk`](releases/StrideGuard.apk) *(tap the link on GitHub, then tap **Download** / **View raw**)*
- **Automated CI builds:** Every update pushed to this repository also builds a fresh APK under the **Actions → Build Android APK → Artifacts** section.

> **Important Android 13+ Note (`SEND_SMS` Restricted Settings):** Because this app is installed directly from an APK rather than the Google Play Store, Android 13+ locks the **SMS** permission under *Restricted Settings* until you unlock it once. See the **[`SEND_SMS` Restriction & Installation Guide](#send_sms-restriction--why-installation-requires-extra-steps)** below so automatic texting works properly.

---

## Key Features

- **Real-Time Motion Detection:** Fuses accelerometer, gyroscope, and step detector sensors so StrideGuard works reliably in your hand, pocket, or armband—even with the screen turned off.
- **Unattended Emergency Auto-SMS:** Automatically dispatches an SMS via your cellular SIM when your idle timer expires—no "tap to send" confirmation required if you are incapacitated.
- **Clickable Maps Link & Street Map Snapshot:** Texts pure GSM-7 GPS coordinates plus a clickable `maps.google.com` pin link, and can generate/share a street-map snapshot image (powered by OpenStreetMap) showing your route and stop location.
- **Silent-Override Stationary Alarm:** Emits a repeating buzzer or alarm ringtone every 5–20 seconds on Android's **Alarm** audio stream (overriding silent/vibrate ringer mode) until movement resumes or you reset the timer.
- **Live Run Telemetry & Cycling Live Stats:** Large-font **Live Stats** panel that cycles on tap between **Distance** (`mi` / `km`), **Average Pace** (`min/mi` & `min/km`), **Average Speed** (`mph` & `km/h`), and **Run Time** (elapsed + total stationary), plus an OpenStreetMap street-map background on the live GPS route.
- **Accidental-Stop Protection & Run Stitching:** Tactile **Slide to Stop** slider prevents stopping a run by accident while locking the screen, and **Stitch Last 2** merges accidentally split sessions (repairing elapsed time and bridging the straight-line GPS gap).
- **One-Tap False Alarm Cancellation:** After an alert fires, send a **"False Alarm — Send 'I'm Okay' Text"** SMS from either the Monitor screen or the lock-screen notification without opening your messaging app.
- **Optional Webhook Alerts:** Supports instant background HTTPS webhooks (e.g., [`ntfy.sh`](https://ntfy.sh)) alongside SMS.
- **Energy-Efficient & Private:** Batched low-power motion sensors, configurable GPS polling, dark mode toggle, and 100% local on-device storage (contacts, run logs, and settings never leave your phone except when sending an alert).

---

## `SEND_SMS` Restriction & Why Installation Requires Extra Steps

Two separate Android restrictions affect how StrideGuard must be installed and granted permissions:

### 1. Why StrideGuard Is Distributed via GitHub APK (Google Play Policy)
Google Play heavily restricts the `android.permission.SEND_SMS` permission to default messaging apps unless an app receives a narrow policy exception. Most non-SMS apps are forced to open a messaging composer where the user must manually press **Send**. For an unconscious or injured runner, requiring a manual tap defeats the purpose of the app—so StrideGuard uses direct background `SEND_SMS` (plus `READ_PHONE_STATE` for carrier SIM verification) and is shared directly as an installable APK and open-source project on GitHub.

### 2. Android 13–16 "Restricted Settings" for Sideloaded APKs
When you install an `.apk` file directly on **Android 13, 14, 15, or 16** (from a browser, Files app, or GitHub instead of Google Play), Android automatically restricts sensitive permissions like **SMS** and displays a **"Restricted setting — For your security, this setting is currently unavailable"** notice if you try to toggle SMS on normally.

**How to unlock SMS permission after installing the APK:**
1. Open your phone's **Settings → Apps → See all apps → StrideGuard**.
2. Tap the **⋮** (three-dot menu) in the **top-right corner** and select **Allow restricted settings**.
3. Confirm with your fingerprint, face unlock, or PIN.
4. Go to **Permissions** inside StrideGuard's app info page and set:
   - **SMS:** Allow
   - **Phone:** Allow *(required by many US/global carriers during background SMS dispatch)*
   - **Location:** Allow all the time *(recommended so GPS continues when the screen turns off)* or While using the app
   - **Notifications:** Allow

*(Tip for power users: Installing the APK from a computer via USB using `adb install releases/StrideGuard.apk` automatically bypasses Android's Restricted Settings lock.)*

---

## How to Install on an Android Phone

1. **Download the APK:** On your Android phone, open [`releases/StrideGuard.apk`](releases/StrideGuard.apk) in GitHub and tap **Download** / **View raw**.
2. **Install the file:** Open your Downloads / Files app and tap `StrideGuard.apk`. If prompted that your browser/Files app isn't allowed to install unknown apps, tap **Settings** → enable **Allow from this source**, then go back and tap **Install**.
3. **Unlock `SEND_SMS` (Android 13+):** Follow the **4-step Restricted Settings unlock** above so background texting is enabled.
4. **Disable Aggressive Battery Killing (Recommended):** In **Settings → Apps → StrideGuard → App battery usage**, choose **Unrestricted** so Android doesn't pause GPS or sensor tracking during long runs.
5. **Check Alarm Volume:** Ensure Android's **Alarm volume** slider is turned up in your phone's Sound settings so the silent-override buzz is audible when the ringer is muted.

---

## How to Use StrideGuard

1. **Set Up Emergency Contacts (`Contacts` tab):**
   - Tap **Add** and enter your contact's name, mobile phone number (10-digit like `9195551212` or 11-digit like `19195551212` / `+19195551212`), and custom emergency message.
   - Ensure **Auto-Send Background SMS** is enabled.
   - Tap **Send Test Auto-SMS** to immediately send a real test text and verify carrier delivery before your first run.
   - Tap **Test Buzz** and **Map Preview** to verify audio and GPS street-map rendering.
2. **Tune Your Timers (`Settings` tab):**
   - Set **Stationary Idle Limit** (e.g., 1–3 minutes) — how long you can remain still before emergency alerts fire.
   - Choose **Alarm Buzz Interval** (e.g., every 10s), **Alarm sound type** (Buzzer, System Alarm Ringtone, or Vibrate Only), **Motion Sensitivity**, **Energy Efficiency Mode**, and **Dark Mode**.
3. **Start Your Run (`Monitor` tab):**
   - Tap **Start Monitoring** and open your usual music or fitness app.
   - Tap the **Live Stats** card mid-run to cycle between **Distance** (`mi` / `km`), **Average Pace**, **Average Speed**, and **Run Time**.
   - If you pause longer than the grace period, the alarm will buzz/sound every few seconds until you start moving again or tap **I'm Okay — Reset Timer**.
   - If the full idle timer expires, StrideGuard automatically sends your emergency SMS (plus any configured webhooks) and displays a one-tap **False Alarm — Send 'I'm Okay' Text** button to cancel.
   - Drag the **Slide to Stop** bar across when you finish your run. If you accidentally split a run, tap **Stitch Last 2** above **Recent Monitored Runs** to combine the last two entries.
4. **Check Lock Screen Display (`Settings` tab → Lock Screen Display):**
   - View live diagnostic status for app notifications, the active run monitor channel, and phone lock-screen settings, and tap **Post Test Lock Screen Card** to verify visibility below your lock-screen clock.

---

## Project Organization

```text
.
├── .github/workflows/build-apk.yml   # GitHub Actions CI workflow to test & build APK artifacts
├── docs/screenshots/                 # Dark-mode app preview screenshots shown above
├── releases/
│   └── StrideGuard.apk               # Prebuilt installable Android APK (Version 1.3, Build 6)
├── app/
│   ├── build.gradle.kts              # App Gradle build configuration & dependencies
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml   # Permissions, foreground service, SMS receiver, FileProvider
│       │   ├── java/com/example/
│       │   │   ├── MainActivity.kt               # Navigation shell, permission flows & lock-screen flags
│       │   │   ├── data/                         # Room DB (v2 migration), repositories & DataStore settings
│       │   │   ├── monitor/                      # LocationHelper, AlarmBuzzer, AlertDispatcher, OSM tiles, Stitcher, LiveStats, Diagnostics
│       │   │   ├── service/RunMonitorService.kt  # Background foreground service for sensors, GPS & alert timers
│       │   │   └── ui/                           # ViewModel, Material 3 theme, components & Monitor/Contacts/Settings/About screens
│       │   └── res/                              # Drawables, adaptive launcher icons, fonts, strings & XML configs
│       └── test/java/com/example/StrideGuardLogicTest.kt  # Core unit tests
├── build.gradle.kts                  # Root Gradle build script
├── gradle/libs.versions.toml         # Version catalog
└── settings.gradle.kts               # Gradle project settings (StrideGuard)
```

---

## Version History

> *Keep this table and changelog updated whenever `versionCode` / `versionName` changes in `app/build.gradle.kts`.*

### Version 1.3 (Build 6) — *Current*
- Added **Slide to Stop** horizontal slider during active monitoring to prevent accidental run stops when locking the screen.
- Added **Stitch Last 2** in **Recent Monitored Runs** with a preview dialog showing elapsed gap time and straight-line (Haversine) GPS bridge distance for consecutive runs.
- Upgraded Room database to schema **v2** (`MIGRATION_1_2`) to save run end times and start/end GPS coordinates while preserving existing run history.
- Renamed `"Paused"` to **`"Stationary"`** in run history entries to clarify it represents total cumulative stationary time detected during the run.
- Expanded the large-font spotlight into a tappable **Live Stats** card that cycles between **Distance** (`mi` / `km`), **Average Pace** (`min/mi` & `min/km`), **Average Speed** (`mph` & `km/h`), and **Run Time** (elapsed + total stationary).
- Added unit tests for `RunHistoryStitcher` and `LiveStatsCalculator`.

### Version 1.2.2 (Build 5)
- Fixed Android 12–16 classifying the run monitor notification channel as **Silent** (which hides it from lock screens by default) by switching to a fresh non-silent channel (`strideguard_monitor_v4`) while keeping live updates quiet via `setOnlyAlertOnce(true)`.
- Added live **Lock Screen Diagnostics** inside **Settings → Lock Screen Display** checking app notification permission, channel importance/visibility, and system lock-screen settings, plus direct **Channel Settings** and **Lock Screen** shortcut buttons.

### Version 1.2.1 (Build 4)
- Removed `setSilent(true)` on the active monitoring notification builder and added a crisp monochrome shield vector notification icon (`ic_notification_shield`) for lock-screen clarity.
- Added re-check of `POST_NOTIFICATIONS` permission on resume and a **Post Test Lock Screen Card** diagnostic button in **Settings → Lock Screen Display**.
- Hardened `setShowWhenLocked` flag management across activity creation and resume while monitoring.

### Version 1.2 (Build 3)
- Fixed ~2× GPS distance over-counting by switching from simultaneous multi-provider streams (`Fused` + `GPS` + `Network`) to a single primary `FusedLocationProvider` stream (with native GPS fallback on failure) plus monotonic timestamp, accuracy, jitter, and speed filtering.
- Added public silent lock-screen monitoring notification (`BigTextStyle`), over-lock-screen wake display, and a large-font Spotlight panel highlighting **Distance** while moving or **Total Inactive Time** when stationary/alerted.
- Added cached OpenStreetMap street map tiles behind the **Live GPS Route** card (`OsmMapTileCache`).
- Added one-tap **False Alarm — Send 'I'm Okay' Text** button on the Monitor screen and **False Alarm** action on the notification.

### Version 1.1 (Build 2)
- Fixed `getGroupIdLevel1` `SecurityException` during background `SEND_SMS` by declaring and requesting `READ_PHONE_STATE` alongside `SEND_SMS` with `SmsManager` fallback handling.
- Added real OpenStreetMap street-tile rendering to map snapshots and improved GPS lock acquisition (`LocationHelper`).
- Fixed Google Maps URL clickability in emergency SMS texts (`https://maps.google.com/maps?q=lat%2Clon` using pure GSM-7 ASCII).
- Added **About** screen with author, copyright, website (`www.theFrankes.com`), and dynamic version/build info; replaced mipmap image with a vector emblem to fix About tab crash.
- Added `README.md`, prebuilt `releases/StrideGuard.apk`, and GitHub Actions APK workflow with automatic `debug.keystore` generation fallback.

### Version 1.0 (Build 1)
- Initial release of **StrideGuard**: background motion monitoring, dual `mi`/`km` GPS tracking, configurable idle timer, silent-override repeating alarm (buzzer, alarm ringtone, vibrate-only), emergency contacts & automatic background `SEND_SMS` + optional webhook alerts, local Room run history, dark mode, and energy-efficiency mode.

---

## Building From Source (Developers)

Requirements: **JDK 17+** and **Android SDK (API 36)** (or Android Studio).

1. **Ensure a debug signing keystore exists** (required once after cloning if `debug.keystore` is not present):
   ```bash
   if [ -f debug.keystore.base64 ]; then
     base64 -d debug.keystore.base64 > debug.keystore
   else
     keytool -genkeypair -v -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
   fi
   ```
2. **Run core unit tests:**
   ```bash
   ./gradlew :app:testDebugUnitTest --tests com.example.StrideGuardLogicTest
   ```
3. **Build a fresh debug APK:**
   ```bash
   ./gradlew :app:assembleDebug
   ```
   The compiled APK will be output to `app/build/outputs/apk/debug/app-debug.apk`.
4. **Install directly via ADB (bypasses Android 13+ Restricted Settings):**
   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

---

## Author & License

- **Author:** A. Franke
- **Website:** [www.theFrankes.com](https://www.theFrankes.com)
- **Copyright:** Copyright © 2026 A. Franke ([www.theFrankes.com](https://www.theFrankes.com)). All rights reserved.
