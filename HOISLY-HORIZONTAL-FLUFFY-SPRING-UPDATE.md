# Hoisly Horizontal Fluffy Spring Update

## Changes
- Replaced Control Center page gesture recognition from vertical to horizontal.
- Swipe left advances to the next Control Center page; swipe right returns to the previous page.
- Vertical gestures are passed through to vertically scrollable content and sliders remain gesture-exempt where marked.
- Replaced page transition with horizontal spring slide, scale-in/scale-out, and opacity transitions.
- Changed panel settle/open/close spring damping to allow controlled bounce rather than critically damped/no-bounce settling.
- Added a small visual scale overshoot during the first expansion stage.

## Source files changed
- `app/src/main/java/com/hoisly/launcher/controlcenter/PageSwipe.kt`
- `app/src/main/java/com/hoisly/launcher/controlcenter/ShadePanel.kt`
- `app/src/main/java/com/hoisly/launcher/controlcenter/ShadeController.kt`

## Verification
- ZIP structure and source edits generated.
- Android Gradle compilation and device animation tests have not been run in this environment.
