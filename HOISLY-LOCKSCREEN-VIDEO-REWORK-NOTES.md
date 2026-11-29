HOISLY LOCKSCREEN VIDEO-INSPIRED REWORK

This revision changes only the lockscreen Activity UI layer and reuses the existing
LockScreenPreferences, Android Keyguard unlock flow, notification listener, media repo,
camera/torch actions, and HOISLY glass renderer.

Implemented in this source revision:
- Inline edit overlay with Complete / Customize / Wallpaper actions.
- Date, Time, and Utilities tabs inside the lockscreen.
- Selectable date, clock, and utility preview areas.
- Six installed font choices (SF Regular/Medium/Bold and Inter Regular/Medium/Bold).
- Horizontal, minutes-below, and minutes-above clock layout choices.
- Live clock size, vertical height, color, and Normal/Glass controls.
- Utility visibility controls for battery/media and camera/flash shortcuts.
- Editor panel uses the existing HOISLY Modifier.glass rendering engine and GlassMode.Liquid,
  with the renderer's built-in Frosted fallback when Liquid is unsupported/unavailable.
- HOISLY WallpaperBlur is used as the glass backdrop source when Android permits wallpaper access.

Not claimed as complete:
- This is a video-inspired implementation, not a pixel-perfect copy of every third-party
  element visible in the reference recording.
- Android Keyguard remains responsible for PIN/pattern/biometrics.
- Runtime behavior and Gradle compilation still require device/GitHub Actions verification.
