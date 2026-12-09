# HOISLY patch 2026-12-08

Status: written and reviewed by hand, NOT compiled (no Kotlin/Gradle in the editing environment). Build with
`./gradlew :app:assembleDebug` or the GitHub Actions workflow and test on the phone.

## 1. "Edit icon pack" in the long-press menu (per app)
- `ui/menu/MenuEntries.kt`, `ContextMenu.kt`: new menu row "Edit icon pack" on every app (just above "Remove App").
- `ui/settings/AppIconPackEditor.kt` (new): step 1 lists the icon packs installed on the phone; step 2 opens the chosen
  pack and shows ALL its icons (the one the pack made for this app first, searchable). Tap = icon of that app only.
  Back goes grid -> pack list -> close. "Kembalikan ikon asli" resets the app.
- `ui/icon/IconLoader.kt`: `packDrawableNames`, `packSuggestionFor`, `loadPackDrawable`, `applyPackDrawable`
  (stored as the app's custom icon, so it shows on home, dock, folders, search and library).
- `LauncherViewModel.iconPackEdit`, `HomeOverlays.kt`: opens the editor. The global picker in Settings is unchanged.

## 2. Folder
- Opening: `Motion.folderOpen()` (livelier spring with a soft overshoot, critically damped in Performance mode),
  icons unfold one after another (staggered) from their miniatures. All motion is in graphicsLayer lambdas (no
  recomposition per frame). Closing uses the old quick spring.
- Resize by hand: thick round-capped arc in the bottom-right corner of an open folder (`FolderResizeHandle`). Drag it
  to make the folder bigger/smaller live; saved once on release (`folders.width/height`). Limits widened to 240..520 x
  240..640 dp (clamped to the screen).

## 3. Widget stacks
- Auto change every 90 s while the home screen is visible and nobody touches it (`StackPagerState.autoAdvance`,
  wraps from the last widget to the first). Swiping up/down still works and restarts the wait.
- Stacking effect: the widget leaving sinks back (scale 0.92) and dims while the next one slides over it.

## 4. Sun / prayer / weather
- Sun widget: the big number is a COUNTDOWN, not a clock time. It was shown as "10.02" (= 10 h 02 m until the next
  sunrise, correct at 19:09) and was read as 10:02 in the morning. Now "10j 02m" (Indonesian) / "10h 02m".
- Prayer widget: after Isya the list switches to tomorrow's times with Imsak highlighted; passed prayers are dimmed;
  the small card now shows the countdown to the next prayer too.
- Weather: temperature, sky and day/night follow the hourly forecast of the place every minute (`Forecast.atNow`);
  forecast max age 30 -> 10 min and refreshed every 10 min while the launcher is open.
- Prayer maths (`SolarCalc`, Kemenag RI method) was re-checked against an independent NOAA implementation: same
  result within a minute, so it is unchanged.
