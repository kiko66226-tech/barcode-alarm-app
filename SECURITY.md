# Security Policy

## Supported Versions

Only the latest released version of Barcode Alarm receives security fixes.

| Version | Supported |
| --- | --- |
| Latest release | :white_check_mark: |
| Older releases / debug APKs | :x: |

## Reporting a Vulnerability

If you discover a security vulnerability in this project, **please do not open a public issue**.

Instead, report it privately using GitHub Security Advisories:

1. Go to the **Security** tab of this repository (`kiko66226-tech/barcode-alarm-app`).
2. Click **Report a vulnerability**.
3. Include a clear description of the issue, steps to reproduce, and potential impact.

If private vulnerability reporting is not yet enabled on the repository, please reach out to the maintainer privately through GitHub before disclosing details publicly.

We will acknowledge your report as soon as possible and work on a fix and coordinated release.

## Security Design Summary

- **Offline-first:** Barcode scanning uses the bundled Google ML Kit model and runs on-device without sending camera frames or barcode values to any server.
- **Private local storage:** Alarm settings and saved barcode keys are stored in app-private `SharedPreferences` (`Context.MODE_PRIVATE`).
- **Backups disabled:** `android:allowBackup="false"` prevents automatic cloud backups of app data.
- **No cleartext traffic:** `android:usesCleartextTraffic="false"` blocks unencrypted HTTP connections.
- **Minimal attack surface:** Only the main launcher activity (`MainActivity`) is exported (`android:exported="true"`). All other activities, services, and broadcast receivers are marked `android:exported="false"`.
- **Immutable intents:** All alarm `PendingIntent` instances use explicit component targets and `PendingIntent.FLAG_IMMUTABLE`.
- **Signed releases:** Official release APKs are built, minified with R8, verified with `apksigner`, and signed via GitHub Actions using secrets never committed to source control. Checksums (`*.sha256`) are attached to each GitHub Release.
