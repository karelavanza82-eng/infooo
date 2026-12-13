# HOISLY PIN → Home animation reconstruction

## Source inspection

This patch is based on `1001323195.mp4` (576×1024, 30 fps, 15.83 s) and the supplied `infooo-main` source.

The project already contains the main integration path:

- `lockscreen/HoislyPinGate.kt`: PIN entry, verification, dot/key feedback and PIN-surface exit.
- `lockscreen/LockScreenRoot.kt`: displays the existing PIN gate and forwards successful verification to the existing unlock action.
- `lockscreen/LockScreenActivity.kt`: requests Android keyguard dismissal and runs the lock-side exit only after the system reports success.
- `lockscreen/UnlockHandoff.kt`: one-shot handoff between the lock-screen and launcher activities.
- `ui/home/UnlockMotion.kt`: shared lock/home motion curve.
- `ui/home/HomeScreen.kt`: consumes the handoff and animates the real launcher composition.
- `ui/home/HomePageParts.kt`, `HomeIcon.kt`, `HomeWidget.kt`, and `DockBar.kt`: real launcher entries and dock.

No authentication bypass, replacement Home Screen, screenshot-based UI, new activity, or lock-screen redesign was introduced.

## Reference observations

The clip contains an introductory forest-wallpaper demonstration and then a separate phone demonstration. The relevant PIN-to-home segment is the latter. The white explanatory caption across the middle is an edit overlay, not launcher UI, and is excluded.

| Approx. time | Observed state | Evidence / limitation |
|---|---|---|
| 0.00–1.50 s | Introductory lock-style wallpaper and clock | Not the PIN-to-home sequence. |
| 1.50–4.30 s | Intro/demo graphic elements appear over the forest wallpaper | Decorative demonstration; not a real HOISLY layout. |
| 4.30–6.50 s | Graphic transition / title card | Excluded from UI reconstruction. |
| 6.50–7.40 s | Second phone demonstration appears with its wallpaper and large clock | The phone image is upside down in the supplied edit. |
| 7.40–13.30 s | PIN interface remains visible over the same wallpaper | Circular touch/indicator elements are visible; keypad labels and authentication result are not legible. |
| 13.30–14.20 s | PIN elements recede and the first large rectangular Home elements begin entering from the upper area | Approximate timing; caption obscures part of the central composition. |
| 14.20–15.83 s | Two large rectangular elements and four smaller tiles settle into a two-row composition | The clip ends before a complete app-icon grid or dock can be seen. |

## Motion implementation in this patch

The supplied project already had a shared spring-driven unlock progress and a centre-out stagger for actual widgets and app/folder icons. The patch extends that same per-item motion with:

- Per-item alpha ramp-in.
- A small upward starting offset that settles to the real layout position.
- Existing per-item scale and blur retained.
- Existing centre-out delay retained for each real widget/icon.
- Existing dock delay retained; dock icons continue to use the last grid row as their stagger position.

The wallpaper continues to use the existing wallpaper layer and existing bitmap/system wallpaper source. No user widget, app, folder, dock or wallpaper configuration is changed.

## Timing notes

The clip gives a long static PIN hold followed by a short tile entrance near its end, but it does not provide a clean, unobscured view of the complete launcher. Therefore it does not support reliable measurements for app-icon order, label timing, dock motion, or final Home Screen settling. Those elements remain driven by the actual HOISLY layout and the existing shared spring rather than being fabricated from a screenshot.

The per-item alpha ramp is normalized to the same spring progress (first 12% of each item's local progress). The upward offset is 30 dp at local progress 0 and eases to 0 dp by local progress 1. The existing spring, speed setting, wallpaper handoff and stagger calculations remain the timing authority.

## Modified files

- `app/src/main/java/com/hoisly/launcher/ui/home/UnlockMotion.kt`
  - Adds per-element alpha and vertical-offset values to the existing unlock transform.
- `app/src/main/java/com/hoisly/launcher/ui/home/HomeIcon.kt`
  - Applies the shared alpha/offset to real app and folder entries; restores normal layer values outside unlock.
  - Resolves density explicitly for the existing blur conversion.
- `app/src/main/java/com/hoisly/launcher/ui/home/HomeWidget.kt`
  - Applies the same shared alpha/offset to real widget entries; restores normal layer values outside unlock.

## Verification status

- Source archive opened and inspected.
- Video metadata and sampled frames inspected.
- Static integration points inspected.
- Android build **not verified**: the Gradle wrapper attempted to fetch Gradle 9.8.1 from `services.gradle.org`, but network DNS access was unavailable (`UnknownHostException`). No APK was produced.
- No physical-device install, PIN-entry recording, 60-FPS measurement, or reference side-by-side comparison was possible in this environment.

This is a source-level animation refinement, not a claim of a fully device-verified or pixel-perfect reconstruction. A complete visual match for the dock and app-icon sequence requires a reference clip that actually shows those elements through the end of the unlock.
