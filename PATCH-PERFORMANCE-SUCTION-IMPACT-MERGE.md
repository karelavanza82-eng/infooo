# Performance mode: merged island, clean suction, downward impact

Files: `PerformanceIslandBlob.kt`, `PerformanceTimeline.kt` (+`rebound`, `snap`), `PerformanceShockwave.kt`, `PerformanceTimelineTest.kt`.

1. Island merge: the egg and the resting pill are now ONE outline (smooth union), one black fill, one rim. The glass
   never starts above the pill, so the pill no longer shows through / sticks out of the egg.
2. Suction: gentler transition zone (reach 0.26-0.62) and cap on vertical blur footprint -> far less vertical stretch, so
   no repeated / ghost icons.
3. Rainbow flare redrawn after the reference: thin arch, ~60% island width, blue/cyan core, red/orange ends, faint reflection.
4. Impact: after the release the area overshoots BELOW rest (negative pull, `PerformanceTimeline.rebound`) and settles
   to exactly 0. The travelling water ring was removed (not in the reference).
Not compiled/tested on a device here (no Gradle/SDK offline): run CI or `./gradlew :app:testDebugUnitTest`.

## v9
- Island: the real pill is hidden (IslandOverlay, graphicsLayer alpha) while the Performance oval draws; the oval is a real
  ellipse (`PerformanceTimeline.oval`), top included. No merged shape any more.
- Suction: soft white bloom now carries a little cyan/magenta/orange haze (AGSL `fringe`).
- Impact: white disc thrown out of the island (`discRadius`/`discAlpha`) with a faint RGB rim, plus a smooth round
  radial ripple (`ring`) and a stronger downward overshoot (`REBOUND_DEPTH` 0.30).
Not compiled here (no Gradle/SDK offline): run CI or `./gradlew :app:testDebugUnitTest`.

## v10
- Removed the white disc with RGB rim and the sine ripple (both made visible circular lines; not in the reference).
- Wave is transparent: one smooth lens band (`x * exp(-x^2)`), nothing drawn; icons swell ~18% gradually as it passes.
- Impact is ONE damped spring (`PerformanceTimeline.snap`, zeta 0.62, omega 13): ~8% overshoot, settles exactly at 0.

## v11
- Slower, softer impact: WAVE_MS 1100 -> 1800, spring zeta 0.66 / omega 8 (about 6% overshoot, trough at ~0.5 of the wave),
  last quarter eased to exactly 0 (no jump on the final frame), wave travel eased at both ends.

## v12 (final)
- Impact bounces exactly ONCE: snap(t) = (1 - 5t) * e^(-7t), eased to 0 at the end. Passes rest once, dips ~6%, creeps back, never crosses again (unit test asserts exactly 1 crossing).
- White bloom stronger and wider (radius 0.14..0.48 of the height, broad haze over the pulled area).
- Wave is still transparent but clearly visible as icons swelling ~28% while it passes (push 0.22 of the band width).
