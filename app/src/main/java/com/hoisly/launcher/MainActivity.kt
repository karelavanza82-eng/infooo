package com.hoisly.launcher

import com.hoisly.launcher.ui.theme.Motion
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import android.Manifest
import android.content.ContentUris
import android.provider.AlarmClock
import android.provider.CalendarContract
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import android.app.ActivityOptions
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import androidx.core.net.toUri
import com.hoisly.launcher.data.WidgetTarget
import android.app.SearchManager
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.isActive
import androidx.activity.compose.setContent
import com.hoisly.launcher.data.AppInfo
import com.hoisly.launcher.island.NotificationBadgeFeed
import com.hoisly.launcher.settings.AppLanguage
import com.hoisly.launcher.settings.BadgeStyle
import com.hoisly.launcher.statusbar.StatusBarStore
import com.hoisly.launcher.settings.LocalSettingsState
import com.hoisly.launcher.ui.glass.GlassLight
import com.hoisly.launcher.ui.glass.GlassMode
import com.hoisly.launcher.ui.glass.GlassTiltSensor
import com.hoisly.launcher.ui.glass.LocalGlassLight
import com.hoisly.launcher.ui.glass.LocalGlassSource
import com.hoisly.launcher.ui.glass.glassStyle
import com.hoisly.launcher.ui.glass.WallpaperBlur
import com.hoisly.launcher.ui.glass.isLiquidGlassReady
import com.hoisly.launcher.ui.glass.effectiveGlassMode
import com.hoisly.launcher.ui.glass.resolveGlassMode
import com.hoisly.launcher.ui.glass.LocalGlassStyle
import com.hoisly.launcher.ui.home.AppTransitionPhase
import com.hoisly.launcher.settings.OrientationLock
import com.hoisly.launcher.ui.home.HomeScreen
import com.hoisly.launcher.ui.home.LauncherActions
import com.hoisly.launcher.ui.icon.BadgeSource
import com.hoisly.launcher.ui.icon.IconLoader
import com.hoisly.launcher.ui.icon.LocalBadges
import com.hoisly.launcher.ui.icon.LocalIconLoader
import com.hoisly.launcher.ui.theme.AccentColors
import com.hoisly.launcher.ui.theme.LocalAccent
import com.hoisly.launcher.ui.theme.Tokens
import kotlin.math.roundToInt

/**
 * The home screen. Declared with the HOME intent filter, so Android offers it as the
 * default launcher. The window is transparent and shows the system wallpaper behind it.
 */
class MainActivity : ComponentActivity(), LauncherActions {

    private val vm: LauncherViewModel by viewModels()
    private val launcherApps: LauncherApps by lazy { getSystemService(LauncherApps::class.java) }

    /** Photo widget waiting for the picker result; kept across process death. */
    private var pendingPhotoWidget: String? = null

