# HOISLY — Video reference review and implementation status

Source video: `1001323064.mp4` (82.2 seconds, 576x1248, 26.47 fps)

## Observed interaction sequence

- 00:00–00:03: Full Control Center overview. Top status area; Wi-Fi and Bluetooth pills; large media card; vertical brightness and volume controls; quick tiles arranged in rows; page indicator.
- 00:04–00:10: Media player expands into a large artwork-led card. Shows artwork, app badge, title/artist, elapsed/total time, seek bar, shuffle/previous/play-pause/next/repeat actions, and media output.
- 00:12–00:18: Volume control expands into a dedicated vertical slider view with percentage and silent-mode indicator.
- 00:20: Control Center returns to the full tile layout.
- 00:25: Brightness expands into a dedicated vertical slider view with percentage, auto-brightness and dark-mode shortcuts.
- 00:30: Control Center returns; a second page of quick tiles is visible.
- 00:40: Edit screen shows Layout/Look tabs, Liquid/Frosted/Opaque appearance, wallpaper blur presets, number of tile rows, and icon-color choices.
- 00:50–01:00: The main tile layout and active/inactive states are shown again.

## Existing Hoisly implementation reused

- `controlcenter/ShadePanel.kt`: main shade, pages, brightness and media-volume sliders, settings page.
- `controlcenter/PresetCanvas.kt` and `CcPresets.kt`: tile composition and preset layout.
- `controlcenter/MediaPlayer.kt` and `MusicPageUi.kt`: media session, artwork, playback and expanded media UI.
- `controlcenter/Levels.kt`: real system brightness and media-volume operations.
- `controlcenter/Glass.kt`, `GlassKit.kt`: shared Hoisly glass surfaces and tile detail dialog.
- `ui/glass/*`: existing shared Liquid Glass engine.

## Change in this update

`controlcenter/Glass.kt` — improved the long-press tile detail dialog:
- Adds tile-specific explanatory text for Wi-Fi, Bluetooth, mobile data, airplane mode, hotspot, flashlight, DND, location, rotation, battery saver, eye comfort, silent mode, screen recording, screenshot, extra dim, and data saver.
- Uses action labels that describe the actual tile action rather than a generic label.
- Keeps all actions routed through the existing Tile/TileHost implementations; it does not add hidden APIs or claim unsupported system privileges.

## Important remaining work / verification

This update is an incremental integration pass, not a claim that every behavior in the video has been completed. The dedicated full-screen volume and brightness expansion interactions, expanded media player parity, edit-screen parity, full device-specific testing, and lock-screen lifecycle validation still require implementation and verification.

Build was attempted with `./gradlew :app:assembleDebug --offline`; it could not start because the wrapper distribution was not cached and the environment could not resolve `services.gradle.org` (`UnknownHostException`). No APK was generated. Use the repository's existing `.github/workflows/ci.yml` and `release.yml` on GitHub Actions for an online build and test run.
