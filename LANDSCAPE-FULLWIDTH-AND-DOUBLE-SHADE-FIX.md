# Landscape Control Center full width, no double shade, animation (v8)

Not build-verified (no Android SDK / Gradle here). Run: ./gradlew assembleDebug testDebugUnitTest

## Landscape full width (auto layout)
- New `CcLandscape.kt` (pure logic) packs the blocks of the chosen layout (music, connectivity, sliders, wide
  tiles, round tiles; same Edit-tiles assignment) into a 3-5 row grid over the whole screen width.
- New `LandscapeCanvas.kt` draws it. Tile icons / colours are unchanged. + and power sit in the top corners,
  the page rail stays on the right edge. Music / connectivity / settings pages are a centred column.
- Test: `CcLandscapeTest`.

## First swipe = Hoisly status bar, second = Control Center (games with the phone's status bar hidden)
- In landscape the swipe zone now starts at the very top edge (the "start below the edge" offset only applies
  in portrait), so the first swipe is ours, not the phone's transient system bar.
- The Hoisly status bar flag stays on while the shade is open.

## Double panel
- The phone's shade is dismissed much faster (attempts 40-130 ms apart, later ones only while it is still open).
- While taking over, the panel draws a short dark cover (~0.2 s) so the phone's shade is never seen under ours.

## Animation (light, GPU only)
- Programmatic open / close = eased tween (340 / 230 ms); finger release keeps the spring.
- Panel: scale 0.90 -> 1, slide down 56u, fade. Landscape tiles pop in with a small stagger.
- Only graphicsLayer is animated: no recomposition per frame.
