# Hoisly Glass Mode Integration Patch — 2026-12-02

## Changes in this patch

- Control Center now observes the global `LauncherSettings.glassMode`, `glassTint`, `glassEdge`, and `glassRefraction` settings.
- Control Center no longer forces its own `LocalCcFrost = true`; it resolves the selected Hoisly mode through the existing shared `resolveGlassMode` policy.
- Control Center supplies a `GlassSource` from `WallpaperBlur.load`, including the sharp wallpaper input when Liquid Glass is selected, so Liquid surfaces use the existing Hoisly renderer rather than a parallel renderer.
- Lock Screen now observes the same global glass settings and provides a wallpaper-backed `GlassSource` to the shared renderer.
- Lock Screen `wallpaperGlass` surfaces use the shared Hoisly Liquid renderer when Liquid is selected; Frosted retains the existing wallpaper-sampled Frosted implementation.

## Important limitations / verification

- This patch does not claim that a normal third-party launcher can replace Android Keyguard or block the system Recents UI. Android retains ownership of authentication and system navigation. The existing lock Activity remains a visual layer above Keyguard.
- This patch does not yet implement the requested expanded long-press popups for every Control Center control. Existing tile long-press actions are unchanged.
- No Gradle build could be completed in this environment: the Gradle wrapper attempted to download Gradle 9.8.1 and network DNS access to `services.gradle.org` failed (`UnknownHostException`). Therefore this source patch is not build-verified and no APK is supplied.
- Device visual verification and performance measurements were not possible in this environment.
