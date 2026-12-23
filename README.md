# Noobian Family Guard

Android app for reviewing installed apps and flagging potentially unwanted software.

## Current MVP
- Scans installed non-system apps.
- Uses transparent heuristic signals: app identity, installer availability, and sensitive permission requests.
- Opens Android's system app-info page so a family member can review or uninstall an app.
- Posts a notification for newly installed apps whose package names contain common cleaner/booster terms.
- GitHub Actions builds a debug APK on pushes to `main`.

## Important limitations
This is a warning assistant, not antivirus software. Heuristics can produce false positives and cannot prove an app is malicious. The install receiver is best-effort and Android background restrictions vary by device. It does not read cellular-call audio, intercept SMS, block installs, or silently remove apps. Those capabilities require additional platform permissions, default-role status, managed-device enrollment, or are restricted by Android.

## Build
Run `gradle assembleDebug` with JDK 17 and Gradle 8.9. The APK is produced at `app/build/outputs/apk/debug/app-debug.apk`.
