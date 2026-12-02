# Hoisly full feature update — 2026-12-02

This update extends the supplied Hoisly source archive. It keeps the existing native Kotlin/Compose app and does not replace the launcher or Dynamic Island implementation.

## Implemented in source

### Strip / landscape
- Control Center strip, Control Center master switch, and Recent Apps strip remain independently configurable.
- When Control Center is disabled, the panel is closed and its strip is not shown.
- Hidden strip windows now receive `FLAG_NOT_TOUCHABLE`; this is important because `View.GONE`/alpha alone is not a reliable input-region disable on all OEM builds.
- In landscape when the reveal gate is active, invisible strip windows are also made non-touchable until the user reveals the status bar.
- Landscape strip disabling remains a persisted preference and applies to both strip overlays.

### Control Center
- Existing persisted controls retained: panel scale, horizontal/vertical offsets, blur intensity, backdrop dim and background mode.
- Added panel opacity, large glass-card corner radius, and Auto/Blue/Green/Orange indicator color selection.
- Added a fourth Settings page to the portrait Control Center rail, so these controls are accessible inside Control Center rather than only in app Settings.
- Changes flow through the existing Compose state and preview live. Auto indicators use the wallpaper-derived Material You palette rather than a hard-coded purple accent.

### Status Bar
- Added persisted visibility toggles for Bluetooth, next alarm, connected headphones and VPN.
- Added live state collection for Bluetooth, AlarmManager next alarm, audio output devices and VPN transport.
- Cellular network label is no longer hidden merely because Wi-Fi is the default network; when Android provides a 4G/5G network type, it can appear alongside Wi-Fi.
- Existing Android permission checks remain authoritative. If Android/HiOS does not grant phone-state data, Hoisly leaves the network type unknown instead of inventing 4G/5G.

### Lock Screen
- Preset cards now have distinct visual previews over the currently selected/system wallpaper (iOS Glass, ColorOS V1/V2/V3 layouts).
- Added independently persisted clock style (`preset`, `glass`, `minimal`) and clock font selection, including applying font choices across the preset clock/header where supported.
- Date visibility, battery/weather widgets, music and notifications can be switched independently.
- Added Glass/Compact notification card style.
- The existing Android keyguard/PIN/pattern/biometric flow is preserved.
- Reduced the one-time SCREEN_ON fallback recheck from 250 ms to 120 ms. The normal immediate SCREEN_ON launch path is unchanged; absolute zero-delay launch is not guaranteed by Android/HiOS.

## Verification status

- Kotlin source parser check: no syntax-level `expecting` errors were reported for the edited files.
- Full Gradle compilation and unit tests were **not run successfully in this environment** because the Gradle 9.8.1 distribution download failed with `UnknownHostException: services.gradle.org`.
- Run GitHub Actions after uploading this source. Do not treat this archive as a verified release APK until the workflow completes successfully and the app is tested on-device.

## Device/OEM limits

Android may withhold exact mobile network type, alarm or Bluetooth state behind runtime permissions or OEM restrictions. Hoisly only displays data it can obtain. The landscape preference is a landscape/game safeguard; Android does not expose a universal reliable “currently gaming” signal for every game.
