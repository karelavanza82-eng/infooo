# Hoisly change status — 2026-12-03

This archive is a consolidated source tree based on the supplied Hoisly source and the earlier Glass Mode integration patch.

## Included
- Control Center reads the global Hoisly Liquid/Frosted mode from LauncherSettings.
- Lock Screen uses the same global Hoisly glass style/source.
- Round Control Center tiles now open a large Hoisly-glass detail dialog on long press.
- Connectivity-page/preset round tiles use the same long-press detail dialog.
- Dialog actions call the existing tile click handler for the primary toggle/action and the existing long-click handler for Android's advanced settings.

## Not verified / remaining limitations
- Gradle 9.8.1 could not be downloaded in this environment (`UnknownHostException: services.gradle.org`), so Kotlin compilation and APK generation were not possible.
- The large dialog is a shared generic action/detail surface. It does not yet provide bespoke advanced controls for every tile (for example torch intensity where supported, Wi-Fi network picker embedded inside Hoisly, or per-device Bluetooth controls). The advanced-settings action still opens the relevant Android settings surface.
- Brightness and volume are sliders rather than round tiles; bespoke long-press expanded panels for those sliders are not yet implemented in this archive.
- A normal third-party launcher cannot suppress Android's system Recents/gesture navigation or replace the secure Keyguard. The lock-screen Activity is still an above-keyguard visual layer; Android retains authority over authentication and system navigation. No unsupported overlay trick or accessibility force-close loop has been added.

Do not label this archive as a verified release APK. Run the project's GitHub Actions RELEASE workflow to compile and test it in an environment that can download Gradle dependencies, then address any reported failures.
