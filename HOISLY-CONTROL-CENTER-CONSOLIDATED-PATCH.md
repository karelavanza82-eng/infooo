# Hoisly consolidated Control Center patch

This source bundle is based on `HOISLY-MUSIC-LANDSCAPE-DEPTH-PATCH.zip` and retains the earlier Dynamic Island, charging indicator, accessibility-label, notification-service, touch-strip, and landscape music changes.

## Included in this consolidation
- Keep the merged `IslandService : ShadeService` accessibility implementation and the single `Hiosly` accessibility label in the manifest.
- Keep the compact recording indicator (warm red/orange) and tiny green charging indicator already present in the Island UI.
- Do not open Hoisly Control Center from `ACTION_CANCEL`; Android/SystemUI gets the gesture when it claims the pointer. This avoids opening both the system shade and Hoisly for one canceled edge gesture.
- Keep the narrow 8dp catcher strip and configurable `triggerTop` offset.
- Add horizontal swipe navigation between Main, Music, and Connectivity pages; the rail remains available as an alternate control. Settings is shown in the rail only in landscape.
- Keep the large two-column landscape music player and allow the controls column to scroll on short landscape displays.
- Add Hoisly Settings > Control Center appearance with transparent/blur mode, blur intensity, backdrop dim, trigger position, panel size/position, and iOS/HyperOS motion style selection.
- Use the selected motion style for the panel's settle curve and update blur live when preferences change.

## Not implemented in this patch
- True wallpaper depth/foreground occlusion for the lock-screen clock. Android does not provide a reliable foreground subject mask for arbitrary wallpaper images; a real implementation needs a supplied foreground mask/layer or an explicit subject-separation workflow. This patch deliberately does not add a fake toggle or pretend that ordinary layering is depth occlusion.
- APK build/test verification. The Gradle wrapper could not download Gradle 9.8.1 in this environment because `services.gradle.org` DNS/network access was unavailable. Run GitHub Actions before installing.
