HOISLY — Home Setup Settings implementation

Behavior
- The Home Setup manager is a SettingsRoute.HomeSetups sub-page. Opening it uses the SettingsApp navigation stack and keeps the Settings activity in place.
- The old HomeActivity AlertDialog entry point and its intent extra have been removed.
- Saving records the complete LayoutData snapshot (pages, folders, widgets, Today widgets, dock, grid, and saved cell positions) and creates a local JPEG preview.
- The preview renderer draws the current system wallpaper, installed app icons and labels, folders, widget tiles, page indicators, and dock from the saved layout. It uses the same grid packing rules as the launcher.
- Existing setup records from the previous dialog implementation are migrated: their old dialog screenshots are replaced with previews rendered from each setup's own stored layout.
- Applying a setup updates the shared LayoutRepository, which is the launcher's source of truth, so the Home Screen observes and persists the restored layout.
- Deleting a setup removes both its metadata and preview image.

Files changed
- app/src/main/java/com/hoisly/launcher/data/HomeSetupStore.kt
- app/src/main/java/com/hoisly/launcher/data/HomeSetupPreviewRenderer.kt (new)
- app/src/main/java/com/hoisly/launcher/ui/settings/SettingsViewModel.kt
- app/src/main/java/com/hoisly/launcher/ui/settings/HomeSetupsScreen.kt
- app/src/main/java/com/hoisly/launcher/ui/home/HomeOverlays.kt
- app/src/main/java/com/hoisly/launcher/LauncherViewModel.kt
- app/src/main/java/com/hoisly/launcher/MainActivity.kt
- app/src/main/java/com/hoisly/launcher/SettingsActivity.kt

Verification
- Source-level changes are packaged. Gradle compilation could not be run in this environment because the Gradle 9.8.1 distribution is not cached and network access to services.gradle.org is unavailable. Do not treat this archive as a build-verified APK.
