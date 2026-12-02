# Hoisly app open/close animation

There is exactly one app open/close animation: **HOISLY SIGNATURE** (`ui/home/AppTransition.kt`).
The HIOSLY 1 / 2 / 3 picker, the `appAnimationStyle` setting and its setter were removed.
The stored key `app_animation_style` is deleted on first start (`LauncherSettings.migrateAppAnimationStyle`)
and is no longer part of look codes; old look codes that contain it simply ignore it.
Lock-screen unlock styles are separate and unchanged.

## Lock-screen unlock animation

There is exactly one unlock animation: **Hoisly iOS Spring Unlock** (`ui/home/UnlockMotion.kt`).
The Bloom Zoom / Frost Veil / Blur Zoom picker, the `unlockAnimationStyle` setting and its setter were removed;
the stored key `unlock_animation_style` is deleted on first start (`LauncherSettings.migrateUnlockAnimationStyle`).
The lock screen plays a ~180 ms exit (`lockFx`), then Home plays one spring (damping ratio 0.63, stiffness 65,
measured from the reference recording) that zooms the icons from 3x to 1x with a dip to ~0.85x (`homeFx`).
The settings preview calls the same `UnlockMotion` functions.
