# Hoisly v49f

1. Depth Effect (ML Kit) fix for release builds: keep rules in `app/proguard-rules.pro`.
2. Control Center glass: Liquid glass (lens + specular rim) but fully blurred, nothing see-through.
   - `WallpaperBlur.fromScreenshot(deepFrost = true)` / `deepFrost()`: the rim now samples the same blurred picture as the body; blur radius 9 -> 12.
   - `ShadePanel`: mode Liquid when the shader is ready (Frosted otherwise), edge on, refraction 0.8.
   - `glassShine`: only 40% strength under Liquid (the shader already draws the rim).
3. Connectivity page (rail, 2nd icon, portrait) now uses the layout of the reference photo (`ConnectivityBigColumn`, shared with the long-press view). Landscape keeps its grid.
4. Lock screen: padlock icon removed (lock screen, notification center, preset header).
