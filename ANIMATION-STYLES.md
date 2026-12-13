# Hoisly app open/close animation

There is exactly one app open/close animation: **HOISLY SIGNATURE** (`ui/home/AppTransition.kt`).
The HIOSLY 1 / 2 / 3 picker, the `appAnimationStyle` setting and its setter were removed.
The stored key `app_animation_style` is deleted on first start (`LauncherSettings.migrateAppAnimationStyle`)
and is no longer part of look codes; old look codes that contain it simply ignore it.
Lock-screen unlock styles are separate and unchanged.

## Lock-screen unlock animation

There is exactly one unlock animation: **Hoisly iOS Unlock** (`ui/home/UnlockMotion.kt`), rebuilt from frame-by-frame
measurements of the reference recording (icons, widget and dock tracked across 30 fps frames).

- Lock half: ~180 ms exit (`lockFx`).
- Home half, icons and widgets: every element starts ~3x too big and shrinks to 1x around the CENTRE OF THE SCREEN
  (`UnlockMotion.elementFx`: own scale + translation of `(scale-1) * offset from screen centre`). All elements
  start together; the zoom time depends on how high the element sits (`elementDuration`): lower rows land first
  (~0.15-0.3 s), the top row last (~0.6-0.9 s), so the cascade runs bottom -> top and the top icons are "behind".
  Widgets use the same rule as icons.
- Home half, dock: no zoom. The whole `DockBar` (bar + icons) rises from below on a damped spring that overshoots
  slightly and settles (`UnlockMotion.dockOffsetPx`).
- Home is driven by one linear progress value 0..1 over `HOME_TOTAL_S` (1.05 s at default speed); every element
  derives its own time from it. The settings preview calls the same `UnlockMotion` functions.
