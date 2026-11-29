# Hoisly patch work — 2026-11-29

## Included source changes
- Added an in-Control-Center `Add a Control` entry point on the main shade page. It opens a searchable in-place dialog with System controls and installed Apps; selecting one writes the tile layout immediately. App entries use the existing `app:<package>` AppTile implementation.
- Narrowed the accessibility swipe catcher from a full-width top strip to an 88dp centered, 32dp-high transparent hit target at the configured trigger position. This reduces the amount of the app surface intercepted by the gesture layer.
- Expanded persisted layout sanitation to allow up to 5 highlight IDs and 15 grid IDs; the main portrait tile area now renders up to 15 round tiles across four rows.
- Removed bundled Hoisly icon-pack cards from the icon-pack picker; the picker now lists only discovered installed third-party packs.

## Important verification limits / remaining work
- A Gradle/Kotlin Android build could not be run in this environment: the Gradle wrapper attempted to download Gradle 9.8.1, but network DNS access to services.gradle.org is unavailable. No APK was built or runtime-tested.
- The current Control Center rendering code still visually places only the first two highlight tiles beside the sliders. The persistence layer accepts five, but the full five-large-tile layout/editor interaction is not complete and should not be treated as finished.
- The existing photo-widget flow already copies the selected URI into Hoisly private storage and updates the placed widget. No separate MediaStore/gallery export behavior was changed in this patch.
- The swipe catcher is now a narrow centered hit target; device testing is still required to tune its location/size and confirm that all OEM gesture/navigation areas behave correctly.
