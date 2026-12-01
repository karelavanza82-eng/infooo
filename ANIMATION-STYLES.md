# Hoisly app open/close animation

There is exactly one app open/close animation: **HOISLY SIGNATURE** (`ui/home/AppTransition.kt`).
The HIOSLY 1 / 2 / 3 picker, the `appAnimationStyle` setting and its setter were removed.
The stored key `app_animation_style` is deleted on first start (`LauncherSettings.migrateAppAnimationStyle`)
and is no longer part of look codes; old look codes that contain it simply ignore it.
Lock-screen unlock styles are separate and unchanged.
