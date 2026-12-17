# StrideGuard

**StrideGuard** is an Android safety companion for solo runners. Before heading out for a run, tap **Start Monitoring** — StrideGuard tracks your movement in the background using your phone's motion sensors and GPS while you use music or fitness apps. If you stop moving unexpectedly for longer than your configured idle timer, StrideGuard sounds a silent-override alarm to alert you or anyone nearby and **automatically sends an emergency text message** with your GPS coordinates and a clickable Google Maps pin link to your emergency contacts.

---

## Prebuilt APK Download (Easiest Way to Install)

If you just want to install StrideGuard on an Android phone without compiling code:

- **Direct APK download:** [`releases/StrideGuard-v1.1.apk`](releases/StrideGuard-v1.1.apk) *(tap the link on GitHub, then tap **Download** / **View raw**)*
- **Automated CI builds:** Every update pushed to this repository also builds a fresh APK under the **Actions → Build Android APK → Artifacts** section.

> **Important Android 13+ Note (`SEND_SMS` Restricted Settings):** Because this app is installed directly from an APK rather than the Google Play Store, Android 13+ locks the **SMS** permission under *Restricted Settings* until you unlock it once. See the **[`SEND_SMS` Restriction & Installation Guide](#send_sms-restriction--why-installation-requires-extra-steps)** below so automatic texting works properly.

---

## Key Features

- **Real-Time Motion Detection:** Fuses accelerometer, gyroscope, and step detector sensors so StrideGuard works reliably in your hand, pocket, or armband—even with the screen turned off.
- **Unattended Emergency Auto-SMS:** Automatically dispatches an SMS via your cellular SIM when your idle timer expires—no "tap to send" confirmation required if you are incapacitated.
- **Clickable Maps Link & Street Map Snapshot:** Texts pure GSM-7 GPS coordinates plus a clickable `maps.google.com` pin link, and can generate/share a street-map snapshot image (powered by OpenStreetMap) showing your route and stop location.
- **Silent-Override Stationary Alarm:** Emits a repeating buzzer or alarm ringtone every 5–20 seconds on Android's **Alarm** audio stream (overriding silent/vibrate ringer mode) until movement resumes or you reset the timer.
- **Live Run Telemetry:** Displays real-time Moving / Stationary status, elapsed time, time since movement was last detected, previous & total stationary duration, and distance traveled in both **miles** and **kilometers**.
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

*(Tip for power users: Installing the APK from a computer via USB using `adb install releases/StrideGuard-v1.1.apk` automatically bypasses Android's Restricted Settings lock.)*

---

## How to Install on an Android Phone

1. **Download the APK:** On your Android phone, open [`releases/StrideGuard-v1.1.apk`](releases/StrideGuard-v1.1.apk) in GitHub and tap **Download** / **View raw**.
2. **Install the file:** Open your Downloads / Files app and tap `StrideGuard-v1.1.apk`. If prompted that your browser/Files app isn't allowed to install unknown apps, tap **Settings** → enable **Allow from this source**, then go back and tap **Install**.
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
   - If you pause longer than the grace period, the alarm will buzz/sound every few seconds until you start moving again or tap **I'm Okay — Reset Timer**.
   - If the full idle timer expires, StrideGuard automatically sends your emergency SMS (plus any configured webhooks) and updates the notification with carrier delivery confirmation.
   - Tap **Stop Monitoring** when you finish your run.

---

## Project Organization

```text
.
├── .github/workflows/build-apk.yml   # GitHub Actions CI workflow to test & build APK artifacts
├── releases/
│   └── StrideGuard-v1.1.apk          # Prebuilt installable Android APK (Version 1.1, Build 2)
├── app/
│   ├── build.gradle.kts              # App Gradle build configuration & dependencies
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml   # Permissions, foreground service, SMS receiver, FileProvider
│       │   ├── java/com/example/
│       │   │   ├── MainActivity.kt               # Navigation shell, permission flows & lifecycle hooks
│       │   │   ├── data/                         # Room DB entities/DAO, repositories & DataStore settings
│       │   │   ├── monitor/                      # LocationHelper, AlarmBuzzer, AlertDispatcher, OSM MapSnapshotGenerator, SmsSentReceiver
│       │   │   ├── service/RunMonitorService.kt  # Background foreground service for sensors, GPS & alert timers
│       │   │   └── ui/                           # ViewModel, Material 3 theme, Monitor/Contacts/Settings/About screens
│       │   └── res/                              # Drawables, adaptive launcher icons, fonts, strings & XML configs
│       └── test/java/com/example/StrideGuardLogicTest.kt  # Core unit tests
├── build.gradle.kts                  # Root Gradle build script
├── gradle/libs.versions.toml         # Version catalog
└── settings.gradle.kts               # Gradle project settings (StrideGuard)
```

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
