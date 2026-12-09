# Unlock animation: smoothness fix (look unchanged)

Cause of the stutter ("macet dulu baru jalan"):
1. HomeScreen passed `unlockProgress.value` (a Float) down to every HomeIcon/HomeWidget, so the whole Home page
   recomposed on every frame of the 1.15 s unlock. Now a `() -> Float` lambda is passed and only read inside
   graphicsLayer blocks (draw phase, no recomposition).
2. A new BlurEffect was created per icon per frame. Now blur radius is snapped to 2 px steps and the effects are cached
   (UnlockMotion.blurEffect).
3. At the start icons are 3x too big, so outer icons are off-screen but still got a blur layer. Those are now skipped
   (UnlockMotion.isOffscreen).
4. `pager.scrollToPage` ran even when Home was already on the main page, costing a frame before anything moved. It only runs
   when a scroll is really needed.

Motion curves, timings, bounce, dock spring: unchanged.
Files: UnlockMotion.kt, HomeIcon.kt, HomeWidget.kt, HomePageParts.kt, HomeScreen.kt (app/src/main/java/com/hoisly/launcher/ui/home/)
Not built here (no Android SDK / network): please run ./gradlew :app:assembleDebug.

## Round 2
5. Home half now runs on its own frame clock (UnlockMotion.playHome): one slow frame advances the animation by at most
   34 ms, so a stall is a short hold instead of the animation jumping ahead ("macet dulu baru jalan").
6. UnlockWallpaperLayer uses a soft pre-scaled copy of the wallpaper (UnlockLayers.kt) instead of a full-screen GPU blur on
   every frame; the GPU blur stays only as a fallback.

## Round 3
7. Gap after PIN (only wallpaper for ~0.25 s): Home had to rebuild its window after the lock activity closed. The lock
   screen theme is now translucent (Theme.Hoisly.Lock, AndroidManifest.xml + themes.xml) so Home stays alive underneath,
   and HomeScreen puts Home into the START state of its half as soon as the lock half begins (UnlockHandoff.pending).
   The start state is: invisible icons over the same zoomed, softened wallpaper the lock screen ends on, so there is no flash.
8. Widget gallery (WidgetGallery.kt): every widget is now a live preview (like Battery / Clock / Calendar), not a text row
   with a generic grid icon.

## Round 4
9. After unlock Home now always goes to home page 1 (HomePages.firstHome), not to the "main page" from Settings.

## Round 5 (choreography from the spec)
10. Every icon and widget has its own start time (UnlockMotion.elementFx): a ripple from the screen centre (up to 50 ms),
    widgets +45 ms. Landing order and durations still follow the reference (lower rows land first).
11. Dock: starts 30 ms after the first icons; its glass fades in on its own (DockBar `glassAlpha`, separate layer from
    the icons); each dock icon enters one after another (scale 0.82 -> 1, fade, small rise: UnlockMotion.dockIconFx).
12. HOME_TOTAL_S 1.15 -> 1.25 s so the later starts still finish inside the animation.
