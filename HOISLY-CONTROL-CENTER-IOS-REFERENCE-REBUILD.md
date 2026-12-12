# Control Center rebuilt like the reference video

## What changed
- **Layouts removed.** Hiosly 1-4 and the layout picker (`CcLayoutPickerActivity`, its manifest entry and the two settings
  entries) are gone. One layout is left (`CcLayout.Hiosly`); old saved names fall back to it and the new enum name also
  resets any old per-layout tile lists, so nobody keeps a stale arrangement.
- **Main page = the reference.** Left: Wi-Fi, Bluetooth, Cellular Data, AirDrop (Quick Share). Right: Now Playing with the
  brightness and volume sliders under it. Then four round shortcuts (rotation lock, camera, screen record, scan code) and
  three rows of wide tiles (Flashlight/Focus, Recognize Music/Personal Hotspot, Low Power Mode/Airplane Mode).
- **Wide tile restyled** (`IosPill`): stadium shape, glyph in a round badge, name + detected state line.
- **Detected states** (new `TileUi.detail`): Wi-Fi shows the SSID / "Not Connected" / "Off", Bluetooth shows
  "Connected" / "Not Connected" / "Off", Cellular Data shows the carrier or "Off". Other toggles show On / Off.
- **Swipe pages** (4 stops, swipe left/right or slide on the right rail): Main, Shortcuts, Connectivity, Settings.
- **Few defaults, room to grow.** Only the 14 tiles above ship by default. The Shortcuts page has 16 empty round slots and
  6 empty wide slots; the + button (top left, or the dashed + on that page) opens Edit tiles to fill them, apps included.

## Not verified
No Gradle/Kotlin toolchain here, so this was not compiled or run. Run the CI build before installing.

## Round 2: motion + lighter settings
- **Swipe follows the finger.** The pages are no longer swapped by `AnimatedContent` after you let go. `pagePos` tracks the drag
  1:1; the page on screen and its neighbour slide, shrink 8% and fade, the leaving page drifts slower (parallax). On release a
  spring (damping 0.80, stiffness 330) finishes the move, or returns if the swipe was too short. Rail taps use the same spring.
  Only the pages touched by the motion are composed. (`PageSwipe.kt`: new `onDrag` / `onSettle`; `ShadePanel.kt`.)
- **Tile press effect** (`GlassButton`, so wide tiles, round tiles and sliders' neighbours all get it): dips to 90% on touch,
  springs back with a small bounce on release, plus a soft white flash that fades out.
- **Settings lighter:**
  - new `GlassAppearance.lightScroll`, switched on by `GlasmioSettingsTheme`: no per-frame progressive blur (two AGSL passes)
    under the top bar; it fades to the page colour instead.
  - large title no longer uses an animated blur render effect (fade + scale only).
  - page push is a 280 ms slide with no fade, so no full-screen alpha layer while two pages are on screen.
  - To get the old look back, remove `lightScroll = true` in `GlasmioSettingsTheme.kt`.
- Not compiled or run here: build with CI and test on a device.
