# Barcode Alarm App (Kotlin + Jetpack Compose)

A clean, beginner-friendly native Android alarm app where the **only way to turn off the ringing alarm is to scan the exact product barcode or QR code you saved during setup**.

## Features

1. **Setup Screen ([`SetupScreen.kt`](app/src/main/java/com/example/barcodealarm/ui/SetupScreen.kt))**
   - Pick an alarm time using Material 3 `TimePicker`.
   - Scan any existing product barcode (EAN-13, UPC-A, Code 128, etc.) or QR code using **CameraX + Google ML Kit Barcode Scanning** (works offline).
   - Saves your time and wake-up key locally with `SharedPreferences`.
   - Includes a **Test Alarm in 5 Seconds** button so you can verify the full lock-screen + loud sound + barcode unlock flow immediately.
2. **Unstoppable Alarm Screen ([`AlarmActivity.kt`](app/src/main/java/com/example/barcodealarm/ui/AlarmActivity.kt))**
   - Triggered reliably with `AlarmManager.setAlarmClock()` and a foreground service ([`AlarmService.kt`](app/src/main/java/com/example/barcodealarm/alarm/AlarmService.kt)).
   - Wakes up the locked screen via `USE_FULL_SCREEN_INTENT`, `showWhenLocked`, and `turnScreenOn`.
   - Cranks `STREAM_ALARM` to maximum volume, plays a looping alarm sound with `USAGE_ALARM` (overrides silent mode), and runs a strong looping vibration pattern.
   - **No dismiss button, no snooze button, and the Back button is blocked.**
   - Restores your original alarm volume once unlocked.
3. **Barcode Unlock ([`BarcodeScannerView.kt`](app/src/main/java/com/example/barcodealarm/ui/components/BarcodeScannerView.kt))**
   - Shows a live camera preview immediately on the ringing screen (with a flashlight toggle for dark bedrooms).
   - Wrong barcodes flash red feedback and keep the alarm ringing.
   - Only stops the alarm and closes the screen when the camera scans the **exact** saved barcode.
4. **Permissions & Battery Saver Reliability ([`PermissionHelper.kt`](app/src/main/java/com/example/barcodealarm/alarm/PermissionHelper.kt))**
   - Declares `SCHEDULE_EXACT_ALARM`, `USE_FULL_SCREEN_INTENT`, `WAKE_LOCK`, `VIBRATE`, `CAMERA`, `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `RECEIVE_BOOT_COMPLETED`, and `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` in [`AndroidManifest.xml`](app/src/main/AndroidManifest.xml).
   - Provides clear in-app buttons and live green/amber status badges for Camera, Notifications, Exact Alarms, Full-Screen Intent, and ignoring Battery Optimization.

## Project Structure

```text
app/src/main/
├── AndroidManifest.xml                  # Permissions + Activity/Service/Receiver setup
├── res/                                 # App name, theme, launcher icon
└── java/com/example/barcodealarm/
    ├── MainActivity.kt                  # App entry point (redirects if alarm is ringing)
    ├── data/
    │   └── AlarmPreferences.kt          # Saves time, barcode key, enabled state, volume
    ├── alarm/
    │   ├── AlarmMath.kt                 # Next trigger time, barcode matching, formatting
    │   ├── AlarmScheduler.kt            # Schedules/cancels exact AlarmClock alarms
    │   ├── AlarmReceiver.kt             # Starts AlarmService & reschedules after reboot
    │   ├── AlarmService.kt              # Foreground service: max volume, vibrate, wakelock
    │   └── PermissionHelper.kt          # Checks permissions & opens Android Settings pages
    └── ui/
        ├── SetupScreen.kt               # Time picker, barcode setup, permissions, arm button
        ├── AlarmActivity.kt             # Unstoppable full-screen ringing + barcode scanner
        ├── components/
        │   └── BarcodeScannerView.kt    # Reusable CameraX + ML Kit scanner + torch button
        └── theme/
            └── Theme.kt                 # Dark Material 3 color palette
```

## Install Directly on Your Phone (No PC Required)

Download the latest APK from this repository's [**Releases**](https://github.com/kiko66226-tech/barcode-alarm-app/releases/latest) page on your Android phone (Android 8.0 / API 26 or newer), open the downloaded `barcode-alarm-v1.0-debug.apk`, and allow installs from your browser if prompted.

## How to Run

1. Open this folder in **Android Studio** (Koala / Ladybug or newer).
2. Let Gradle sync automatically (uses the included Gradle Wrapper `8.8` and Version Catalog [`gradle/libs.versions.toml`](gradle/libs.versions.toml)).
3. Connect an **Android phone (Android 8.0 / API 26 or newer)** — a real phone works best for testing camera barcode scanning, silent mode override, and lock-screen wake-up.
4. Click **Run** (`app`).
5. On the Setup Screen:
   - Tap all permission buttons until the badges turn green.
   - Tap **Scan Barcode / QR Code** and scan an item you keep in another room (e.g., toothpaste or coffee jar).
   - Pick a time and tap **Save & Arm Alarm**, or tap **Test Alarm in 5 Seconds** with that barcode ready!

## Build & Unit Tests from Command Line

```bash
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Troubleshooting

- **Alarm didn't ring on time:** Make sure **Exact Alarms** and **Ignore Battery Saver** are both enabled. Some manufacturers (Xiaomi/MIUI, Samsung, OnePlus, Huawei) have an extra *Autostart* or *Unrestricted battery* toggle in App Info.
- **No sound when Do Not Disturb is on:** Check your phone's DND settings and make sure **Alarms** are allowed to interrupt.
- **Can't stop a test alarm:** Always scan a barcode you actually have nearby before pressing **Test Alarm in 5 Seconds**. If you ever lose the item, you can force-stop the app from Android **Settings → Apps → Barcode Alarm → Force stop**.