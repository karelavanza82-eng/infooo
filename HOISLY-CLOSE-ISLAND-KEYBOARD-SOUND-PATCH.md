# Patch: app close rotation, softer wide island, status bar push, iOS keyboard sound

- App close: an app that was in landscape closes as the turned landscape card; it swings back upright
  together with the shrink (`AppOrientationHint`, `AppTransition.turnDeg`, `drawHoislySignature` / `drawIslandSuck`).
  The rotation is read from display rotation changes in `ShadeService` (needs the accessibility service on).
  The system's own rotation animation cannot be switched off from a normal app.
- Island swallow: the island now widens 60% sideways (`SwallowFx.STRETCH_X`), height almost unchanged, ease-in then a
  softly damped settle (damping 0.72). The widening starts 190 ms before the card arrives so it peaks as the card lands.
- Status bar: clock side slides left and icon side right with the widening (`SwallowFx.STATUS_PUSH_DP`).
- Keyboard sound: old click/delete/return files removed (the click file held two clicks ~100 ms apart = the "double").
  The system key sound fallback is gone and the view's own sound effect is off. Put the iOS sounds in
  `keyboard/src/main/res/raw/` as `kbd_ios_click.wav`, `kbd_ios_delete.wav`, `kbd_ios_return.wav`
  (optional `kbd_ios_click2.wav`, `kbd_ios_click3.wav`). Sounds cut from the user-supplied Sound-Keyboard-Hoisly.zip (one tek for typing, one tuk for delete; space/return reuse the tek).
- Not built or run here (no Gradle/network).