    private val pickPhoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val widgetId = pendingPhotoWidget
        pendingPhotoWidget = null
        if (uri != null && widgetId != null) vm.setWidgetPhoto(widgetId, uri)
    }

    /** Another app's widget being added; kept across the bind/configure screens and process death. */
    private var pendingWidget: PendingAppWidget? = null

    private val bindWidget = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val pending = pendingWidget ?: return@registerForActivityResult
        if (result.resultCode == RESULT_OK) configureOrPlace(pending) else cancelWidget(pending)
    }

    private val requestWallpaperMedia = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.refreshWallpaper(force = true) else openAllFilesAccess()
    }
    private val requestCalendar = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        vm.refreshWidgets()
    }

    /** Light on Liquid glass, moved by [tiltSensor] while the home screen is started. */
    private val glassLight = GlassLight()
    private val tiltSensor by lazy { GlassTiltSensor(this, glassLight) }

    private val wallpaperListener = WallpaperManager.OnColorsChangedListener { _: WallpaperColors?, _: Int ->
        vm.refreshWallpaper(force = true)
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        pendingPhotoWidget = savedInstanceState?.getString(KEY_PENDING_PHOTO)
        StatusBarStore.init(this)
        pendingWidget = savedInstanceState?.let(PendingAppWidget::restore)

        val iconSizePx = (Tokens.IconSize.value * resources.displayMetrics.density).roundToInt()
        val iconLoader = IconLoader(this, iconSizePx, vm.settings)
        icons = iconLoader
        this.iconSizePx = iconSizePx

        setContent {
            val glass by vm.glass.collectAsStateWithLifecycle()
            val settings by vm.settings.state.collectAsStateWithLifecycle()
            val editMode by vm.editMode.collectAsStateWithLifecycle()
            // Not read here: each icon reads its own count from it (see BadgeSource).
            val badgeCounts = NotificationBadgeFeed.counts.collectAsStateWithLifecycle()
            // Snapshot state: the system-colour badge follows the wallpaper when it changes.
            val badgeWallpaper = iconLoader.wallpaperColor
            val badges = remember(badgeCounts, settings.badges, settings.badgeColor, badgeWallpaper) {
                settings.badges.takeIf { it != BadgeStyle.Off }?.let {
                    val palette = if (settings.badgeColor == com.hoisly.launcher.settings.BadgeColor.System) com.hoisly.launcher.ui.icon.systemBadgePalette(badgeWallpaper) else null
                    BadgeSource(badgeCounts, it, palette)
                }
            }
            // Like iOS27L, the status bar makes room for the Edit/Done bar in edit mode.
            LaunchedEffect(editMode, settings.hideNavigationBar) {
                applyStatusBarVisibility(hidden = editMode)
            }
            // UI Lab: keep the screen on and the allowed rotation follow the settings live.
            LaunchedEffect(settings.keepScreenOn) {
                if (settings.keepScreenOn) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            LaunchedEffect(settings.orientationLock) {
                requestedOrientation = when (settings.orientationLock) {
                    OrientationLock.Portrait -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    OrientationLock.Auto -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                    OrientationLock.Landscape -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                }
            }
            CompositionLocalProvider(
                LocalSettingsState provides settings,
                LocalGlassSource provides glass.takeIf { settings.blurEffect },
                LocalIconLoader provides iconLoader,
                LocalBadges provides badges,
                LocalGlassStyle provides settings.glassStyle(),
                LocalGlassLight provides glassLight,
                LocalAccent provides AccentColors.resolve(settings.dynamicColor, iconLoader.wallpaperColor),
            ) {
                com.hoisly.launcher.ui.performance.PerformanceShockwaveHost {
                    HomeScreen(vm, actions = this@MainActivity)
                }
            }
        }
        WallpaperManager.getInstance(this)
            .addOnColorsChangedListener(wallpaperListener, Handler(Looper.getMainLooper()))
        trackTilt()
    }

    /**
     * Runs the tilt sensor only while the home screen is started (stopped when another app
     * covers it or the screen turns off) and Liquid glass with a wallpaper to refract asks for it.
     */
    private fun trackTilt() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                try {
                    combine(vm.settings.state, vm.glass) { settings, source ->
                        val mode = resolveGlassMode(settings.effectiveGlassMode, Build.VERSION.SDK_INT, isLiquidGlassReady())
                        Triple(mode, settings.glassTiltLight, settings.blurEffect && source != null)
                    }.distinctUntilChanged().collect { (mode, tilt, hasGlass) ->
                        tiltSensor.update(mode, tilt, visible = hasGlass)
                    }
                } finally {
                    tiltSensor.update(GlassMode.Frosted, tiltEnabled = false, visible = false)
                }
            }
        }
    }

    /** True after another activity covered the home screen; used for the resume animation. */
    private var leftHome = false
    private val homeIntents = HomeIntentRouter()
    private lateinit var icons: IconLoader
    private var iconSizePx: Int = 0

    override fun onResume() {
        super.onResume()
        applyStatusBarVisibility(hidden = vm.editMode.value)
        // Android 12: the language was changed in settings while the home screen was paused.
        if (AppLanguage.isStale(this)) {
            recreate()
            return
        }
        // Cheap when nothing changed; also picks up a freshly granted file access permission.
        vm.refreshWallpaper()
        vm.refreshWidgets()
        if (homeIntents.resume()) vm.returnToHome.tryEmit(Unit)
        var closing = false
        var returning = false
        // Back in front after an app was started through the surface. onStop is not guaranteed to
        // have run (the user went Home while the app was still opening, or the app was a dialog or
        // translucent), and without this the full-screen surface would stay up as a blank colour
        // screen until the start timeout.
        val strandedSurface = appStarted && vm.appTransition.value?.phase == AppTransitionPhase.Opening
        if (leftHome || strandedSurface) {
            leftHome = false
            returning = true
            closing = vm.beginAppClosing()
        }
        // Back in front because the Hoisly lock screen was unlocked: Home plays the second half of the unlock
        // animation. Otherwise the surface shrinks into the icon, or the icons zoom into place.
        if (com.hoisly.launcher.lockscreen.UnlockHandoff.consume()) {
            vm.pendingUnlock = true
            vm.unlockedHome.tryEmit(Unit)
        } else if (returning && !closing) {
            vm.returnedHome.tryEmit(Unit)
        }
    }

    override fun onStart() {
        super.onStart()
        // Widgets of other apps only update while their host listens.
        vm.appWidgets.startListening()
    }

    override fun onStop() {
        super.onStop()
        vm.appWidgets.stopListening()
        leftHome = true
        homeIntents.stop()
    }

    private fun applyStatusBarVisibility(hidden: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (hidden) controller.hide(WindowInsetsCompat.Type.statusBars())
        else controller.show(WindowInsetsCompat.Type.statusBars())
        // UI Lab: the navigation bar can be tucked away too; a swipe from the edge shows it for a moment.
        if (vm.settings.state.value.hideNavigationBar) controller.hide(WindowInsetsCompat.Type.navigationBars())
        else controller.show(WindowInsetsCompat.Type.navigationBars())
    }


    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && !isFinishing) {
            applyStatusBarVisibility(hidden = vm.editMode.value)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val isHome = intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)
        // React only when Home is pressed while the home screen is already showing, like iOS:
        // returning from an app keeps the page you left. The activity is paused during
        // onNewIntent, so the lifecycle can't tell us that; window focus can (same as Launcher3).
        val broughtToFront = intent.flags and Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT != 0
        if (homeIntents.intent(isHome, hasWindowFocus(), broughtToFront)) {
            vm.homePressed.tryEmit(Unit)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_PENDING_PHOTO, pendingPhotoWidget)
        pendingWidget?.save(outState)
    }

    override fun onDestroy() {
        WallpaperManager.getInstance(this).removeOnColorsChangedListener(wallpaperListener)
        super.onDestroy()
    }

    // region LauncherActions

    private fun openExternal(intent: Intent): Result<Unit> = runCatching {
        startActivity(intent)
        homeIntents.appLaunched()
    }

    override fun webSearch(query: String) {
        val intent = Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, query)
        openExternal(intent)
            .onFailure { openExternal(Intent(Intent.ACTION_VIEW, ("https://duckduckgo.com/?q=" + Uri.encode(query)).toUri())) }
    }

    override fun launch(app: AppInfo, bounds: Rect) {
        // A surface is already running. While the app behind it has not started yet (or the
        // surface is shrinking back), another icon may be tapped: the running launch is cancelled
        // and the new icon animates instead. Once an app really started, extra taps are ignored.
        val running = vm.appTransition.value
        // The same icon tapped again while its launch is still being prepared (before the card exists): ignore it.
        // Restarting the launch only made the animation come later (or look like it never came).
        if (running == null && launchJob?.isActive == true && !appStarted && app.key == launchTargetKey) return
        if (running != null) {
            val openingNotStarted = running.phase == AppTransitionPhase.Opening && launchJob?.isActive == true && !appStarted
            val closing = running.phase == AppTransitionPhase.Closing
            if (!openingNotStarted && !closing) return
            if (openingNotStarted && app.key == launchTargetKey) return
        }
        vm.launchStats.recordLaunch(app.key)
        val source = bounds.toAndroidRect()
        val animate = vm.settings.state.value.openCloseAnimation
        if (animate && !bounds.isEmpty && animatorScale() > 0f) {
            launchThroughSurface(app, bounds, source, replace = running != null)
            return
        }
        if (running != null) return
        // If there is no icon rectangle (for example a search command), do not ask Android
        // to run its own scale-up animation. Icon launches use the launcher-drawn surface below;
        // launches without an origin should simply appear without a second system animation.
        val options = ActivityOptions.makeCustomAnimation(this, 0, 0)
            .withoutSplashAnimation()
            .toBundle()
        startApp(app, source, options)
    }

    private var launchJob: Job? = null
    private var appStarted = false
    private var launchTargetKey: String? = null

    /**
     * The icon grows into a rounded surface that fills the screen while the home screen blurs;
     * the app starts shortly before it is full and fades in over it. Returning shrinks the
     * surface back into the icon ([onResume]).
     */
    private fun launchThroughSurface(app: AppInfo, bounds: Rect, source: android.graphics.Rect, replace: Boolean = false) {
        // Cancel a previous pending launch before loading the next icon.
        launchJob?.cancel()
        appStarted = false
        launchTargetKey = app.key
        launchJob = lifecycleScope.launch {
            // cached() is intentionally non-blocking and may return null for an icon that has
            // never been drawn. Starting the surface with that null icon painted a black card.
            // Resolve the real icon first; keep Home visible while it loads.
            // Icon, "is it in Recents" and the app's last picture are fetched TOGETHER: before they ran one after the other
            // (up to ~0.5 s of nothing happening after the tap, different on every tap, so the animation felt random).
            val pkg = app.packageName
            val (icon, inRecents, rawPicture) = coroutineScope {
                val iconJob = async {
                    try {
                        icons.load(app, iconSizePx)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        null
                    }
                }
                val recentsJob = async { withTimeoutOrNull(250) { com.hoisly.launcher.controlcenter.RecentTasks.hasTask(pkg) } }
                val pictureJob = async {
                    com.hoisly.launcher.ui.home.AppSnapshotStore.peekFor(pkg)
                        ?: withTimeoutOrNull(300) { com.hoisly.launcher.controlcenter.RecentTasks.snapshotOf(pkg) }
                }
                Triple(iconJob.await(), recentsJob.await(), pictureJob.await())
            }
            if (!isActive) return@launch

            val options = ActivityOptions.makeCustomAnimation(this@MainActivity, 0, 0)
                .withoutSplashAnimation()
                .toBundle()

            // Never show a blank/black transition if the icon cannot be resolved. Launch normally.
            if (icon == null) {
                if (startApp(app, source, options)) appStarted = true
                return@launch
            }

            // The real app's last picture (if it was seen before): the card is the app itself, not a coloured card,
            // so a warm app (still in Recents) opens straight into its content with no blue/colour phase.
            // Hoisly's own picture first; else the system's task picture (Shizuku, apps in Recents that Hoisly never saw).
            // Only a portrait picture fits the portrait card (an app last used in landscape gets the plain card).
            // An app that is no longer in Recents (swiped away) starts from zero: its old picture is thrown away, so the
            // first open after that shows the normal loading again. Without Shizuku this cannot be known (only the app
            // switcher of Hoisly tells), and the picture is kept.
            if (inRecents == false) com.hoisly.launcher.ui.home.AppSnapshotStore.forget(app.packageName)
            // A black / flat picture (the app was still starting when it was taken) is not used: the normal coloured card is
            // better than a black rectangle.
            val livePicture = (if (inRecents == false) null else rawPicture)
                ?.takeIf { it.height > it.width }
                ?.takeIf { withContext(Dispatchers.Default) { com.hoisly.launcher.ui.home.AppSnapshotStore.isUsable(it) } }
            if (replace) vm.switchAppTransition(bounds, icon, livePicture) else vm.beginAppTransition(bounds, icon, livePicture)
            // LIVE OPEN: start the app now and let it load while the animation plays above it (accessibility overlay).
            val fxService = com.hoisly.launcher.controlcenter.ShadeService.running
            if (!replace && com.hoisly.launcher.ui.home.LaunchFx.enabled && fxService != null) {
                if (liveOpen(app, source, options, bounds, icon, livePicture, fxService)) return@launch
                // Live open could not start: Home's own surface ran hidden meanwhile, so it starts again from the icon
                // (otherwise the card would just pop up full-screen with no animation).
                vm.beginAppTransition(bounds, icon, livePicture)
            }
            // Start the app once the surface has (almost) filled the screen, so the app window never appears
            // over a half-grown card. The timeout only matters if Home draws no surface at all.
            val surfaceId = vm.appTransition.value?.id ?: 0L
            withTimeoutOrNull(com.hoisly.launcher.ui.home.SignatureMotion.durationMs(com.hoisly.launcher.ui.home.SignatureMotion.OPEN_MS, 0) + 900L) { vm.appSurfaceNearFull.first { it == surfaceId } }
            // The icon-origin surface is the only opening animation. Explicitly disable
            // the app-window transition (0, 0) so Android cannot add a second animation on top.
            if (!startApp(app, source, options)) {
                vm.beginAppClosing()
                return@launch
            }
            appStarted = true
            // Still in front after this long: the app did not open, so the surface goes home again.
            delay(Motion.APP_START_TIMEOUT_MS)
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) vm.beginAppClosing()
        }
    }

    /**
     * Live open. Returns `false` (nothing started, Home's own surface takes over) if the screen picture of Home could
     * not be taken; otherwise the app is started and this returns `true` once the whole sequence is done.
     */
    private suspend fun liveOpen(
        app: AppInfo,
        source: android.graphics.Rect,
        options: Bundle?,
        bounds: Rect,
        icon: androidx.compose.ui.graphics.ImageBitmap,
        picture: androidx.compose.ui.graphics.ImageBitmap?,
        fx: com.hoisly.launcher.controlcenter.ShadeService,
    ): Boolean {
        val fxm = com.hoisly.launcher.ui.home.LaunchFx
        var started = false
        try {
            // Home stops drawing its own surface; the tapped icon is hidden, so the picture of Home has no icon there.
            vm.liveSurface.value = true
            // Wait for real frames (not a fixed 40 ms): on a busy frame the picture was taken while the icon was still
            // there, and the card then grew out of an icon that was visible twice.
            withTimeoutOrNull(250) { awaitFrames(3) }
            // captureScreenFull() waits out Android's screenshot gap and retries once by itself.
            val homeShot = fx.captureScreenFull() ?: return false
            val style = vm.settings.state.value.openAnimationStyle
            val speed = vm.settings.state.value.animationSpeedPercent
            val color = vm.appTransition.value?.color ?: androidx.compose.ui.graphics.Color.Black
            val model = com.hoisly.launcher.ui.home.LaunchFx.Model(style, bounds, icon, color, picture, homeShot)
            val ms = com.hoisly.launcher.ui.home.SignatureMotion.durationMs(com.hoisly.launcher.ui.home.AppMotion.openBaseMs(style), speed)
            val ease = com.hoisly.launcher.ui.home.AppMotion.openEase(style)
            val frontBefore = fx.frontPackage()
            fxm.model = model
            fxm.fade = 1f
            fxm.drawn = false
            fxm.progress.snapTo(0f)
            fx.showLaunchFx()
            // The app may only start once the overlay really covers Home (first frame drawn), or it would flash.
            // A cold Compose window can need more than 300 ms for its first frame; that used to drop to the other path.
            withTimeoutOrNull(700) { while (!fxm.drawn) delay(8) }
            if (!fxm.drawn) {
                // The overlay never appeared (window refused): use the old path, nothing was started yet.
                return false
            }
            // One more frame so the overlay window is really on screen before the app can show anything.
            withTimeoutOrNull(150) { awaitFrames(2) }
            var ok = false
            coroutineScope {
                // The card starts growing right now. Starting the app is a slow binder call; it used to run on the main thread
                // BEFORE the card moved, which froze the first frames (and the overlay lives on this same thread).
                val anim = launch { fxm.progress.animateTo(1f, androidx.compose.animation.core.tween(ms, easing = ease)) }
                ok = startAppAsync(app, source, options)
                started = true
                if (ok) appStarted = true else anim.cancel()
            }
            if (!ok) {
                vm.beginAppClosing()
                return true
            }
            // Card is full. A slow (cold) app is not in front yet: keep the full card until some other app window is in
            // front, but not for ever. (Before: only an exact package match, so an app whose first window belongs to another
            // package kept the card up for the whole 1.5 s.)
            withTimeoutOrNull(1500) {
                while (true) {
                    val front = fx.frontPackage()
                    if (front == app.packageName) break
                    if (front != null && front != frontBefore && front != packageName && front != "com.android.systemui") break
                    delay(30)
                }
            }
            fxm.fadeOut(110)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (t: Throwable) {
            android.util.Log.w("HoislyLiveOpen", "live open failed", t)
            return started
        } finally {
            // Always: the overlay goes away and Home draws its own surfaces again (also when cancelled by a new tap).
            runCatching { fx.hideLaunchFx() }
            fxm.clear()
            vm.liveSurface.value = false
        }
        delay(Motion.APP_START_TIMEOUT_MS)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) vm.beginAppClosing()
        return true
    }

    /** Suspends until [n] display frames have been produced, so a screenshot sees what Home has just composed. */
    private suspend fun awaitFrames(n: Int) {
        repeat(n) {
            suspendCancellableCoroutine<Unit> { cont ->
                val choreographer = android.view.Choreographer.getInstance()
                val callback = android.view.Choreographer.FrameCallback { if (cont.isActive) cont.resumeWith(Result.success(Unit)) }
                choreographer.postFrameCallback(callback)
                cont.invokeOnCancellation { choreographer.removeFrameCallback(callback) }
            }
        }
    }

    /**
     * Like [startApp], but the binder call runs off the main thread (the live-open card keeps moving) and cannot be
     * cancelled half way: a second tap must not leave an app that was started but never noticed.
     */
    private suspend fun startAppAsync(app: AppInfo, source: android.graphics.Rect, options: Bundle?): Boolean {
        val ok = withContext(NonCancellable + Dispatchers.IO) {
            runCatching {
                if (!launcherApps.isActivityEnabled(app.component, app.user)) return@runCatching false
                launcherApps.startMainActivity(app.component, app.user, source, options)
                true
            }.getOrDefault(false)
        }
        if (ok && app.packageName != packageName) homeIntents.appLaunched()
        return ok
    }

    /** Android 13+: solid-color splash, so the system draws no centered app icon that animates. */
    private fun ActivityOptions.withoutSplashAnimation(): ActivityOptions = apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            splashScreenStyle = android.window.SplashScreen.SPLASH_SCREEN_STYLE_SOLID_COLOR
        }
    }

    private fun startApp(app: AppInfo, source: android.graphics.Rect, options: Bundle?): Boolean = runCatching {
        if (!launcherApps.isActivityEnabled(app.component, app.user)) return@runCatching false
        launcherApps.startMainActivity(app.component, app.user, source, options)
        if (app.packageName != packageName) homeIntents.appLaunched()
        true
    }.getOrDefault(false)

    /** The system animation speed (Developer options); 0 means animations are off. */
    private fun animatorScale(): Float = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)

    override fun launchShortcut(shortcut: ShortcutInfo, bounds: Rect) {
        runCatching { launcherApps.startShortcut(shortcut, bounds.toAndroidRect(), null) }.onSuccess { homeIntents.appLaunched() }
    }

    override fun openAppInfo(app: AppInfo) {
        launcherApps.startAppDetailsActivity(app.component, app.user, null, null)
    }

    override fun uninstall(app: AppInfo) {
        startActivity(Intent(Intent.ACTION_DELETE, "package:${app.packageName}".toUri()))
    }

    override fun requestGlassAccess() {
        if (!WallpaperBlur.hasMediaPermission(this)) {
            requestWallpaperMedia.launch(WallpaperBlur.mediaPermission())
        } else {
            openAllFilesAccess()
        }
    }

    private fun openAllFilesAccess() {
        val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, "package:$packageName".toUri())
        runCatching { startActivity(intent) }
            .onFailure { runCatching { startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) } }
    }

    override fun openSettings() {
        startActivity(Intent(this, SettingsActivity::class.java))
    }

    override fun openWallpaperPicker() {
        runCatching { startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), null)) }
    }

    override fun openClock() {
        // Opening ACTION_SHOW_ALARMS directly needs the SET_ALARM permission on some ROMs (MIUI),
        // so find the clock app that handles it and start it like from its icon.
        val clockPackage = packageManager.resolveActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS), 0)?.activityInfo?.packageName
        val launch = clockPackage?.let { packageManager.getLaunchIntentForPackage(it) } ?: return
        openExternal(launch)
    }

    override fun openCalendar() {
        // The system calendar's "today" view, whichever calendar app handles it.
        val today = CalendarContract.CONTENT_URI.buildUpon().appendPath("time")
            .also { ContentUris.appendId(it, System.currentTimeMillis()) }.build()
        openExternal(Intent(Intent.ACTION_VIEW, today))
    }

    override fun requestCalendarPermission() {
        requestCalendar.launch(Manifest.permission.READ_CALENDAR)
    }

    override fun openBatterySettings() {
        runCatching { startActivity(Intent(Intent.ACTION_POWER_USAGE_SUMMARY)) }
            .onFailure { runCatching { startActivity(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)) } }
    }

    override fun openWeatherSettings() {
        startActivity(Intent(this, SettingsActivity::class.java).putExtra(SettingsActivity.EXTRA_ROUTE, SettingsActivity.ROUTE_WEATHER))
    }

    override fun openGallery() {
        // Try the system "gallery" category first (every gallery app declares it), then the
        // well-known gallery apps, then the media viewer: the first one that opens wins.
        val attempts = listOf<() -> Intent?>(
            { Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY) },
            { packageManager.getLaunchIntentForPackage("com.google.android.apps.photos") },
            { packageManager.getLaunchIntentForPackage("com.google.android.gallery3d") },
            { packageManager.getLaunchIntentForPackage("com.sec.android.gallery3d") },
            { packageManager.getLaunchIntentForPackage("com.miui.gallery") },
            { packageManager.getLaunchIntentForPackage("com.coloros.gallery3d") },
            { packageManager.getLaunchIntentForPackage("com.oplus.gallery") },
            { packageManager.getLaunchIntentForPackage("com.android.gallery3d") },
            { Intent(Intent.ACTION_VIEW).setType("image/*") },
        )
        for (attempt in attempts) {
            val intent = runCatching { attempt() }.getOrNull() ?: continue
            val opened = runCatching {
                startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.isSuccess
            if (opened) return
        }
    }

    override fun openWidgetPhoto(widgetId: String) {
        // Open the widget's own photo in the gallery/viewer: no searching in the gallery afterwards.
        val file = com.hoisly.launcher.data.WidgetPhotos.file(this, widgetId)
        if (!file.exists()) return pickWidgetPhoto(widgetId)
        val opened = runCatching {
            val uri = androidx.core.content.FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            val view = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "image/jpeg")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            view.clipData = android.content.ClipData.newRawUri("photo", uri)
            startActivity(view)
        }.isSuccess
        if (!opened) openGallery()
    }

    override fun pickWidgetPhoto(widgetId: String) {
        pendingPhotoWidget = widgetId
        pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    override fun addAppWidget(info: AppWidgetProviderInfo, target: WidgetTarget) {
        val widgets = vm.appWidgets
        val pending = PendingAppWidget(widgets.allocateId(), info.provider.flattenToString(), target)
        pendingWidget = pending
        if (widgets.manager.bindAppWidgetIdIfAllowed(pending.appWidgetId, info.profile, info.provider, null)) {
            configureOrPlace(pending)
        } else {
            // Android asks the user once whether this launcher may create widgets.
            bindWidget.launch(
                Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pending.appWidgetId)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile),
            )
        }
    }

    /** Opens the widget's own setup screen when it has a required one, then places it. */
    private fun configureOrPlace(pending: PendingAppWidget) {
        val info = vm.appWidgets.info(pending.appWidgetId) ?: return cancelWidget(pending)
        val optional = info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL != 0
        if (info.configure != null && !optional) {
            // The system starts the (possibly non-exported) configure activity for us, through a
            // PendingIntent; Android 14 blocks that start unless we, the visible sender, allow it.
            val options = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                    .toBundle()
            } else null
            runCatching {
                vm.appWidgets.host.startAppWidgetConfigureActivityForResult(this, pending.appWidgetId, 0, REQUEST_CONFIGURE_WIDGET, options)
            }.onFailure { cancelWidget(pending) }
            return
        }
        placeWidget(pending)
    }

    private fun placeWidget(pending: PendingAppWidget) {
        pendingWidget = null
        val info = vm.appWidgets.info(pending.appWidgetId) ?: return cancelWidget(pending)
        vm.addAppWidget(pending.appWidgetId, info, pending.target)
    }

    private fun cancelWidget(pending: PendingAppWidget) {
        pendingWidget = null
        vm.appWidgets.deleteId(pending.appWidgetId)
    }

    /** Result of the widget configure activity (started by AppWidgetHost, which only offers the request-code API). */
    @Deprecated("AppWidgetHost.startAppWidgetConfigureActivityForResult reports through onActivityResult")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_CONFIGURE_WIDGET) return
        val pending = pendingWidget ?: return
        if (resultCode == RESULT_OK) placeWidget(pending) else cancelWidget(pending)
    }

    // endregion

    companion object {
        const val REQUEST_CONFIGURE_WIDGET = 41
        const val KEY_PENDING_PHOTO = "pending_photo_widget"
    }

    private fun Rect.toAndroidRect(): android.graphics.Rect =
        android.graphics.Rect(left.roundToInt(), top.roundToInt(), right.roundToInt(), bottom.roundToInt())
}
