# Hoisly app-opening animation styles

The Animation settings page now offers eight selectable app-open/app-close styles:

1. **Default Hoisly** (`HOISLY`) — keeps Hoisly's existing icon-to-screen surface transition.
2. **iOS 27** (`IOS27`) — the Launchii Zoom In geometry adapted to Hoisly's tapped icon bounds and home content.
3. **Aura** (`AURA`) — app-colour glow grows from the tapped icon while Home dims.
4. **Shutter** (`SHUTTER`) — staggered horizontal slats expand from the icon row.
5. **Orbit** (`ORBIT`) — six coloured lights orbit from the icon origin toward screen centre.
6. **Anticipate** (`ANTICIPATE`) — a brief pull-back followed by a forward lunge.
7. **Scan** (`SCAN`) — two light rails split from the icon row and reveal a frosted band.
8. **Mist** (`MIST`) — soft coloured clouds move inward from the screen edges.

The Launchii Smooth preset is represented by **Default Hoisly** so the existing Hoisly animation remains available without a duplicate-looking choice. Launchii Zoom In is represented by **iOS 27**. The six distinct Launchii effect presets are included individually, giving eight choices total.

The settings preview uses Hoisly's own `HomePreview`, including the user's current wallpaper, Home layout, dock and installed app icons. The same drawing function is shared by the preview and the live launcher transition so each selected style is demonstrated in the settings screen and used for app opening/closing.

The selected style is stored in Hoisly preferences and survives app restarts. Animation speed scales each style's timing. Notification badge code and listener declarations are retained in this source.

## Lock-screen unlock animations (3 models)

Settings > Animations now ends with **Animasi unlock lockscreen**: three models, a live looping preview and the
picker. They are played when the Hoisly lock screen is unlocked and were rebuilt from the reference recording
(30 fps, three phones labelled 1, 2, 3), measured frame by frame.

1. **Bloom Zoom** (`BLOOM`, default) — a white glow blooms from the fingerprint spot while the lock picture zooms
   (1.0 → 1.2) and blurs (~0.2 s). Home then appears blurred with its icons ~2.9x too big around the screen centre
   and zooms down to normal size with an exponential settle (~0.85 s); the dock arrives last because it starts
   furthest off-screen. The glow fades during the first 0.25 s of Home.
2. **Frost Veil** (`FROST`) — a frosted white layer wipes up from the bottom over the lock screen (~0.13 s, soft
   edge), then fades slowly (~0.7 s, ease-out) while Home, blurred at first, comes into focus. Icons do not scale.
3. **Blur Zoom** (`BLUR`) — the lock picture zooms (1.0 → 1.22) and blurs while its clock shrinks (~0.22 s), hard cut
   to Home, which is blurred and 1.22x zoomed and settles to normal size and focus (~0.48 s, strong deceleration).

How it works: the lock screen and Home are separate Activities, so each model has two halves.
`HoislyLockScreenActivity` plays the lock half (`UnlockMotion.lockFx`) after the keyguard is dismissed, arms
`UnlockHandoff` and closes; `MainActivity.onResume` consumes the hand-off and `HomeScreen` plays the home half
(`UnlockMotion.homeFx`). The settings preview calls the same two functions, so preview and real unlock are identical.
Timings are 1:1 with the recording at the default Animation speed (30 %); 100 % plays twice as fast.

The chosen model is stored as `unlock_animation_style` (`BLOOM`, `FROST` or `BLUR`).
