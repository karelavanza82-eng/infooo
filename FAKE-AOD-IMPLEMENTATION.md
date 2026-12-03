# HOISLY Fake AOD — first implementation

## Included behavior
- Double-tap the visible HOISLY Lock Screen to switch to Fake AOD.
- Double-tap again to return to the normal Lock Screen.
- AOD renders a black full-screen surface with exactly one large clock.
- Date, wallpaper, widgets, music, notifications, shortcuts, PIN UI, and settings are not rendered in AOD mode.
- The clock uses the same live time source and 12/24-hour preference as the Lock Screen.
- `FLAG_KEEP_SCREEN_ON` is enabled only while the Fake AOD surface is visible and cleared when leaving it.
- Existing PIN and Android keyguard authentication paths are unchanged.

## Device limitation
This is an in-app software AOD. Android applications cannot universally receive touch events while the display is fully powered off. Therefore the double-tap toggle works while the HOISLY Lock Screen Activity is visible. Waking a fully-off display with two taps depends on device/OEM support for system-level double-tap-to-wake. On LCD devices the black screen still uses the backlight and consumes more power than AMOLED AOD.

## Build status
Source integration completed. Gradle compilation was attempted, but the environment could not download the configured Gradle 9.8.1 distribution (`UnknownHostException: services.gradle.org`). The ZIP integrity was checked; compile/runtime behavior must be verified by building and testing on-device.
