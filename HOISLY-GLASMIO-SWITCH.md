# Glasmio switches everywhere

All on/off switches now use Glasmio's `GlasmioSwitch` (iOS 27 liquid-glass thumb: tap or drag).

- New modules copied from Glasmio 0.1.6: `glasmio-core`, `glasmio-glass`, `glasmio-icons`, `glasmio-ui`
  (Gradle files trimmed: no publishing, JVM 17, compileSdk 37). `scripts/` and `licenses/` are needed by `glasmio-icons`.
- `ui/settings/GlassSwitch.kt`: single wrapper (dark colors, empty backdrop, haptic on toggle).
- `IosSwitch` (settings rows, edit mode, status bar), `IslandSwitch` (island screens) and the Control Center
  tile-zoom switch all call `GlassSwitch`.
- Build needs: NDK 27.1.12297006, CMake 3.22.1 (for `glasmio-glass`) and `python3` (SF Symbol packaging).
- License: Glasmio is Apache-2.0 (see `LICENSE-GLASMIO`, `THIRD_PARTY_NOTICES-GLASMIO.md`).

## Settings in Glasmio's iOS style

- Settings app is wrapped in `GlasmioSettingsTheme` (dark, launcher accent). New module `glasmio-scaffold`
  (adds `androidx.navigation3`, `androidx.navigationevent` and miuix, all from google()/mavenCentral()).
- `SettingsPage` is now `GlasmioPinnedListPage`: large title that collapses into the glass bar, glass back button.
  Every sub screen gets it without changes. `SettingsCard`, section titles/footers, chevrons and icon tiles
  use Glasmio's grouped-list material and iOS metrics (52 dp rows, 17 sp titles, 30 dp icon tiles).
- `MainSettingsScreen`: four tabs in `GlasmioNavigationBarWithTrailingItem` (Main, Home, Appearance, More)
  plus the detached search button that opens `GlasmioFloatingSearch` over `settingsSearchEntries`.
- Files: `MainSettingsScreen.kt` (tabs + search), `SettingsTabDests.kt` (rows per tab),
  `SettingsSearchEntries.kt` (searchable entries, SF symbol names), `SettingsScaffold.kt`, `GlasmioSettingsTheme.kt`.
- Not converted yet: Keyboard theme card, update tile, donation card, and pickers/sheets inside sub screens
  still use the old launcher glass. The tab bar is shown on the main page only.
