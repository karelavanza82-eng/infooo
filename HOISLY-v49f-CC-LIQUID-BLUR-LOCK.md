# Hoisly v49f

1. Depth Effect (ML Kit) fix for release builds: keep rules in `app/proguard-rules.pro`.
2. Control Center glass: Liquid glass (lens + specular rim) but fully blurred, nothing see-through.
   - `WallpaperBlur.fromScreenshot(deepFrost = true)` / `deepFrost()`: the rim now samples the same blurred picture as the body; blur radius 9 -> 12.
   - `ShadePanel`: mode Liquid when the shader is ready (Frosted otherwise), edge on, refraction 0.8.
   - `glassShine`: only 40% strength under Liquid (the shader already draws the rim).
3. Connectivity page (rail, 2nd icon, portrait) now uses the layout of the reference photo (`ConnectivityBigColumn`, shared with the long-press view). Landscape keeps its grid.
4. Lock screen: padlock icon removed (lock screen, notification center, preset header).

## v49g
- Depth Effect: wait until Google Play services has really downloaded the ML Kit module (poll up to 2 min) and retry process() while it says "Waiting for ... optional module". Needs internet the first time.
- Control Center glass: body blur radius 12 -> 48 (same softness as the shade backdrop) so tiles follow the background colour instead of dark/saturated blobs; refraction 0.5; rim shine 60% under Liquid.

## v49h
- Control Center glass colour clash: the glass source was made from the raw window screenshot, whose see-through areas (Home/launcher) became black/coloured blobs inside tiles. It is now laid over the wallpaper first (same as the backdrop), so tiles use exactly the backdrop's colours.

## v49i
- Depth Effect tile now shows what is happening: checking model, "Mengunduh model ML Kit 45% (x / y MB)", paused (no internet), installing, done, cutting. Failure messages say what to do (internet, Google Play services, tap again; the download continues).
