# Patch: close-into-island with the real app, softer/longer island stretch, new delete sound

- App close (island style): the real app picture (in-memory screenshot, `AppSnapshotStore`) shrinks, swings a bit to the
  right and turns a quarter turn (90 deg) into the island; the picture stays visible and only sinks into the island's
  black near the end (`drawIslandSuck` in `AppTransition.kt`). Apps that block screenshots fall back to the coloured card
  + icon, with the same motion. `CLOSE_ISLAND_MS` 540 -> 720.
- Snapshot source: `ShadeService.startAppSnapshots()` (accessibility `takeScreenshot`, every 0.8 s, only while the island
  close style is on, screen on + unlocked, another app in front). Downscaled to 1100 px, kept in memory only (3 frames).
- Island stretch (`SwallowFx`): widening 260 -> 440 ms, settle spring damping 0.72 -> 0.80 and stiffness 190 -> 110
  (rebound ~3.8% -> ~1.5%: faint but still visible, slower). `ISLAND_PULSE_LEAD_MS` 190 -> 360 so it peaks as the app lands.
  The status bar push follows the same value, so it is longer too.
- Keyboard: `kbd_ios_delete.wav` replaced with the delete hit cut from the reference video. Typing sound is unchanged.
- Not built here (no Gradle/network): build with the GitHub Actions workflow.
