# HOISLY SIGNATURE (single app animation)

Files changed: ui/home/AppTransition.kt (rewritten), ui/home/HomeScreen.kt, ui/home/HomeIcon.kt,
ui/settings/PreferenceScreens.kt, settings/LauncherSettings.kt, settings/SettingsState.kt.
Removed: ui/home/LaunchiiAppMotion.kt (only used by the old styles).
Untouched: LauncherViewModel.kt and MainActivity.kt (their launch / cancel / switch lifecycle is reused as is).

Motion (one progress value p drives everything, p = 0 on the icon, 1 = full screen):
- position: quadratic Bezier from the tapped icon centre to the screen centre (vertical first, horizontal later)
- size: p^1.3 (icon dips ~14%, then swells), height leads width slightly
- corner radius: 22.37% of the icon -> 36dp window corner, always capped to half the shorter side
- tilt: up to 5.5 deg toward the travel direction, zero at both ends
- opening uses a damped spring (stiffness 110, damping 0.88, 600 ms fixed, cubic Bezier (0.40,0,0.20,1), same for closing, independent of the speed slider);
  closing replays the same geometry backwards with a cubic Bezier (430 ms)
- the real tapped icon is painted on the card and dissolves as the card takes over; at p = 0 only the icon is visible
The app is started when the surface reaches 100% progress, i.e. card fully covering the screen (LauncherViewModel.appSurfaceNearFull), not after a fixed delay.
Origin: the bounds the icon reported with boundsInWindow() at tap time, minus the canvas' own window position.
The tapped HomeIcon hides only its own copy while the surface runs from exactly its bounds.
The overlay Canvas has no pointer handlers, so Home stays touchable; a second tap cancels the first surface
(shrinks it away) while the new one starts, via the existing switchAppTransition path.

Build verification: NOT run (no Gradle distribution / network in the authoring environment). Run the GitHub Actions build.

Update: speed setting works again. SignatureMotion.durationMs(base, speedPercent) scales only the duration
(30% = 600 ms, 100% ~ 290 ms, 0% ~ 710 ms); the shape of the motion and the "app starts when the card is full"
rule are identical at every speed. Default speed is 30%.
Recents: ShadeService.openTask keeps the picked card and backdrop opaque until the app window is in front
(accessibility event) or 1.5 s passed, then fades out; this removes the Home flash before the app appears.
