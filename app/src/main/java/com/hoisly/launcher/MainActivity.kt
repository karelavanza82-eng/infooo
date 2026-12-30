package com.hoisly.launcher

import com.hoisly.launcher.ui.theme.Motion
import kotlinx.coroutines.Job
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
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
import com.hoisly.launcher.island.CustomBadgeStore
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
        if (granted && (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.R || WallpaperBlur.canReadWallpaperFile(this))) vm.refreshWallpaper(force = true) else openAllFilesAccess()
    }
    private val requestCalendar = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        vm.refreshWidgets()
    }

    /** Light on Liquid glass, moved by [tiltSensor] while the home screen is started. */
    private val glassLight = GlassLight()
    private val tiltSensor by lazy { GlassTiltSensor(this, glassLight) }

    // The system also reports "colours changed" while the screen turns on / the lock screen leaves, often several times in a row.
    // Reading and blurring the wallpaper for each of those burst events was wasted work (and a source of the glass resetting):
    // wait until the burst is over, then reload once.
    private val wallpaperHandler = Handler(Looper.getMainLooper())
    private val wallpaperReload = Runnable { vm.refreshWallpaper(force = true) }
    private val wallpaperListener = WallpaperManager.OnColorsChangedListener { _: WallpaperColors?, _: Int ->
        wallpaperHandler.removeCallbacks(wallpaperReload)
        wallpaperHandler.postDelayed(wallpaperReload, 800L)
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
        // Back gesture while an app is still opening (before it started): cancel the launch, the card runs back into the icon.
        onBackPressedDispatcher.addCallback(this, cancelLaunchBack)
        lifecycleScope.launch {
            vm.appTransition.collect { t -> cancelLaunchBack.isEnabled = t?.phase == AppTransitionPhase.Opening && !appStarted && !liveRunning }
        }
        pendingPhotoWidget = savedInstanceState?.getString(KEY_PENDING_PHOTO)
        StatusBarStore.init(this)
        CustomBadgeStore.load(this)
        pendingWidget = savedInstanceState?.let(PendingAppWidget::restore)

        val iconSizePx = (Tokens.IconSize.value * resources.displayMetrics.density).roundToInt()
        val iconLoader = IconLoader(this, iconSizePx, vm.settings)
        icons = iconLoader
        this.iconSizePx = iconSizePx

        setContent { com.hoisly.launcher.ui.theme.HoislyFontScope {
            val glass by vm.glass.collectAsStateWithLifecycle()
            val settings by vm.settings.state.collectAsStateWithLifecycle()
            val editMode by vm.editMode.collectAsStateWithLifecycle()
            // Not read here: each icon reads its own count from it (see BadgeSource).
            val badgeCounts = combine(NotificationBadgeFeed.counts, CustomBadgeStore.counts, vm.settings.state) { actual, custom, prefs ->
                if (prefs.badges == BadgeStyle.Custom) actual + custom else actual
            }.collectAsStateWithLifecycle(initialValue = emptyMap())
            // Snapshot state: the system-colour badge follows the wallpaper when it changes.
            val badgeWallpaper = iconLoader.wallpaperColor
            val badges = remember(badgeCounts, settings.badges, settings.badgeColor, badgeWallpaper) {
                settings.badges.takeIf { it != BadgeStyle.Off }?.let {
                    val palette = when (settings.badgeColor) {
                        com.hoisly.launcher.settings.BadgeColor.System -> com.hoisly.launcher.ui.icon.systemBadgePalette(badgeWallpaper)
                        com.hoisly.launcher.settings.BadgeColor.Clear -> com.hoisly.launcher.ui.icon.ClearBadgePalette
                        else -> null
                    }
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
         }}
        WallpaperManager.getInstance(this)
            .addOnColorsChangedListener(wallpaperListener, Handler(Looper.getMainLooper()))
        trackTilt()
    }

    /**
     * Runs the tilt sensor only while the home screen is started (stopped when another app
     * covers it or the screen turns off) and Liquid glass with a wallpaper to refract asks for it.
     */
    private val screenRecorded = kotlinx.coroutines.flow.MutableStateFlow(false)
    private val recordingCallback = java.util.function.Consumer<Int> { state ->
        screenRecorded.value = state == android.view.WindowManager.SCREEN_RECORDING_STATE_VISIBLE
    }

    private fun trackTilt() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                try {
                    combine(vm.settings.state, vm.glass, screenRecorded) { settings, source, recorded ->
                        val mode = resolveGlassMode(settings.effectiveGlassMode, Build.VERSION.SDK_INT, isLiquidGlassReady())
                        // Saat layar direkam, kilau tidak mengikuti sensor agar kaca tidak digambar ulang terus.
                        Triple(mode, settings.glassTiltLight && !recorded, settings.blurEffect && source != null)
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
        // Posted: the view has no display until it is attached.
        window.decorView.post {
            com.hoisly.launcher.ui.performance.PerformanceFrameRate.request(window.decorView, false)
        }
        // Home pressed while the Hoisly lock is still up: straight back to the lock screen, before Home draws.
        if (com.hoisly.launcher.lockscreen.HoislyLockGuard.engaged) {
            com.hoisly.launcher.lockscreen.HoislyLockGuard.bounce(this)
        }
        applyStatusBarVisibility(hidden = vm.editMode.value)
        // Android 12: the language was changed in settings while the home screen was paused.
        if (AppLanguage.isStale(this)) {
            recreate()
            return
        }
        // Cheap when nothing changed; also picks up a freshly granted file access permission.
        // Saat baru unlock, pekerjaan ini ditunda sampai spring selesai (paling lama 3 detik).
        lifecycleScope.launch {
            var waited = 0
            while (com.hoisly.launcher.lockscreen.UnlockHandoff.pending.value && waited < 3_000) {
                delay(50L)
                waited += 50
            }
            com.hoisly.launcher.controlcenter.A11yKeeper.ensure(this@MainActivity)
            vm.refreshWallpaper()
            vm.refreshWidgets()
            prefetchRecentPictures()
        }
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

    private var snapshotJob: Job? = null

    /**
     * Saat Home santai, ambil gambar terakhir aplikasi yang masih ada di recent (lewat Shizuku), supaya kartu
     * animasi buka aplikasi langsung menampilkan isinya. Tanpa Shizuku tidak melakukan apa-apa.
     */
    private fun prefetchRecentPictures() {
        snapshotJob?.cancel()
        snapshotJob = lifecycleScope.launch {
            // Tunggu animasi tutup / spring unlock selesai dulu.
            delay(SNAPSHOT_PREFETCH_DELAY_MS)
            val store = com.hoisly.launcher.ui.home.AppSnapshotStore
            val tasks = com.hoisly.launcher.controlcenter.RecentTasks.load(this@MainActivity) ?: return@launch
            // Daftar dibatasi 12: hanya buang yang lain kalau daftarnya pasti lengkap.
            if (tasks.size < 12) store.retainOnly(tasks.mapTo(HashSet()) { it.packageName })
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                tasks.distinctBy { it.packageName }.forEach { task ->
                    val shot = task.snapshot ?: return@forEach
                    runCatching {
                        val soft = shot.asAndroidBitmap().copy(android.graphics.Bitmap.Config.ARGB_8888, false) ?: return@runCatching
                        val picture = soft.asImageBitmap()
                        // Gambar hitam/polos (aplikasi aman atau belum tergambar) tidak dipakai.
                        // Hasil beresolusi rendah tidak menimpa gambar yang sudah ada.
                        if (store.isUsable(picture) && (!store.hasFor(task.packageName) || soft.width >= resources.displayMetrics.widthPixels / 2)) {
                            store.putFor(task.packageName, picture)
                        }
                    }
                }
            }
        }
    }

    override fun onPause() {
        snapshotJob?.cancel()
        super.onPause()
    }

    override fun onStart() {
        super.onStart()
        if (Build.VERSION.SDK_INT >= 35) {
            recordingCallback.accept(windowManager.addScreenRecordingCallback(mainExecutor, recordingCallback))
        }
        // Widgets of other apps only update while their host listens.
        vm.appWidgets.startListening()
    }

    override fun onStop() {
        super.onStop()
        if (Build.VERSION.SDK_INT >= 35) windowManager.removeScreenRecordingCallback(recordingCallback)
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
        // Home gesture (swipe up from the bottom edge) while an app is still opening: the opening is cancelled and the
        // window shrinks back into its icon; the app never starts.
        if (isHome && cancelLaunchIfPending()) return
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
        wallpaperHandler.removeCallbacks(wallpaperReload)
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
        var running = vm.appTransition.value
        // The app was started a while ago but Home is still in front (the app did not take over, e.g. it failed to
        // show or is translucent): that surface is stale and must not swallow this tap, or it needs a second tap.
        if (running != null && running.phase == AppTransitionPhase.Opening && appStarted && !liveRunning &&
            lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
            android.os.SystemClock.uptimeMillis() - appStartedAt > STALE_OPEN_MS
        ) {
            launchJob?.cancel()
            vm.endAppTransition(running.id)
            running = null
        }
        if (running != null) {
            // While the opening animation is still running (also after the app was started behind it) or the surface is
            // shrinking back, any icon may be tapped, the SAME app too: the running launch is replaced by this tap, so
            // tapping one icon again and again during the animation keeps working.
            val openingRunning = running.phase == AppTransitionPhase.Opening && launchJob?.isActive == true
            val closing = running.phase == AppTransitionPhase.Closing || running.phase == AppTransitionPhase.Cancelled
            if (!openingRunning && !closing) return
        }
        // Recording reorders the suggestion widgets (Home recomposes), so it waits until the animation is over.
        lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            delay(RECORD_LAUNCH_DELAY_MS)
            vm.launchStats.recordLaunch(app.key)
        }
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

    private val cancelLaunchBack = object : androidx.activity.OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            cancelLaunchIfPending()
        }
    }

    /**
     * Cancels an opening that is still animating and has not started the app yet (home swipe or back gesture).
     * `false` if there is nothing to cancel (no opening, or the app was already started: the normal return path handles it).
     */
    private fun cancelLaunchIfPending(): Boolean {
        if (appStarted || liveRunning) return false
        val t = vm.appTransition.value ?: return false
        if (t.phase != AppTransitionPhase.Opening) return false
        launchJob?.cancel()
        launchTargetKey = null
        return vm.cancelAppLaunch()
    }

    private var launchJob: Job? = null
    private var appStarted = false
    private var launchTargetKey: String? = null
    @Volatile private var liveRunning = false
    private var appStartedAt = 0L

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
        vm.launchedPackage = app.packageName
        launchJob = lifecycleScope.launch {
            // cached() is intentionally non-blocking and may return null for an icon that has
            // never been drawn. Starting the surface with that null icon painted a black card.
            // Resolve the real icon first; keep Home visible while it loads.
            // The icon pipeline can return null (icon spec not known yet right after start, or a failed render). The app's
            // own icon then draws the card, so every tap still animates instead of starting the app with no animation.
            val icon = try {
                icons.load(app, iconSizePx) ?: ownIcon(app)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                ownIcon(app)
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
            // Hoisly keeps the app's own picture (taken the first time its home page was up) even after the app left
            // Recents, so every later open animates with the same picture and never waits for the app to load again.
            // An app seen for the first time has no picture yet: it opens with the icon-coloured Hoisly card.
            // Never wait for the system's picture here (it cost up to 0.3 s between the tap and the first moving frame).
            // Work out the card colour off the UI thread; beginAppTransition then finds it cached.
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                com.hoisly.launcher.ui.home.iconSurfaceColor(icon)
            }
            val livePicture = com.hoisly.launcher.ui.home.AppSnapshotStore.peekFor(app.packageName)
                ?.takeIf { it.height > it.width }
            if (replace) vm.switchAppTransition(bounds, icon, livePicture, app.label) else vm.beginAppTransition(bounds, icon, livePicture, app.label)
            // LIVE OPEN: start the app now and let it load while the animation plays above it (accessibility overlay).
            val fxService = com.hoisly.launcher.controlcenter.ShadeService.running
            // A slowed animation must not delay the app: play it in the overlay while the app loads underneath.
            val prefsNow = vm.settings.state.value
            val slowed = com.hoisly.launcher.ui.home.AppMotion.openMs(prefsNow.openAnimationStyle, prefsNow.animationSpeedPercent) > 900
            if (!replace && prefsNow.openAnimationStyle != 1 && (com.hoisly.launcher.ui.home.LaunchFx.enabled || slowed) && fxService != null) {
                if (liveOpen(app, source, options, bounds, icon, livePicture, fxService)) return@launch
                // Live open could not start: Home's own surface ran hidden meanwhile, so it starts again from the icon
                // (otherwise the card would just pop up full-screen with no animation).
                vm.beginAppTransition(bounds, icon, livePicture, app.label)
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
            appStartedAt = android.os.SystemClock.uptimeMillis()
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
        liveRunning = true
        try {
            // Home stops drawing its own surface; the tapped icon is already hidden, so the picture of Home has no icon there.
            vm.liveSurface.value = true
            delay(LIVE_HOME_FRAME_MS)
            // Android allows one screenshot per ~333 ms; if one was just taken (or it failed), try once more.
            // A screenshot that was just taken (the service takes one a few times a second) makes the next one fail: retry a few times.
            var homeShot = fx.captureScreenFull()
            var tries = 0
            while (homeShot == null && tries < 4) { delay(50); homeShot = fx.captureScreenFull(); tries++ }
            if (homeShot == null) return false
            val style = vm.settings.state.value.openAnimationStyle
            val speed = vm.settings.state.value.animationSpeedPercent
            val color = vm.appTransition.value?.color ?: androidx.compose.ui.graphics.Color.Black
            val model = com.hoisly.launcher.ui.home.LaunchFx.Model(style, bounds, icon, color, picture, homeShot)
            val ms = com.hoisly.launcher.ui.home.AppMotion.openMs(style, speed)
            val ease = com.hoisly.launcher.ui.home.AppMotion.openEase(style)
            fxm.model = model
            fxm.fade = 1f
            fxm.drawn = false
            fxm.progress.snapTo(0f)
            fx.showLaunchFx()
            // The app may only start once the overlay really covers Home (first frame drawn), or it would flash.
            withTimeoutOrNull(800) { while (!fxm.drawn) delay(8) }
            if (!fxm.drawn) {
                // The overlay never appeared (window refused): use the old path, nothing was started yet.
                return false
            }
            // The card starts moving FIRST; the app is started a few frames later on a background thread. Starting a cold
            // app on the main thread (before this fix) froze the card at the icon during the app's first start, so the
            // first open of every app showed no animation. The start is not cancelled half way (a started launch must
            // be tracked), and a failed start ends the card at once.
            val startedOk = kotlinx.coroutines.coroutineScope {
                val card = launch { fxm.progress.animateTo(1f, androidx.compose.animation.core.tween(ms, easing = ease)) }
                delay(CARD_HEAD_START_MS)
                val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable + kotlinx.coroutines.Dispatchers.IO) {
                    startApp(app, source, options)
                }
                if (ok) {
                    // From here extra taps are ignored, exactly as before (the app really started).
                    started = true
                    appStarted = true
                    appStartedAt = android.os.SystemClock.uptimeMillis()
                    card.join()
                } else card.cancel()
                ok
            }
            if (!startedOk) {
                started = true
                vm.beginAppClosing()
                return true
            }
            // Card is full. A slow (cold) app is not in front yet: keep the full card until it is, but not for ever.
            withTimeoutOrNull(1500) { while (fx.frontPackage() != app.packageName) delay(30) }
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
            liveRunning = false
        }
        delay(Motion.APP_START_TIMEOUT_MS)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) vm.beginAppClosing()
        return true
    }

    /** The app's own launcher icon as a bitmap: last resort for the opening card when the icon loader gave nothing. */
    private suspend fun ownIcon(app: AppInfo): androidx.compose.ui.graphics.ImageBitmap? = runCatching {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val size = iconSizePx.coerceAtLeast(1)
            val drawable = app.ownDrawable(resources.displayMetrics.densityDpi)
            val bmp = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
            drawable.setBounds(0, 0, size, size)
            drawable.draw(android.graphics.Canvas(bmp))
            bmp.asImageBitmap()
        }
    }.getOrNull()

    /** Android 13+: solid-color splash, so the system draws no centered app icon that animates. */
    private fun ActivityOptions.withoutSplashAnimation(): ActivityOptions = apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            splashScreenStyle = android.window.SplashScreen.SPLASH_SCREEN_STYLE_SOLID_COLOR
        }
    }

    private fun startApp(app: AppInfo, source: android.graphics.Rect, options: Bundle?): Boolean = runCatching {
        app.slot?.let { slot ->
            return@runCatching slot.open(this).also { if (it) homeIntents.appLaunched() }
        }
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
        if (app.slot != null) return
        launcherApps.startAppDetailsActivity(app.component, app.user, null, null)
    }

    override fun uninstall(app: AppInfo) {
        if (app.slot != null) return
        startActivity(Intent(Intent.ACTION_DELETE, "package:${app.packageName}".toUri()))
    }

    override fun requestGlassAccess() {
        // Every Android version: ask Photos first, All files access only if that is not enough.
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
        val video = com.hoisly.launcher.data.WidgetPhotos.video(this, widgetId)
        val file = video.takeIf { it.isFile } ?: com.hoisly.launcher.data.WidgetPhotos.file(this, widgetId)
        if (!file.exists()) return pickWidgetPhoto(widgetId)
        val opened = runCatching {
            val uri = androidx.core.content.FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            val view = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, if (file == video) "video/mp4" else "image/jpeg")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            view.clipData = android.content.ClipData.newRawUri("photo", uri)
            startActivity(view)
        }.isSuccess
        if (!opened) openGallery()
    }

    override fun pickWidgetPhoto(widgetId: String) {
        pendingPhotoWidget = widgetId
        pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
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
        private const val RECORD_LAUNCH_DELAY_MS = 1200L
        /** An opened app that left Home in front for this long is treated as not started, so a new tap animates at once. */
        private const val STALE_OPEN_MS = 1500L
        private const val SNAPSHOT_PREFETCH_DELAY_MS = 800L
        /** The opening card moves this long before the app is started, so a cold start cannot freeze its first frames. */
        private const val CARD_HEAD_START_MS = 30L
        /** Time for Home to repaint without the tapped icon before its picture is taken (about 1-2 frames). */
        private const val LIVE_HOME_FRAME_MS = 24L
    }

    private fun Rect.toAndroidRect(): android.graphics.Rect =
        android.graphics.Rect(left.roundToInt(), top.roundToInt(), right.roundToInt(), bottom.roundToInt())
}
