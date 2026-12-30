package com.hoisly.launcher.controlcenter

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.app.KeyguardManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import com.akira.island.core.IslandBus
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.FrameLayout
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import com.hoisly.launcher.lockscreen.LockScreenPreferences
import com.hoisly.launcher.lockscreen.NotificationCenterBridge
import com.hoisly.launcher.lockscreen.NotificationCenterHost
import com.hoisly.launcher.lockscreen.NotificationCenterPreferences
import com.hoisly.launcher.lockscreen.NotificationCenterState
import com.hoisly.launcher.lockscreen.shouldStayOpen
import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import android.graphics.Bitmap
import android.provider.Settings
import android.view.Display
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext
import androidx.compose.ui.graphics.asAndroidBitmap
import kotlin.coroutines.resume
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Hosts the replacement shade. A small tap strip under the status bar icons opens it (portrait and
 * landscape), and a full-screen window draws the OxygenOS-style panel. There is no pull-down gesture.
 *
 * On the lock screen the tap strip is hidden, so the system shade keeps working there and
 * notification contents stay protected.
 */
open class ShadeService : AccessibilityService(), TileHost {

    companion object {
        @Volatile var running: ShadeService? = null
            private set
    }

    private lateinit var wm: WindowManager
    private val scope = CoroutineScope(
        SupervisorJob() + AndroidUiDispatcher.Main +
            kotlinx.coroutines.CoroutineExceptionHandler { _, t -> android.util.Log.w("OpShade", "coroutine failed", t) },
    )
    private val owner = OverlayOwner()

    private lateinit var controller: ShadeController
    lateinit var tiles: TileRepository
        private set

    private lateinit var handle: FrameLayout
    private lateinit var handlePill: View
    private lateinit var handleParams: WindowManager.LayoutParams
    // Recents strip: a second thin line; a double tap on it opens the system Recents.
    private lateinit var recents: FrameLayout
    private lateinit var recentsPill: View
    private lateinit var recentsParams: WindowManager.LayoutParams
    // iOS-style stacked app switcher (needs Shizuku for the task list and thumbnails).
    private lateinit var switcherRoot: FrameLayout
    private lateinit var switcherParams: WindowManager.LayoutParams
    private val switcherState = SwitcherState()
    private var switcherJob: Job? = null
    private var topPkg: String? = null
    /** Uptime (ms) when [topPkg] last changed; used to trust a screen picture only when the app had been in front for a while. */
    @Volatile private var topSince = 0L
    @Volatile private var nextShotAt = 0L
    /** Uptime (ms) of the last screenshot request of any kind: Android allows only one per ~333 ms. */
    @Volatile private var lastShotAt = 0L
    /** While a live open needs the one screenshot slot, the background snapshot loop stays away until this time. */
    @Volatile private var fxBusyUntil = 0L
    @Volatile private var shotBurstUntil = 0L
    // A picture waits here until the NEXT picture of the same app looks the same (so one taken while the app was
    // leaving, or Home itself, is never kept).
    @Volatile private var pendShot: ImageBitmap? = null
    /** First usable picture of the current visit of an app: normally its splash / loading screen. */
    @Volatile private var pendPkg: String? = null
    private val keyguard by lazy { getSystemService(KeyguardManager::class.java) }
    private lateinit var shadeRoot: FrameLayout
    private lateinit var shadeParams: WindowManager.LayoutParams
    // Cross-window blur can be switched at any time (battery saver, developer option...). It used to be read once at
    // start-up, which left the background stuck on the slow snapshot fallback: delayed, flickering, "ilang-ilang".
    private val blurState = androidx.compose.runtime.mutableStateOf(false)
    private var blurEnabled: Boolean
        get() = blurState.value
        set(v) { blurState.value = v }
    private val blurListener = java.util.function.Consumer<Boolean> { on -> blurEnabled = on; ShadeBackdrop.crossBlurAllowed.value = on; if (::shadeRoot.isInitialized) applyBlur(controller.expansion.value) }
    private var refreshJob: Job? = null

    override val context: Context get() = this

    private var wakePrepJob: Job? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            // HOISLY-WAKE-FIX: this runs on the main thread during screen off / on. Nothing here may throw: an exception here
            // kills the whole process (home, status bar and lock screen with it) and made the lock screen crash after waking.
            runCatching {
                // Status kunci berubah: panel bawaan dibuka lagi di layar kunci.
                mainHandler.postDelayed({ updateCcSwipe() }, 400L)
                if (i.action == Intent.ACTION_SCREEN_OFF) {
                    wakePrepJob?.cancel(); wakePrepJob = null
                    runCatching { hideSwitcher() }
                    runCatching { controller.closeNow() }
                    runCatching { if (::ncState.isInitialized) ncState.dismiss() }
                    statusBarRevealed = false
                    runCatching { com.hoisly.launcher.statusbar.StatusBarStore.setLandscapeGestureActive(false) }
                }
                if (i.action == Intent.ACTION_USER_PRESENT) mainHandler.postDelayed({ CcProjection.yielded = false; CcProjection.ensure(this@ShadeService) }, 250L)
                if (i.action == Intent.ACTION_SCREEN_ON || i.action == Intent.ACTION_USER_PRESENT) {
                    // Waking up: wallpaper reads can fail for a moment on some ROMs, which left the shade's blur / liquid glass reset
                    // or missing until the process restarted. Prepare it again (cheap when it is already there), a few tries, growing wait.
                    // Only ONE preparation runs at a time (SCREEN_ON and USER_PRESENT used to start two), and it runs off the main thread.
                    if (wakePrepJob?.isActive != true) {
                        wakePrepJob = scope.launch {
                            repeat(4) { attempt ->
                                ShadeBackdrop.cacheWallpaperBase(this@ShadeService)
                                ShadeBackdrop.prepareProvisional(this@ShadeService)
                                if (ShadeBackdrop.provisionalReady()) return@launch
                                kotlinx.coroutines.delay(400L shl attempt)
                            }
                        }
                    }
                }
                // The Hoisly lock screen is driven by ScreenStateController (its own single receiver).
                updateHandle()
            }.onFailure { android.util.Log.w("OpShade", "screen receiver failed", it) }
        }
    }

    private var assistive: AssistiveTouch? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        A11yKeeper.markRunning(this)
        A11yKeeper.ensure(this)
        running = this
        // Tunggu Shizuku tersambung. Tidak perlu bila blur live sistem aktif.
        CcProjection.watch(this)
        mainHandler.postDelayed({ CcProjection.ensure(this@ShadeService) }, 1500L) // cadangan tanpa Shizuku
        scope.launch { PowerAssist.apply(this@ShadeService) }
        assistive = AssistiveTouch(this).also { it.start() }
        com.hoisly.launcher.ui.icon.LabelColor.load(this)
        wm = getSystemService(WindowManager::class.java)
        watchDisplayRotation()
        owner.start()
        tiles = TileRepository(this)
        blurEnabled = wm.isCrossWindowBlurEnabled
        ShadeBackdrop.crossBlurAllowed.value = blurEnabled
        try { wm.addCrossWindowBlurEnabledListener(mainExecutor, blurListener) } catch (_: Throwable) {}

        val dm = resources.displayMetrics
        // Layouts are proportional to the OnePlus 12's 360dp width, so distances scale the same way.
        val unit = dm.density * (dm.widthPixels / dm.density / 360f)
        controller = ShadeController(
            scope,
            openDistance = 260f * unit,
            expandDistance = 220f * unit,
            flingVelocity = 250f * dm.density,
            onShownChange = ::setShadeShown,
            fullStage = { if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) 2f else 1f },
        )

        ControlCenterPreferences.init(this)
        startAppSnapshots()
        addShadeWindow()
        addHandleWindow()
        addCcSwipeWindow()
        addRecentsWindow()
        addSwitcherWindow()
        // Notification Center over every app: added last so its strip and sheet sit above the other overlays.
        NotificationCenterPreferences.init(this)
        addNotificationCenterWindows()
        scope.launch { blurredWallpaper() } // warm the cache so the first open is instant
        scope.launch { ShadeBackdrop.cacheWallpaperBase(this@ShadeService); ShadeBackdrop.prepareProvisional(this@ShadeService) }
        ShadeBackdrop.provisionalAllowed = { topPkg == null || topPkg == packageName }
        // Have the blurred backdrop of the current screen ready before the first pull.
        ShadeBackdrop.schedulePrefetch(this, 1500)
        ShadeBackdrop.shadeExpansion = { if (::controller.isInitialized) controller.expansion.value else 0f }
        scope.launch { ControlCenterPreferences.state.collect { prefs ->
            if (!prefs.controlCenterEnabled && ::controller.isInitialized) controller.closeNow()
            if (!prefs.volumeHudEnabled) volumeHud.remove()
            applyHandleGeometry()
            applyCcSwipeGeometry()
            updateHandle()
            updateCcSwipe()
            if (::shadeRoot.isInitialized) applyBlur(controller.expansion.value)
        } }

        // Backdrop picture arrived or was cleared: switch the window-blur gap filler on or off.
        scope.launch { ShadeBackdrop.backdrop.collect { if (::shadeRoot.isInitialized) applyBlur(controller.expansion.value) } }

        scope.launch { NotificationCenterPreferences.state.collect { applyNcStripGeometry(); updateNcStrip() } }
        scope.launch { LockScreenPreferences.state.collect { updateNcStrip() } }
        scope.launch {
            snapshotFlow { ncState.visible to ncState.active }.collect { (visible, active) ->
                setNcShown(visible, active)
                updateHandle()
            }
        }

        registerReceiver(screenReceiver, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        })
        updateHandle()
        // Reboot / service restart: the screen-on broadcast already happened before this service existed, so
        // without this the lock screen would only appear after the NEXT screen-on. Show it right now instead.
        com.hoisly.launcher.lockscreen.ScreenStateController.start(this)
        com.hoisly.launcher.lockscreen.ScreenStateController.showIfNeeded(this, requireLocked = true)

        scope.launch {
            snapshotFlow { controller.expansion.value }.collect { expansion ->
                applyBlur(expansion)
                if (::shadeRoot.isInitialized && shadeRoot.visibility == View.VISIBLE) setShadeTouchable(controller.wantsOpen)
                updateHandle()
                val landscape = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
                // Keep the custom status bar visible between the first and second landscape pulls.
                com.hoisly.launcher.statusbar.StatusBarStore.setLandscapeGestureActive(landscape && (expansion > 0.01f || controller.isOpen || statusBarRevealed))
            }
        }
        scope.launch {
            // The fixed status bar steps aside as soon as the Control Center is on its way in: the shade draws its
            // own status row at the top of the panel, which rides down with it. Hysteresis keeps it from flickering.
            var hidden = false
            snapshotFlow { controller.expansion.value }.collect { expansion ->
                val next = if (expansion > 0.12f) true else if (expansion < 0.04f) false else hidden
                if (next != hidden) {
                    hidden = next
                    com.hoisly.launcher.statusbar.StatusBarStore.setControlCenterShown(next)
                }
            }
        }
    }

    // While SystemUI opens a dialog we asked for (the output switcher), don't treat it as the system shade.
    private var allowSystemUiUntil = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Window-list changes often carry no package name, so this comes before the package check.
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED || event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val shown = runCatching { windows.any { it.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_INPUT_METHOD } }.getOrDefault(false)
            if (shown != keyboardShown) { keyboardShown = shown; updateRecents() }
        }
        val pkg = event?.packageName?.toString() ?: return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && pkg != "com.android.systemui" && !isForeignImePackage(pkg)) {
            if (!(pkg == packageName && switcherState.shown)) {
                if (topPkg != pkg) {
                    topSince = android.os.SystemClock.uptimeMillis()
                    // The app that was in front is leaving: pictures from its last moments (system shrink motion) are dropped,
                    // the newest clean one stays as "the app as last seen".
                    topPkg?.let { com.hoisly.launcher.ui.home.AppSnapshotStore.seal(it, topSince) }
                    // A new app is in front: the first picture is taken about 0.2 s later, then quickly a few times
                    // while it settles (see startAppSnapshots).
                    shotBurstUntil = topSince + SNAPSHOT_BURST_MS
                    nextShotAt = topSince + SNAPSHOT_FIRST_MS
                    pendShot = null; pendPkg = null
                }
                topPkg = pkg
                LocationPill.onApp(this, pkg)
                // The kept blurred backdrop belongs to the old screen: drop it and prepare the new one in the background.
                ShadeBackdrop.onForegroundChanged(this)
            }
            // Another app came to the front while the shade is up (or being pulled): the backdrop follows it at once.
            // The user went to another app / Home while the switcher was up: get out of the way.
            if (::switcherRoot.isInitialized && switcherState.shown && pkg != packageName) hideSwitcher(launched = true)
        }
        if (::ncState.isInitialized && ncState.visible && event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            pkg != packageName && pkg != "com.android.systemui" && !isForeignImePackage(pkg) &&
            pkg != ncFrontPkg && android.os.SystemClock.uptimeMillis() - ncOpenedAt > 1200L
        ) {
            // A different app came to the front (home gesture, an app opened some other way): put the sheet away.
            ncState.dismiss()
        }
        if (pkg == "com.android.systemui" && controller.isOpen && android.os.SystemClock.uptimeMillis() > allowSystemUiUntil &&
            event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        ) {
            performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
        }
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || pkg == packageName || pkg == "com.android.systemui") return
        if (!controller.isOpen) {
            // Remember what is on screen under the shade.
            frontPkg = pkg
            return
        }
        // Another app took over (home gesture, an app opened from a tile): get out of the way. But
        // the app that was already under the shade also reports a window change when it gets focus
        // back, e.g. after the system shade we dismissed closes; that must not close ours.
        val sinceOpen = android.os.SystemClock.uptimeMillis() - openedAt
        if (pkg == frontPkg) return
        if (sinceOpen < REFOCUS_GRACE_MS) {
            // While we are still dismissing the system shade (takeOverFromSystemShade), a window change
            // is the app under the shade getting focus back; adopt it as the front app.
            android.util.Log.d("OpShade", "ignored window change from $pkg (${sinceOpen}ms after open)")
            frontPkg = pkg
            return
        }
        android.util.Log.d("OpShade", "closing: $pkg came to front")
        frontPkg = pkg
        controller.close()
    }

    private val SNAPSHOT_TICK_MS = 20L
    /** First picture of a freshly opened app, after it came to front. */
    private val SNAPSHOT_FIRST_MS = 30L
    /** Pictures come this fast while an app settles after opening, then every [SNAPSHOT_INTERVAL_MS]. */
    private val SNAPSHOT_BURST_MS = 3000L
    private val SNAPSHOT_BURST_INTERVAL_MS = 340L
    private val SNAPSHOT_INTERVAL_MS = 400L
    private val SAME_PICTURE_DIFF = 10f
    /** An app whose picture never changes after opening (a still app) gets its picture after this long. */
    private val SPLASH_FALLBACK_MS = 900L
    private val SNAPSHOT_LONG_SIDE = 1100f
    private var frontPkg: String? = null
    private var openedAt = 0L
    /** Covers the dismiss loop in takeOverFromSystemShade, which runs for about 1.5 s. */
    private val REFOCUS_GRACE_MS = 1600L
    private val BLUR_STEPS = 24
    /** Strongest system window blur (slider at 100%) used for the real-time backdrop. */
    private val WINDOW_BLUR_MAX_DP = 60f
    /** The strips are usable again once a closing panel is below this expansion (no waiting for the spring to end). */
    private val STRIP_BACK_AT = 0.3f
    /** How far the Control Center follows a finger on its swipe strip (1 = pixel for pixel). */
    private val CC_PULL_GAIN = 1.25f

    override fun onInterrupt() {}

    // Hoisly's own fixed iOS-style volume HUD (portrait + landscape); the hardware volume keys are consumed here.
    private val volumeHud by lazy { HoislyVolumeHud(this, getSystemService(WindowManager::class.java)) }

    override fun onKeyEvent(event: android.view.KeyEvent): Boolean {
        ControlCenterPreferences.init(this)
        val on = ControlCenterPreferences.state.value.volumeHudEnabled
        if (!on) { volumeHud.remove(); return super.onKeyEvent(event) }
        return volumeHud.onKey(event) || super.onKeyEvent(event)
    }

    private val rotationListener = object : android.hardware.display.DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {}
        override fun onDisplayRemoved(displayId: Int) {}
        override fun onDisplayChanged(displayId: Int) {
            if (displayId != Display.DEFAULT_DISPLAY) return
            val rotation = getSystemService(android.hardware.display.DisplayManager::class.java)
                ?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: return
            // Remembered for the app-close animation (Home itself is portrait-only, so its own turns are no hint).
            com.hoisly.launcher.ui.home.AppOrientationHint.onDisplayRotation(rotation)
        }
    }

    private fun watchDisplayRotation() {
        getSystemService(android.hardware.display.DisplayManager::class.java)
            ?.registerDisplayListener(rotationListener, android.os.Handler(android.os.Looper.getMainLooper()))
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (newConfig.orientation != Configuration.ORIENTATION_LANDSCAPE) {
            statusBarRevealed = false
            com.hoisly.launcher.statusbar.StatusBarStore.setLandscapeGestureActive(false)
        }
        applyHandleGeometry()
        applyNcStripGeometry()
        updateHandle()
    }

    override fun onDestroy() {
        // A normal switch-off lands here; a force-stop ("clear all") does not, so the flag then stays on and Home restores it.
        A11yKeeper.markStopped(this)
        // Kembalikan panel bawaan: tanpa Hoisly, pengguna harus tetap bisa membukanya.
        ShadeBlock.set(false, com.hoisly.launcher.statusbar.CleanBarController.isActive(this))
        runCatching { volumeHud.remove() }
        runCatching { assistive?.stop() }
        com.hoisly.launcher.statusbar.StatusBarStore.setControlCenterShown(false)
        try { wm.removeCrossWindowBlurEnabledListener(blurListener) } catch (_: Throwable) {}
        try { wm.removeView(ccSwipe) } catch (_: Exception) {}
        runCatching { getSystemService(android.hardware.display.DisplayManager::class.java)?.unregisterDisplayListener(rotationListener) }
        CcProjection.release()
        running = null
        com.hoisly.launcher.statusbar.StatusBarStore.setLandscapeGestureActive(false)
        try { unregisterReceiver(screenReceiver) } catch (_: Exception) {}
        com.hoisly.launcher.lockscreen.ScreenStateController.stop(this)
        try { wm.removeView(handle) } catch (_: Exception) {}
        try { wm.removeView(recents) } catch (_: Exception) {}
        try { wm.removeView(ncStrip) } catch (_: Exception) {}
        try { wm.removeView(panelRoot) } catch (_: Exception) {}
        owner.destroy()
        scope.cancel()
        super.onDestroy()
    }

    // region windows

    private fun statusBarHeight(): Int {
        val id = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else (24 * resources.displayMetrics.density).roundToInt()
    }

    private fun baseParams(height: Int, flags: Int) = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT, height,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        flags or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        fitInsetsTypes = 0
    }

    // One window hosts the shade, the Recents switcher and the Notification Center (one surface, not three).
    // shadeParams / switcherParams / ncParams only describe what each panel wants; syncPanel() merges them.
    private lateinit var panelRoot: FrameLayout
    private lateinit var panelParams: WindowManager.LayoutParams

    private fun addPanelWindow() {
        panelRoot = object : FrameLayout(this) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                // Back goes to the top-most visible panel, even when no child holds view focus.
                for (i in childCount - 1 downTo 0) {
                    val child = getChildAt(i)
                    if (child.visibility == View.VISIBLE) return child.dispatchKeyEvent(event)
                }
                return super.dispatchKeyEvent(event)
            }
        }
        owner.attach(panelRoot)
        listOf(shadeRoot, switcherRoot, ncRoot).forEach {
            panelRoot.addView(it, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        }
        panelRoot.visibility = View.GONE
        panelParams = baseParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
        ).apply {
            title = "HoislyPanels"
            // Always request the live blur-behind: the system ignores it while blur is off and uses it the moment it is on.
            flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
            blurBehindRadius = 0
        }
        wm.addView(panelRoot, panelParams)
    }

    private fun syncPanel() {
        if (!::panelRoot.isInitialized) return
        val active = listOf(shadeRoot to shadeParams, switcherRoot to switcherParams, ncRoot to ncParams)
            .filter { it.first.visibility == View.VISIBLE }
        var flags = panelParams.flags
        for (flag in intArrayOf(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)) {
            val wanted = active.any { it.second.flags and flag == 0 }
            flags = if (wanted) flags and flag.inv() else flags or flag
        }
        panelParams.flags = flags
        panelParams.blurBehindRadius = active.maxOfOrNull { it.second.blurBehindRadius } ?: 0
        panelParams.preferredRefreshRate = active.maxOfOrNull { it.second.preferredRefreshRate } ?: 0f
        panelParams.preferredDisplayModeId = if (panelParams.preferredRefreshRate > 0f) bestMode.modeId else 0
        panelRoot.visibility = if (active.isEmpty()) View.GONE else View.VISIBLE
        try { wm.updateViewLayout(panelRoot, panelParams) } catch (_: Exception) {}
    }

    private fun addShadeWindow() {
        shadeRoot = object : FrameLayout(this) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                    if (event.action == KeyEvent.ACTION_UP) {
                        if (controller.expansion.value > 1.01f) controller.open(1f) else controller.close()
                    }
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }
        owner.attach(shadeRoot)
        val compose = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindowOrReleasedFromPool)
            setContent { com.hoisly.launcher.ui.theme.HoislyFontScope {
                ShadePanel(
                    controller = controller,
                    tiles = tiles,
                    host = this@ShadeService,
                )
             }}
        }
        shadeRoot.addView(compose, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        shadeRoot.visibility = View.GONE
        shadeParams = baseParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
        ).apply {
            title = "OpShade"
            // Always request the live blur-behind: the system ignores it while blur is off and uses it the moment it is on.
            flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
            blurBehindRadius = 0
        }
    }

    private fun setShadeShown(shown: Boolean) {
        if (shown) openedAt = android.os.SystemClock.uptimeMillis()
        val f = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        shadeParams.flags = if (shown) shadeParams.flags and f.inv() else shadeParams.flags or f
        shadeTouchable = shown
        if (!shown) { shadeParams.blurBehindRadius = 0; ShadeBackdrop.stopLive(); ShadeBackdrop.clear(); CcOneShot.end(); CcProjection.ensure(this) }
        else {
            // Kalau panel bawaan HP sedang ditutupi, jangan difoto: pakai wallpaper.
            if (!controller.systemCover.value) CcOneShot.beginIfIdle(this, ControlCenterPreferences.state.value.blurIntensity)
            scope.launch { ShadeBackdrop.cacheWallpaperBase(this@ShadeService); ShadeBackdrop.prepareProvisional(this@ShadeService) }
            // Dengan blur bawaan, screenshot berulang tidak dipakai (hemat baterai, tanpa delay).
            // Instant stand-in picture (the app's last stored one) until the first live capture lands.
            // (no stored-picture stand-in any more: it was often the PREVIOUS app, which flashed before the real picture)
            // If no fresh screenshot has arrived after a moment, show the app's last stored picture instead of the wallpaper.
            mainHandler.postDelayed({
                if (controller.wantsOpen || controller.expansion.value > 0.01f) {
                    // (no stored-picture stand-in any more: it was often the PREVIOUS app, which flashed before the real picture)
                }
            }, 180L)
        }
        shadeRoot.visibility = if (shown) View.VISIBLE else View.GONE
        if (shown) applyBlur(controller.expansion.value)
        // Pixel's adaptive refresh rate maps the "high" category to 90 Hz on this panel,
        // so ask for the panel's full 120 Hz explicitly while the shade is on screen.
        shadeParams.preferredRefreshRate = if (shown) maxRefreshRate else 0f
        setFrameRateVote(shadeRoot, if (shown) maxRefreshRate else View.REQUESTED_FRAME_RATE_CATEGORY_DEFAULT)
        syncPanel()
        // The swipe / tap strips follow wantsOpen + expansion. A close that ends with the expansion unchanged (a short pull
        // released at once) fires no expansion event, so refresh them here: they must always come back.
        updateHandle()

        refreshJob?.cancel()
        if (shown) {
            refreshJob = scope.launch {
                while (isActive) {
                    tiles.refresh()
                    delay(1000)
                }
            }
        }
    }

    // Mode layar tercepat pada resolusi yang sedang dipakai (90/120 Hz bila ada).
    private val bestMode: android.view.Display.Mode by lazy {
        @Suppress("DEPRECATION")
        val display = wm.defaultDisplay
        val now = display.mode
        display.supportedModes
            .filter { it.physicalWidth == now.physicalWidth && it.physicalHeight == now.physicalHeight }
            .maxByOrNull { it.refreshRate } ?: now
    }

    private val maxRefreshRate: Float by lazy {
        @Suppress("DEPRECATION")
        bestMode.refreshRate
    }

    private fun setFrameRateVote(v: View, rate: Float) {
        if (Build.VERSION.SDK_INT >= 35) v.requestedFrameRate = rate
        if (v is android.view.ViewGroup) for (i in 0 until v.childCount) setFrameRateVote(v.getChildAt(i), rate)
    }

    private fun applyBlur(expansion: Float) {
        // HOISLY-CC-NATIVE-BLUR: blur bawaan Android (live, tiap frame) dipakai selama HP mengizinkan. Tidak menunggu
        // screenshot, jadi tidak ada delay. Kalau dimatikan HP, ShadePanel jatuh ke gambar blur CPU yang lama.
        val prefs = ControlCenterPreferences.state.value
        val gap = false // CC selalu memburamkan sendiri, tidak bergantung blur sistem
        if (ShadeBackdrop.windowBlur.value != gap) ShadeBackdrop.windowBlur.value = gap
        val target = if (gap) {
            val steps = expansion.coerceIn(0f, 1f) * 48
            (WINDOW_BLUR_MAX_DP * prefs.blurIntensity * resources.displayMetrics.density * (steps.roundToInt() / 48f)).roundToInt()
        } else 0
        // Also re-sync when the real panel window is out of step (it only follows the shade while the shade is visible).
        val panelOut = ::panelParams.isInitialized && ::shadeRoot.isInitialized && shadeRoot.visibility == View.VISIBLE && panelParams.blurBehindRadius != target
        if (shadeParams.blurBehindRadius != target || panelOut) {
            shadeParams.blurBehindRadius = target
            syncPanel()
        }
    }

    /** True while the shade window takes touches. A closing shade lets them through at once (no invisible overlay). */
    private var shadeTouchable = false

    private fun setShadeTouchable(on: Boolean) {
        if (!::shadeParams.isInitialized || shadeTouchable == on) return
        shadeTouchable = on
        val f = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        shadeParams.flags = if (on) shadeParams.flags and f.inv() else shadeParams.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        syncPanel()
    }

    /** Full physical screen in pixels (system bars included), so a strip can reach the very edge of the bezel. */
    private fun realScreen(): android.graphics.Point {
        val pt = android.graphics.Point()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val b = wm.maximumWindowMetrics.bounds
            pt.set(b.width(), b.height())
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealSize(pt)
        }
        if (pt.x <= 0 || pt.y <= 0) pt.set(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)
        return pt
    }

    /**
     * Lowest window top for a strip window: the thin line sits in the middle of the window, so the window may hang
     * past the bottom of the screen until the line itself is 1 dp from the physical edge (flush with the bezel).
     */
    private fun maxStripTop(p: WindowManager.LayoutParams, screenH: Int): Int {
        val d = resources.displayMetrics.density
        val pillHalf = (2.5f * d).roundToInt().coerceAtLeast(2) / 2f
        return (screenH - pillHalf - 1f * d - p.height / 2f).roundToInt().coerceAtLeast(0)
    }

    /** Puts an overlay window so that its line is centred at (fx, fy) of the screen; fy = 1 is flush with the bottom bezel. */
    private fun placeFree(p: WindowManager.LayoutParams, fx: Float, fy: Float) {
        val scr = realScreen()
        p.gravity = Gravity.TOP or Gravity.START
        p.x = (fx * scr.x - p.width / 2f).roundToInt().coerceIn(0, (scr.x - p.width).coerceAtLeast(0))
        p.y = (fy * scr.y - p.height / 2f).roundToInt().coerceIn(0, maxStripTop(p, scr.y))
    }

    /**
     * Long press (~0.5 s, the strip thickens and the phone vibrates) then drag moves a strip anywhere on
     * screen; the drop position is saved. A normal tap, swipe or double tap is never affected.
     */
    private inner class StripDragger(
        private val view: View,
        private val cue: View,
        private val params: () -> WindowManager.LayoutParams,
        private val canMove: () -> Boolean,
        private val onDrop: (Float, Float) -> Unit,
    ) {
        private val touchSlop = ViewConfiguration.get(this@ShadeService).scaledTouchSlop
        private var downX = 0f
        private var downY = 0f
        private var active = false
        private val begin = Runnable {
            if (canMove()) {
                active = true
                view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                cue.alpha = 1f
                cue.animate().scaleY(2.4f).setDuration(120).start()
            }
        }

        fun down(e: MotionEvent) {
            active = false
            downX = e.rawX
            downY = e.rawY
            view.postDelayed(begin, 550L)
        }

        /** True while a drag is in progress (the event is consumed). */
        fun move(e: MotionEvent): Boolean {
            if (!active) {
                if (abs(e.rawX - downX) > touchSlop || abs(e.rawY - downY) > touchSlop) view.removeCallbacks(begin)
                return false
            }
            val p = params()
            val scr = realScreen()
            p.gravity = Gravity.TOP or Gravity.START
            p.x = (e.rawX - p.width / 2f).roundToInt().coerceIn(0, (scr.x - p.width).coerceAtLeast(0))
            p.y = (e.rawY - p.height / 2f).roundToInt().coerceIn(0, maxStripTop(p, scr.y))
            try { wm.updateViewLayout(view, p) } catch (_: Exception) {}
            return true
        }

        /** True if this gesture was a drag, so the caller must not treat it as a tap or swipe. */
        fun up(e: MotionEvent, canceled: Boolean = false): Boolean {
            view.removeCallbacks(begin)
            if (!active) return false
            active = false
            cue.animate().scaleY(1f).setDuration(120).start()
            if (!canceled) {
                val scr = realScreen()
                onDrop((e.rawX / scr.x).coerceIn(0f, 1f), (e.rawY / scr.y).coerceIn(0f, 1f))
            }
            updateHandle()
            return true
        }
    }

    /**
     * A thin line under the status bar icons (right side). One tap opens the panel: no swipe, no zone
     * that covers an app's toolbar, and SystemUI's own shade is never involved. Works in portrait and
     * landscape. At 0% opacity the line is invisible but the touch box still works.
     */
    @SuppressLint("ClickableViewAccessibility")
    private fun addHandleWindow() {
        val d = resources.displayMetrics.density
        handle = FrameLayout(this)
        handlePill = View(this).apply {
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                cornerRadius = 2 * d
                setColor(android.graphics.Color.WHITE)
            }
        }
        handle.addView(handlePill, FrameLayout.LayoutParams((ControlCenterPreferences.state.value.handleLength * d).roundToInt(), (2.5f * d).roundToInt().coerceAtLeast(2), Gravity.CENTER))
        handle.contentDescription = "Buka Control Center"
        handle.setOnClickListener { onHandleTap() } // also serves TalkBack / accessibility clicks
        val slop = ViewConfiguration.get(this).scaledTouchSlop
        var downX = 0f
        var downY = 0f
        val handleDrag = StripDragger(
            view = handle,
            cue = handlePill,
            params = { handleParams },
            canMove = {
                val p = ControlCenterPreferences.state.value
                p.handleEnabled && !(landscapeGated() && !statusBarRevealed)
            },
            onDrop = { fx, fy -> ControlCenterPreferences.update(this) { it.copy(handleFree = true, handleX = fx, handleY = fy) } },
        )
        handle.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = e.rawX; downY = e.rawY; handleDrag.down(e); startOneShot() }
                MotionEvent.ACTION_MOVE -> handleDrag.move(e)
                MotionEvent.ACTION_CANCEL -> handleDrag.up(e, canceled = true)
                MotionEvent.ACTION_UP -> if (!handleDrag.up(e)) {
                    val dy = e.rawY - downY
                    val dx = e.rawX - downX
                    if (dy > slop * 2 && dy > kotlin.math.abs(dx)) onHandleSwipe()
                    else if (kotlin.math.abs(dy) <= slop * 2 && kotlin.math.abs(dx) <= slop * 2) v.performClick()
                }
            }
            true
        }
        handleParams = WindowManager.LayoutParams(
            ((ControlCenterPreferences.state.value.handleLength + 24f) * d).roundToInt(), (28 * d).roundToInt(),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            title = "OpShadeHandle"
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        applyHandleGeometry(attach = false)
        wm.addView(handle, handleParams)
        updateHandle()
    }

    /** True while Hoisly's status bar is kept on screen in landscape (it stays until the strip is tapped). */
    private var statusBarRevealed = false

    /** Hides the revealed Hoisly status bar again if nobody tapped the strip (no leftover bar over a game). */
    private val hideRevealRunnable = Runnable {
        if (statusBarRevealed && !controller.isOpen) setStatusBarRevealed(false)
    }

    private fun setStatusBarRevealed(on: Boolean) {
        statusBarRevealed = on
        if (::handle.isInitialized) {
            handle.removeCallbacks(hideRevealRunnable)
            if (on) handle.postDelayed(hideRevealRunnable, 6000L)
        }
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        com.hoisly.launcher.statusbar.StatusBarStore.setLandscapeGestureActive(
            landscape && (on || controller.isOpen || controller.expansion.value > 0.01f),
        )
        updateHandle()
    }

    /** Landscape with Hoisly's status bar hidden at rest (games etc.): the strip must be "unlocked" by a swipe first. */
    private fun landscapeGated(): Boolean {
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        // Strips switched off in landscape = no strip at all, so there is nothing to "unlock" either.
        return landscape && !ControlCenterPreferences.state.value.disableStripsInLandscape && barHiddenAtRestInLandscape()
    }

    private fun stripsDisabledInLandscape(): Boolean =
        resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE


    private fun barHiddenAtRestInLandscape(): Boolean {
        val bar = com.hoisly.launcher.statusbar.StatusBarStore.state.value
        return bar.enabled && bar.hideInLandscape
    }

    /**
     * Swipe down on the (invisible) strip zone. Only used in landscape, where games hide the phone's status bar
     * and Hoisly's own bar is hidden at rest: the first swipe reveals Hoisly's status bar AND makes the strip
     * visible/tappable. Portrait ignores swipes; the Control Center is opened by tapping the strip.
     */
    private fun onHandleSwipe() {
        if (landscapeGated() && !statusBarRevealed) setStatusBarRevealed(true)
    }

    /**
     * Tap on the strip. In landscape (status bar hidden at rest) the strip only works after the first swipe has
     * revealed the status bar; before that a tap does nothing, so it never disturbs a game. Once revealed, the
     * tap opens the Control Center and the status bar goes back to hidden when the Control Center closes.
     */
    private fun onHandleTap() {
        val prefs = ControlCenterPreferences.state.value
        if (!prefs.controlCenterEnabled || !prefs.handleEnabled || stripsDisabledInLandscape()) return
        val gated = landscapeGated()
        if (gated && !statusBarRevealed) return
        startOneShot()
        tiles.refresh()
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        // Landscape has two stages (1 = status bar only, 2 = the Control Center itself): go straight to 2.
        controller.open(if (landscape) 2f else 1f)
        if (gated) {
            // The panel keeps the bar on while it is open; afterwards the bar hides again (no leftover reveal).
            statusBarRevealed = false
            com.hoisly.launcher.statusbar.StatusBarStore.setLandscapeGestureActive(true)
        }
    }

    private fun startOneShot() {
        if (controller.expansion.value < 0.02f) CcOneShot.begin(this, ControlCenterPreferences.state.value.blurIntensity)
    }

    /** The touch box straddles the bottom edge of the status bar, so the line sits right under the icons. */
    private fun applyHandleGeometry(attach: Boolean = true) {
        if (!::handleParams.isInitialized) return
        val d = resources.displayMetrics.density
        handleParams.x = (12 * d).roundToInt()
        val length = ControlCenterPreferences.state.value.handleLength
        handleParams.width = ((length + 24f) * d).roundToInt()
        if (::handlePill.isInitialized) {
            (handlePill.layoutParams as? FrameLayout.LayoutParams)?.let { it.width = (length * d).roundToInt(); handlePill.layoutParams = it }
        }
        handleParams.y = (statusBarHeight() - 14 * d).roundToInt().coerceAtLeast(0)
        val free = ControlCenterPreferences.state.value
        if (free.handleFree) placeFree(handleParams, free.handleX, free.handleY)
        else handleParams.gravity = Gravity.TOP or Gravity.END
        if (attach && ::handle.isInitialized && handle.isAttachedToWindow) {
            try { wm.updateViewLayout(handle, handleParams) } catch (_: Exception) {}
        }
        applyRecentsGeometry(attach)
    }

    /** Hidden only while the panel is open or the phone is locked; opacity comes from the setting. */
    private fun updateHandle() {
        if (!::handle.isInitialized || !::controller.isInitialized) return
        val prefs = ControlCenterPreferences.state.value
        val show = prefs.controlCenterEnabled && prefs.handleEnabled && !stripsDisabledInLandscape() &&
            !keyguard.isKeyguardLocked && !controller.wantsOpen && controller.expansion.value < STRIP_BACK_AT && !ncVisible()
        // Landscape + status bar hidden at rest: the strip stays invisible until the first swipe reveals the bar.
        handlePill.alpha = if (landscapeGated() && !statusBarRevealed) 0f else ControlCenterPreferences.state.value.handleAlpha
        val vis = if (show) View.VISIBLE else View.GONE
        if (handle.visibility != vis) handle.visibility = vis
        // GONE alone is not sufficient for every OEM WindowManager: explicitly remove this
        // overlay from input dispatch while disabled/hidden (especially in landscape games).
        if (::handleParams.isInitialized && handle.isAttachedToWindow) {
            // The invisible strip must stay touchable while the bar is still hidden: the reveal swipe lands
            // on it (a tap there does nothing, see onHandleTap). Only when strips are off is it untouchable.
            val touchable = show
            val newFlags = if (touchable) handleParams.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
                else handleParams.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            if (newFlags != handleParams.flags) {
                handleParams.flags = newFlags
                try { wm.updateViewLayout(handle, handleParams) } catch (_: Exception) {}
            }
        }
        updateRecents()
        updateCcSwipe()
        updateNcStrip()
    }

    // region recents strip

    /**
     * Second strip, on the left (or centre) under the status bar. Double tap = system Recents.
     * One tap does nothing, so a stray touch never disturbs the app underneath. Same rules as the
     * Control Center strip: hidden on the lock screen and while the panel is open, and in landscape
     * with the status bar hidden at rest it only works after the first reveal swipe.
     */
    @SuppressLint("ClickableViewAccessibility")
    private fun addRecentsWindow() {
        val d = resources.displayMetrics.density
        val prefs = ControlCenterPreferences.state.value
        recents = FrameLayout(this)
        recentsPill = View(this).apply {
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                cornerRadius = 2 * d
                setColor(android.graphics.Color.WHITE)
            }
        }
        recents.addView(recentsPill, FrameLayout.LayoutParams((prefs.recentsLength * d).roundToInt(), (2.5f * d).roundToInt().coerceAtLeast(2), Gravity.CENTER))
        recents.contentDescription = "Buka aplikasi terbaru"
        recents.setOnClickListener { openRecents() } // TalkBack / accessibility activation
        val slop = ViewConfiguration.get(this).scaledTouchSlop
        var downX = 0f
        var downY = 0f
        var opened = false
        val recentsDrag = StripDragger(
            view = recents,
            cue = recentsPill,
            params = { recentsParams },
            canMove = { false },
            onDrop = { fx, fy -> ControlCenterPreferences.update(this) { it.copy(recentsFree = true, recentsX = fx, recentsY = fy) } },
        )
        recents.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = e.rawX; downY = e.rawY; opened = false; recentsDrag.down(e) }
                MotionEvent.ACTION_MOVE -> {
                    recentsDrag.move(e)
                    // Open as soon as the finger has clearly gone up, without waiting for it to lift.
                    val up = downY - e.rawY
                    if (!opened && up > slop * 2 && up > abs(e.rawX - downX)) {
                        opened = true
                        v.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                        openRecents()
                    }
                }
                MotionEvent.ACTION_UP -> if (!recentsDrag.up(e) && !opened) {
                    // Anything else (tap, sideways or downward swipe) belongs to the app underneath.
                    passTouchThrough(downX, downY, e.rawX, e.rawY, e.eventTime - e.downTime)
                }
                MotionEvent.ACTION_CANCEL -> { recentsDrag.up(e, canceled = true) }
            }
            true
        }
        recentsParams = WindowManager.LayoutParams(
            ((prefs.recentsLength + 24f) * d).roundToInt(), (28 * d).roundToInt(),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            title = "OpShadeRecents"
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        applyRecentsGeometry(attach = false)
        wm.addView(recents, recentsParams)
        updateRecents()
    }

    /** A touch that was not a swipe up belongs to the app underneath: step aside and repeat it there. */
    private fun passTouchThrough(x: Float, y: Float, endX: Float, endY: Float, heldMs: Long) {
        fun touchable(on: Boolean) {
            val flag = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            recentsParams.flags = if (on) recentsParams.flags and flag.inv() else recentsParams.flags or flag
            runCatching { wm.updateViewLayout(recents, recentsParams) }
        }
        val slop = ViewConfiguration.get(this).scaledTouchSlop
        val moved = abs(endX - x) > slop || abs(endY - y) > slop
        touchable(false)
        // The window flag needs a moment to reach the system before the repeated tap is sent.
        recents.postDelayed({
            val stroke = android.accessibilityservice.GestureDescription.StrokeDescription(
                android.graphics.Path().apply { moveTo(x, y); if (moved) lineTo(endX, endY) }, 0L,
                // A quick tap is repeated as briefly as possible; long presses and drags keep their length.
                if (!moved && heldMs < ViewConfiguration.getLongPressTimeout()) 20L else heldMs.coerceIn(30L, 700L),
            )
            val gesture = android.accessibilityservice.GestureDescription.Builder().addStroke(stroke).build()
            val done = object : GestureResultCallback() {
                override fun onCompleted(d: android.accessibilityservice.GestureDescription?) = touchable(true)
                override fun onCancelled(d: android.accessibilityservice.GestureDescription?) = touchable(true)
            }
            if (!dispatchGesture(gesture, done, null)) touchable(true)
        }, 32L)
    }

    private fun openRecents() {
        runCatching { openRecentsInner() }.onFailure {
            android.util.Log.e("Hoisly", "recents", it)
            performGlobalAction(GLOBAL_ACTION_RECENTS)
        }
    }

    private fun openRecentsInner() {
        if (keyguard.isKeyguardLocked) return
        if (landscapeGated() && !statusBarRevealed) return
        if (controller.isOpen) controller.closeNow()
        if (switcherState.shown) { hideSwitcher(); return }
        // The stacked switcher needs Shizuku; without it (or if the hidden API fails) the phone's own Recents opens.
        if (!ControlCenterPreferences.state.value.recentsSwitcher || !Shell.available()) {
            performGlobalAction(GLOBAL_ACTION_RECENTS)
            return
        }
        if (switcherJob?.isActive == true) return
        switcherJob = scope.launch {
            // Grab the live screen first: the system's snapshot of the app on screen is missing or old.
            val shotJob = async { withTimeoutOrNull(700) { screenshotNow() } }
            val wallpaperJob = async { blurredWallpaper() }
            val loaded = RecentTasks.load(this@ShadeService)
            val shot = shotJob.await()
            val wallpaper = wallpaperJob.await()
            if (loaded == null) {
                performGlobalAction(GLOBAL_ACTION_RECENTS)
                return@launch
            }
            val tasks = loaded.toMutableList()
            val top = topPkg
            var growFront = false
            if (shot != null && top != null && top != packageName && tasks.isNotEmpty() && tasks[0].packageName == top) {
                tasks[0] = tasks[0].copy(snapshot = shot)
                growFront = true
            }
            switcherState.growFront = growFront
            switcherState.scrollPos = 0f
            switcherState.tasks = tasks
            switcherState.wallpaper = wallpaper ?: shot
            switcherState.blurBackdrop = wallpaper == null && shot != null
            switcherState.fadeOnly = false
            switcherState.token++
            showSwitcher()
        }
    }

    private var wallpaperCache: ImageBitmap? = null
    private var wallpaperCacheId = Int.MIN_VALUE

    /** The system wallpaper, already blurred (cached until the user changes wallpaper); null without wallpaper access. */
    private suspend fun blurredWallpaper(): ImageBitmap? {
        val id = com.hoisly.launcher.ui.glass.WallpaperBlur.wallpaperId(this)
        if (wallpaperCache != null && id == wallpaperCacheId) return wallpaperCache
        val image = try { com.hoisly.launcher.ui.glass.WallpaperBlur.load(this)?.image } catch (_: Throwable) { null }
        if (image != null) {
            wallpaperCache = image
            wallpaperCacheId = id
        }
        return image ?: wallpaperCache
    }

    /**
     * True for the package of ANOTHER keyboard app. When Hoisly's own keyboard is the selected one, the keyboard package is
     * this app's package, and Home's window events must still count as "Home is in front" (otherwise the closing wallpaper
     * backdrop of the Notification Center is switched off and the icons show through at once).
     */
    private fun isForeignImePackage(pkg: String): Boolean = pkg != packageName && pkg == imePackage()

    private fun imePackage(): String? = try {
        Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.substringBefore('/')
    } catch (_: Throwable) { null }

    /**
     * Keeps a small, in-memory picture of the app in front (see [com.hoisly.launcher.ui.home.AppSnapshotStore]) so closing
     * it into the Dynamic Island can shrink the real app. Runs only for the island close style, only while the screen
     * is on and unlocked and another app (not Home, not the system UI) is in front. Android rate-limits screenshots,
     * so it is a slow poll; apps that block screenshots just give no picture and the old coloured card is used.
     */
    private fun startAppSnapshots() {
        scope.launch {
            val power = getSystemService(android.os.PowerManager::class.java)
            val store = com.hoisly.launcher.ui.home.AppSnapshotStore
            while (isActive) {
              try {
                delay(SNAPSHOT_TICK_MS)
                val now = android.os.SystemClock.uptimeMillis()
                if (now < nextShotAt) continue
                if (now < fxBusyUntil) { nextShotAt = fxBusyUntil + 40L; continue }
                val top = topPkg
                if (!store.enabled) { nextShotAt = now + SNAPSHOT_INTERVAL_MS; continue }
                if (top == null || top == packageName || top == "com.android.systemui") { pendShot = null; pendPkg = null; nextShotAt = now + SNAPSHOT_TICK_MS; continue }
                if (power?.isInteractive != true || keyguard?.isKeyguardLocked == true) { nextShotAt = now + SNAPSHOT_INTERVAL_MS; continue }
                if (controller.isOpen || ShadeBackdrop.liveActive || ShadeBackdrop.requestPending || switcherState.shown) { nextShotAt = now + SNAPSHOT_TICK_MS; continue }
                // Android allows a screenshot only about every 333 ms.
                nextShotAt = now + if (now < shotBurstUntil) SNAPSHOT_BURST_INTERVAL_MS else SNAPSHOT_INTERVAL_MS
                val since = topSince
                val (barTop, barBottom) = barInsets()
                val shot = withTimeoutOrNull(600) { screenshotNow() } ?: continue
                // A black / flat picture (app still starting) is thrown away, so it can never become an opening or closing card.
                val small = withContext(kotlinx.coroutines.Dispatchers.Default) {
                    downscaleSnapshot(shot, barTop, barBottom)?.takeIf { com.hoisly.launcher.ui.home.AppSnapshotStore.isUsable(it) }
                } ?: continue
                // The app must still be the one in front, and nothing may have changed since before the shot.
                if (topPkg != top || topSince != since) { pendShot = null; pendPkg = null; continue }
                // The ring (used by closing) keeps its old behaviour.
                store.put(small)
                val before = pendShot
                // The app's picture is refreshed all the time: every usable picture replaces the older one, so the next
                // open shows the app as it was LAST seen (scrolled, on its last page), not its first page.
                // The first picture is stored at once (so even a quick visit has one); after that a picture is only stored
                // when it is steady (same as the one before), so a page that is still moving is never kept.
                if (!store.hasFor(top)) {
                    store.putFor(top, small)
                } else if (before != null && pendPkg == top && android.os.SystemClock.uptimeMillis() - since >= SPLASH_FALLBACK_MS) {
                    // Not during the first 0.9 s after the app came to front: that is its splash / opening motion, which must
                    // never replace the picture of the app's real last page.
                    val steady = withContext(kotlinx.coroutines.Dispatchers.Default) { looksSame(before, small) }
                    if (steady) store.putFor(top, small)
                }
                pendShot = small; pendPkg = top
              } catch (c: kotlinx.coroutines.CancellationException) {
                throw c
              } catch (t: Throwable) {
                // One bad picture (memory, a refused screenshot) must never stop the loop or the service.
                android.util.Log.w("OpShade", "snapshot loop", t)
                pendShot = null; pendPkg = null
                nextShotAt = android.os.SystemClock.uptimeMillis() + SNAPSHOT_INTERVAL_MS
              }
            }
        }
    }

    /** Rough "same picture?" test on two tiny copies, so a picture taken during a transition is never trusted. */
    private fun looksSame(a: ImageBitmap, b: ImageBitmap): Boolean = try {
        val w = 24; val h = 40
        val pa = IntArray(w * h); val pb = IntArray(w * h)
        Bitmap.createScaledBitmap(a.asAndroidBitmap(), w, h, true).getPixels(pa, 0, w, 0, 0, w, h)
        Bitmap.createScaledBitmap(b.asAndroidBitmap(), w, h, true).getPixels(pb, 0, w, 0, 0, w, h)
        var diff = 0L
        for (i in pa.indices) {
            val x = pa[i]; val y = pb[i]
            diff += kotlin.math.abs(((x shr 16) and 255) - ((y shr 16) and 255)) +
                kotlin.math.abs(((x shr 8) and 255) - ((y shr 8) and 255)) +
                kotlin.math.abs((x and 255) - (y and 255))
        }
        diff / (pa.size * 3f) < SAME_PICTURE_DIFF
    } catch (_: Throwable) { false }

    /** Height in px of the status bar / camera area (top) and the navigation area (bottom): these never go into a picture. */
    private fun barInsets(): Pair<Int, Int> {
        val d = resources.displayMetrics.density
        var top = statusBarHeight()
        var bottom = 0
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                val i = wm.currentWindowMetrics.windowInsets.getInsetsIgnoringVisibility(
                    android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout(),
                )
                top = maxOf(top, i.top); bottom = i.bottom
            } catch (_: Throwable) {}
        }
        return (top + 4 * d).roundToInt() to bottom
    }

    /** Paints over the top and bottom strips with the row next to them (the app's own colour): no clock, island or pill. */
    private fun eraseBars(bmp: Bitmap, topPx: Int, bottomPx: Int) {
        val w = bmp.width; val h = bmp.height
        val c = android.graphics.Canvas(bmp)
        val paint = android.graphics.Paint().apply { isFilterBitmap = false }
        if (topPx in 1 until h / 4) {
            val row = Bitmap.createBitmap(bmp, 0, topPx, w, 1)
            c.drawBitmap(row, null, android.graphics.Rect(0, 0, w, topPx), paint)
            row.recycle()
        }
        if (bottomPx in 1 until h / 4) {
            val row = Bitmap.createBitmap(bmp, 0, h - bottomPx - 1, w, 1)
            c.drawBitmap(row, null, android.graphics.Rect(0, h - bottomPx, w, h), paint)
            row.recycle()
        }
    }

    private fun downscaleSnapshot(shot: ImageBitmap, barTop: Int, barBottom: Int): ImageBitmap? = try {
        val hw = shot.asAndroidBitmap()
        val long = maxOf(hw.width, hw.height)
        val scale = (SNAPSHOT_LONG_SIDE / long.toFloat()).coerceAtMost(1f)
        val soft = hw.copy(Bitmap.Config.ARGB_8888, true)
        if (soft != null) eraseBars(soft, barTop, barBottom)
        val out = if (soft != null && scale < 1f) {
            Bitmap.createScaledBitmap(soft, (hw.width * scale).roundToInt().coerceAtLeast(1), (hw.height * scale).roundToInt().coerceAtLeast(1), true)
        } else soft
        if (out != null && out !== soft) soft?.recycle()
        try { if (!hw.isRecycled) hw.recycle() } catch (_: Throwable) {}
        out?.asImageBitmap()
    } catch (_: Throwable) { null }

    /** Screenshot of the display through the accessibility service, or null if Android refuses (it rate-limits). */
    private suspend fun screenshotNow(): ImageBitmap? = suspendCancellableCoroutine { cont ->
        lastShotAt = android.os.SystemClock.uptimeMillis()
        try {
            takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : AccessibilityService.TakeScreenshotCallback {
                override fun onSuccess(screenshot: AccessibilityService.ScreenshotResult) {
                    val bmp = try {
                        Bitmap.wrapHardwareBuffer(screenshot.hardwareBuffer, screenshot.colorSpace)
                    } catch (_: Throwable) { null }
                    try { screenshot.hardwareBuffer.close() } catch (_: Throwable) {}
                    if (cont.isActive) cont.resume(bmp?.asImageBitmap())
                }

                override fun onFailure(errorCode: Int) {
                    if (cont.isActive) cont.resume(null)
                }
            })
        } catch (_: Throwable) {
            if (cont.isActive) cont.resume(null)
        }
    }

    private fun addSwitcherWindow() {
        switcherRoot = object : FrameLayout(this) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                    if (event.action == KeyEvent.ACTION_UP) hideSwitcher()
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }
        owner.attach(switcherRoot)
        val compose = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindowOrReleasedFromPool)
            setContent { com.hoisly.launcher.ui.theme.HoislyFontScope {
                RecentsSwitcher(
                    state = switcherState,
                    onOpen = ::openTask,
                    onRemove = { t ->
                        // The app's opening picture is kept on purpose: the next open still animates with it.
                        if (t.packageName !in RecentTasks.protectedPackages(this@ShadeService)) {
                            scope.launch { RecentTasks.remove(t.taskId) }
                        }
                    },
                    onClearAll = {
                        // Never close Hoisly itself, Shizuku or other accessibility apps: that is what switched the service off.
                        val keep = RecentTasks.protectedPackages(this@ShadeService)
                        val ids = switcherState.tasks.filter { it.packageName !in keep }.map { it.taskId }
                        A11yKeeper.restoreSoon(this@ShadeService) // also queues delayed restores that survive a process kill
                        scope.launch {
                            ids.forEach { RecentTasks.remove(it); delay(30L) }
                            A11yKeeper.restoreSoon(this@ShadeService)
                        }
                    },
                    onClose = { hideSwitcher() },
                    onHidden = ::finishHidingSwitcher,
                )
             }}
        }
        switcherRoot.addView(compose, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        switcherRoot.visibility = View.GONE
        switcherParams = baseParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
        ).apply {
            title = "OpRecentsSwitcher"
            // Always request the live blur-behind: the system ignores it while blur is off and uses it the moment it is on.
            flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
            blurBehindRadius = 0
        }
    }

    // ---- Live open overlay (see com.hoisly.launcher.ui.home.LaunchFx) ----
    private var launchFxRoot: FrameLayout? = null

    /** The package that is in front right now (as far as window events told us). */
    fun frontPackage(): String? = topPkg

    /** Full-display picture of what is on screen now (software bitmap), or null if Android refuses. */
    suspend fun captureScreenFull(): ImageBitmap? {
        // Keep the background snapshot loop away so it cannot take the one screenshot slot. No waiting first: the card
        // must start moving at once; only if Android refused (too soon after another shot) there is one quick retry.
        fxBusyUntil = android.os.SystemClock.uptimeMillis() + 900L
        val shot = withTimeoutOrNull(300) { screenshotNow() }
            ?: run { delay(60L); withTimeoutOrNull(300) { screenshotNow() } }
            ?: return null
        return withContext(kotlinx.coroutines.Dispatchers.Default) {
            try {
                val hw = shot.asAndroidBitmap()
                val soft = hw.copy(Bitmap.Config.ARGB_8888, false)
                try { if (!hw.isRecycled) hw.recycle() } catch (_: Throwable) {}
                soft?.asImageBitmap()
            } catch (_: Throwable) { null }
        }
    }

    fun showLaunchFx() {
        if (launchFxRoot != null) return
        val root = FrameLayout(this)
        owner.attach(root)
        val compose = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindowOrReleasedFromPool)
            setContent { com.hoisly.launcher.ui.theme.HoislyFontScope { com.hoisly.launcher.ui.home.LaunchFxLayer()  }}
        }
        root.addView(compose, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        val params = baseParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
        ).apply {
            title = "OpLaunchFx"
            preferredRefreshRate = maxRefreshRate
        }
        try { wm.addView(root, params); launchFxRoot = root } catch (_: Throwable) { launchFxRoot = null }
    }

    fun hideLaunchFx() {
        val root = launchFxRoot ?: return
        launchFxRoot = null
        try { wm.removeView(root) } catch (_: Throwable) {}
    }

    private fun showSwitcher() {
        val f = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        switcherParams.flags = switcherParams.flags and f.inv()
        val blurDp = if (switcherState.wallpaper != null) 24 else 60
        switcherParams.blurBehindRadius = if (blurEnabled) (blurDp * resources.displayMetrics.density).roundToInt() else 0
        switcherParams.preferredRefreshRate = maxRefreshRate
        switcherRoot.visibility = View.VISIBLE
        syncPanel()
        setFrameRateVote(switcherRoot, maxRefreshRate)
        switcherState.shown = true
    }

    /** Starts the close animation; the window itself goes away in [finishHidingSwitcher]. */
    private fun hideSwitcher(launched: Boolean = false) {
        switcherJob?.cancel()
        if (!::switcherRoot.isInitialized) return
        switcherState.fadeOnly = launched
        switcherState.shown = false
    }

    private fun finishHidingSwitcher() {
        if (!::switcherRoot.isInitialized || switcherState.shown) return
        val f = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        switcherParams.flags = switcherParams.flags or f
        switcherParams.blurBehindRadius = 0
        switcherParams.preferredRefreshRate = 0f
        switcherRoot.visibility = View.GONE
        syncPanel()
        switcherState.tasks = emptyList() // free the thumbnails
        openingTask = false
    }

    private var openingTask = false

    /**
     * The picked card is already full screen. Keep it (and the backdrop) fully opaque until the app's window is
     * really in front: the accessibility handler above then fades the switcher out over the live app. Hiding at
     * once faded the card away while the app was still starting, so Home flashed through before the app popped in.
     */
    private fun openTask(task: RecentTask) {
        if (openingTask) return
        openingTask = true
        val token = switcherState.token
        val alreadyFront = task.packageName == topPkg
        scope.launch {
            val ok = RecentTasks.open(task.taskId)
            if (!ok) {
                val intent = packageManager.getLaunchIntentForPackage(task.packageName)
                if (intent != null) {
                    try { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
                }
            }
            // The card of the app already on screen is a picture of it: nothing to wait for.
            if (!alreadyFront) delay(1500)
            if (switcherState.token == token && switcherState.shown) hideSwitcher(launched = true)
            if (switcherState.token == token) openingTask = false
        }
    }

    private fun applyRecentsGeometry(attach: Boolean = true) {
        if (!::recentsParams.isInitialized) return
        val d = resources.displayMetrics.density
        val prefs = ControlCenterPreferences.state.value
        // Fixed, invisible swipe area in the bottom-left corner, above the system's home-gesture zone.
        recentsParams.gravity = Gravity.TOP or Gravity.START
        recentsParams.x = 0
        recentsParams.width = (prefs.recentsZoneWidth * d).roundToInt()
        recentsParams.height = (prefs.recentsZoneHeight * d).roundToInt()
        recentsParams.y = (realScreen().y - (prefs.recentsZoneHeight + prefs.recentsZoneBottom) * d).roundToInt().coerceAtLeast(0)
        if (::recents.isInitialized) recents.setBackgroundColor(if (prefs.recentsShowZone) 0x400A84FF else 0)
        if (::recentsPill.isInitialized) {
            (recentsPill.layoutParams as? FrameLayout.LayoutParams)?.let { it.width = (prefs.recentsLength * d).roundToInt(); recentsPill.layoutParams = it }
        }
        if (attach && ::recents.isInitialized && recents.isAttachedToWindow) {
            try { wm.updateViewLayout(recents, recentsParams) } catch (_: Exception) {}
        }
    }

    /** While a keyboard is up the swipe area is switched off, so it never holds back a key press. */
    private var keyboardShown = false

    private fun updateRecents() {
        if (!::recents.isInitialized || !::controller.isInitialized) return
        val prefs = ControlCenterPreferences.state.value
        val show = prefs.recentsEnabled && !stripsDisabledInLandscape() && !keyguard.isKeyguardLocked &&
            !controller.isOpen && controller.expansion.value < 0.01f && !ncVisible() && !keyboardShown
        recentsPill.alpha = 0f
        val vis = if (show) View.VISIBLE else View.GONE
        if (recents.visibility != vis) recents.visibility = vis
        // Independent touch gating for Recent Apps; never leave an invisible input-capturing window.
        if (::recentsParams.isInitialized && recents.isAttachedToWindow) {
            val touchable = show && !(landscapeGated() && !statusBarRevealed)
            val newFlags = if (touchable) recentsParams.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
                else recentsParams.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            if (newFlags != recentsParams.flags) {
                recentsParams.flags = newFlags
                try { wm.updateViewLayout(recents, recentsParams) } catch (_: Exception) {}
            }
        }
    }

    // endregion

    // endregion

    // region notification center over every app

    private lateinit var ncState: NotificationCenterState
    private lateinit var ncRoot: FrameLayout
    private lateinit var ncParams: WindowManager.LayoutParams
    private lateinit var ncStrip: View
    private lateinit var ncStripParams: WindowManager.LayoutParams
    private var ncOpenedAt = 0L
    private var ncFrontPkg: String? = null
    /** True from the moment the strip claims a downward swipe until the finger lifts (the strip must not vanish meanwhile). */
    private var ncGestureActive = false

    private fun ncVisible(): Boolean = ::ncState.isInitialized && ncState.visible

    private fun addNotificationCenterWindows() {
        ncState = NotificationCenterState(
            scope,
            // Closing over Home: its icons spring back in (Home plays it). Over other apps: no signal, otherwise Home
            // keeps the spring pending (no frames while it is hidden) and plays it when the user later leaves that app.
            onCloseStart = { if (NotificationCenterBridge.homeResumed) NotificationCenterBridge.homeSpring.tryEmit(Unit) },
        )
        NotificationCenterBridge.overlayState.value = ncState
        ncRoot = object : FrameLayout(this) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                    if (event.action == KeyEvent.ACTION_UP) ncState.close()
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }
        owner.attach(ncRoot)
        val compose = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindowOrReleasedFromPool)
            setContent { com.hoisly.launcher.ui.theme.HoislyFontScope {
                val nc by NotificationCenterPreferences.state.collectAsState()
                val lock by LockScreenPreferences.state.collectAsState()
                NotificationCenterHost(
                    state = ncState,
                    enabled = lock.ncEnabled && nc.globalEnabled,
                    handleBack = false, // not an Activity: the window's own key handler above closes it
                    overlayMode = true,
                )
             }}
        }
        ncRoot.addView(compose, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        ncRoot.visibility = View.GONE
        ncParams = baseParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
        ).apply { title = "OpNotificationCenter" }
        addPanelWindow()
        addNcStripWindow()
    }

    /**
     * [shown] = the sheet is pulled (the window takes touches). [active] = the sheet or just its closing wallpaper
     * backdrop is on screen (the window is visible but lets touches through once only the backdrop is left).
     */
    private fun setNcShown(shown: Boolean, active: Boolean = shown) {
        if (!::ncRoot.isInitialized) return
        if (shown) {
            ncOpenedAt = android.os.SystemClock.uptimeMillis()
        }
        val f = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        ncParams.flags = if (shown) ncParams.flags and f.inv() else ncParams.flags or f
        ncParams.preferredRefreshRate = if (active) maxRefreshRate else 0f
        ncRoot.visibility = if (active) View.VISIBLE else View.GONE
        if (!active && !ncGestureActive) NotificationCenterBridge.frozen.value = null
        setFrameRateVote(ncRoot, if (active) maxRefreshRate else View.REQUESTED_FRAME_RATE_CATEGORY_DEFAULT)
        syncPanel()
        updateNcStrip()
    }

    /**
     * An invisible strip along the very top edge. A swipe DOWN that starts on it pulls the Notification Center over
     * whatever app is in front (TikTok, a game, ...). Sensitivity comes from the Notification Center settings.
     * Taps and other swipes on the strip do nothing (a window cannot pass touches through), so it is kept thin.
     */
    @SuppressLint("ClickableViewAccessibility")
    private fun addNcStripWindow() {
        ncStrip = View(this)
        val slopBase = ViewConfiguration.get(this).scaledTouchSlop
        var downX = 0f
        var downY = 0f
        var claimed = false
        var ignored = false
        var tracker: VelocityTracker? = null
        var shotJob: kotlinx.coroutines.Job? = null

        fun finish(e: MotionEvent, canceled: Boolean) {
            val t = tracker
            val isTap = !canceled && kotlin.math.hypot(e.rawX - downX, e.rawY - downY) <= slopBase
            if (claimed && !isTap) {
                val tune = ncState.tuning
                val screenH = realScreen().y.toFloat().coerceAtLeast(1f)
                var v = 0f
                if (t != null) { t.computeCurrentVelocity(1000); v = t.yVelocity }
                // Sama seperti CC: usapan bezel yang pendek atau diputus sistem tetap membuka.
                val short = e.rawY - downY > 16f * resources.displayMetrics.density && (canceled || v > -600f)
                if (short) {
                    if (!ncState.visible) ncState.dragTo((e.rawY - downY) * tune.pullGain / screenH)
                    ncState.settle(open = true)
                } else if (canceled) {
                    ncState.settle(open = ncState.fraction > 0.5f)
                } else {
                    val pulled = (e.rawY - downY) * tune.pullGain / screenH
                    val job = shotJob
                    scope.launch {
                        job?.join() // a quick flick still gets its refraction picture first
                        if (!ncState.visible) ncState.dragTo(pulled)
                        ncState.settle(
                            open = shouldStayOpen(ncState.fraction, v, tune.openThreshold, tune.flingThresholdDp * resources.displayMetrics.density),
                            velocity = v * tune.pullGain / screenH,
                        )
                    }
                }
            }
            else if (canceled && !ignored && cutAtBezel(downY, e.rawY)) {
                ncFrontPkg = topPkg
                ncState.settle(open = true)
            }
            else if (!canceled) {
                // Not a pull-down: hand the tap / swipe to the app underneath so the strip never steals it.
                replayIntoApp(downX, downY, e.rawX, e.rawY, e.eventTime - e.downTime)
            }
            t?.recycle()
            tracker = null
            claimed = false
            ncGestureActive = false
            updateNcStrip()
        }

        ncStrip.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY
                    claimed = false; ignored = false
                    tracker?.recycle()
                    tracker = VelocityTracker.obtain().also { it.addMovement(e) }
                    // Warm up the instant the finger lands: by the time the pull starts the backdrop picture and the
                    // tile states are already there, so the panel appears without any wait.
                    // The one screenshot Android allows here goes to the refraction of the app in front.
                    NotificationCenterBridge.frozen.value = null
                    shotJob?.cancel()
                    // Over Home the lens works live. Over other apps retry: Android refuses shots that come too close together.
                    shotJob = if (Build.VERSION.SDK_INT >= 33 && !NotificationCenterBridge.homeResumed) scope.launch {
                        var tries = 0
                        while (tries++ < 8 && !ncState.visible) {
                            val shot = screenshotNow()
                            if (shot != null) { NotificationCenterBridge.frozen.value = shot; break }
                            kotlinx.coroutines.delay(60L)
                        }
                    } else null
                    tiles.refresh()
                }
                MotionEvent.ACTION_MOVE -> {
                    tracker?.addMovement(e)
                    if (!ignored) {
                        val dx = e.rawX - downX
                        val dy = e.rawY - downY
                        val tune = ncState.tuning
                        val slop = slopBase * 0.4f
                        if (!claimed && (abs(dx) > slop || abs(dy) > slop)) {
                            // Forgiving: a slightly diagonal pull still counts; only upward / clearly sideways gives up.
                            if (dy > slop * 0.35f && dy > abs(dx) * 0.6f) {
                                claimed = true
                                ncGestureActive = true
                                ncFrontPkg = topPkg
                                ncState.backdropEnabled = topPkg == packageName && NotificationCenterPreferences.state.value.closeBackdrop
                            } else if (dy < -slop * 4f || (abs(dx) > slop * 4f && abs(dx) > abs(dy) * 2f)) ignored = true
                        }
                        // Jangan tahan jari menunggu screenshot: setelah tarikan jelas, panel langsung ikut.
                        if (claimed && dy > slop * 1.2f) shotJob?.cancel()
                        if (claimed && shotJob?.isActive != true) ncState.dragTo(dy * tune.pullGain / realScreen().y.toFloat().coerceAtLeast(1f))
                    }
                }
                MotionEvent.ACTION_UP -> finish(e, canceled = false)
                MotionEvent.ACTION_CANCEL -> finish(e, canceled = true)
            }
            true
        }
        // Left half only: the right half belongs to the Control Center swipe strip.
        ncStripParams = WindowManager.LayoutParams(
            (realScreen().x / 2).coerceAtLeast(1), (NotificationCenterPreferences.state.value.globalStripHeightDp * resources.displayMetrics.density).roundToInt(),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            title = "OpNotificationCenterStrip"
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            // Same as the other overlays (baseParams): sit at the real top edge, not below the status bar inset.
            fitInsetsTypes = 0
        }
        ncStrip.visibility = View.GONE
        // The strip starts NOT_TOUCHABLE; re-evaluate as soon as it is really attached, otherwise it can stay
        // untouchable until some unrelated event happens to call updateNcStrip() (= "does not work in other apps").
        ncStrip.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) { v.post { updateNcStrip() } }
            override fun onViewDetachedFromWindow(v: View) {}
        })
        wm.addView(ncStrip, ncStripParams)
        applyNcStripGeometry()
        updateNcStrip()
    }

    private fun applyNcStripGeometry() {
        if (!::ncStripParams.isInitialized || !::ncStrip.isInitialized) return
        val nc = NotificationCenterPreferences.state.value
        // Di aplikasi lain area swipe ditambah 36dp supaya gampang kena.
        val extra = if (NotificationCenterBridge.homeResumed) 0 else 36
        // Minimal setinggi area usap CC, supaya kiri dan kanan sama.
        val ccHeight = ControlCenterPreferences.state.value.swipeHeight.toFloat()
        val h = (maxOf((nc.globalStripHeightDp + extra).toFloat(), ccHeight) * resources.displayMetrics.density).roundToInt().coerceAtLeast(1)
        val w = (realScreen().x / 2).coerceAtLeast(1)
        ncStrip.setBackgroundColor(if (nc.globalShowStrip) 0x40FF3B30 else 0)
        if (ncStripParams.height != h || ncStripParams.width != w) {
            ncStripParams.height = h
            ncStripParams.width = w
            try { wm.updateViewLayout(ncStrip, ncStripParams) } catch (_: Exception) {}
        }
        applyCcSwipeGeometry()
    }

    private fun ncStripAllowed(): Boolean {
        val nc = NotificationCenterPreferences.state.value
        if (!LockScreenPreferences.state.value.ncEnabled || !nc.globalEnabled) return false
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        if (landscape) return false // landscape: hanya lewat tombol bulat
        if (keyguard.isKeyguardLocked) return false
        if (controller.isOpen || controller.expansion.value >= 0.01f) return false
        if (switcherState.shown) return false
        return true
    }

    private fun updateNcStrip() {
        if (!::ncStrip.isInitialized || !::ncState.isInitialized || !::controller.isInitialized) return
        updateShadeBlock()
        val allowed = ncStripAllowed()
        val vis = if (allowed || ncGestureActive) View.VISIBLE else View.GONE
        if (ncStrip.visibility != vis) ncStrip.visibility = vis
        if (!ncGestureActive) applyNcStripGeometry()
        // While the sheet is open the strip must not eat touches meant for it (except mid-gesture, when it holds the finger).
        val touchable = allowed && !replaying && (!ncState.visible || ncGestureActive)
        val flag = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        val newFlags = if (touchable || ncGestureActive) ncStripParams.flags and flag.inv() else ncStripParams.flags or flag
        if (newFlags != ncStripParams.flags) {
            ncStripParams.flags = newFlags
            try { wm.updateViewLayout(ncStrip, ncStripParams) } catch (_: Exception) {}
        }
    }

    // endregion

    /** Sentuhan yang mulai di tepi paling atas, sudah bergerak turun, lalu diputus sistem. */
    private fun cutAtBezel(downY: Float, endY: Float): Boolean {
        val d = resources.displayMetrics.density
        return downY <= 24f * d && endY - downY >= 2f * d
    }

    // region Control Center swipe strip (right half of the top edge) + touch pass-through

    private lateinit var ccSwipe: View
    private lateinit var ccSwipeParams: WindowManager.LayoutParams
    private var ccGestureActive = false

    /** True for a moment while a tap / swipe that landed on a strip (and was not a pull-down) is replayed into the app below. */
    @Volatile private var replaying = false
    private val mainHandler by lazy { android.os.Handler(android.os.Looper.getMainLooper()) }
    private val replayDone = Runnable {
        replaying = false
        updateNcStrip()
        updateCcSwipe()
    }

    /**
     * Invisible strip on the right half of the very top edge, the mirror of the Notification Center strip on the
     * left. A swipe DOWN on it pulls the Control Center in under the finger (same light, one-to-one feel as the
     * Notification Center); it follows the finger, then settles with a spring. A plain tap on the strip is never
     * lost: it opens the strip button when it lands on it, or is replayed into the app below.
     */
    @SuppressLint("ClickableViewAccessibility")
    private fun addCcSwipeWindow() {
        ccSwipe = View(this)
        val slop = ViewConfiguration.get(this).scaledTouchSlop * 0.4f
        var downX = 0f
        var downY = 0f
        var lastY = 0f
        var claimed = false
        var ignored = false
        var tracker: VelocityTracker? = null

        fun maxStage() = if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) 2f else 1f

        fun finish(e: MotionEvent, canceled: Boolean) {
            val t = tracker
            if (claimed) {
                var v = 0f
                if (t != null) { t.computeCurrentVelocity(1000); v = t.yVelocity }
                // Usapan dari tepi bezel pendek atau diputus sistem: kalau sudah ditarik ke bawah, tetap buka.
                val pulled = lastY - downY
                if (pulled > 16f * resources.displayMetrics.density && (canceled || v > -600f)) controller.open(maxStage())
                else controller.settle(if (canceled) 0f else v * CC_PULL_GAIN, maxStage())
            } else if (canceled && !ignored && cutAtBezel(downY, e.rawY)) {
                controller.open(maxStage())
            } else if (canceled) {
                CcOneShot.end()
            } else {
                CcOneShot.end() // bukan tarikan: buang gambarnya
                val moved = kotlin.math.hypot(e.rawX - downX, e.rawY - downY)
                if (!ignored && moved <= slop && pointInsideHandle(downX, downY)) onHandleTap()
                else replayIntoApp(downX, downY, e.rawX, e.rawY, e.eventTime - e.downTime)
            }
            t?.recycle()
            tracker = null
            claimed = false
            ignored = false
            ccGestureActive = false
            updateCcSwipe()
            updateNcStrip()
        }

        ccSwipe.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY; lastY = e.rawY
                    claimed = false; ignored = false
                    tracker?.recycle()
                    tracker = VelocityTracker.obtain().also { it.addMovement(e) }
                    // Ambil gambar begitu jari menyentuh, jadi sudah siap saat usapan mulai.
                    startOneShot()
                }
                MotionEvent.ACTION_MOVE -> {
                    tracker?.addMovement(e)
                    if (!ignored) {
                        val dx = e.rawX - downX
                        val dy = e.rawY - downY
                        if (!claimed && (kotlin.math.abs(dx) > slop || kotlin.math.abs(dy) > slop)) {
                            // Forgiving: a slightly diagonal pull still counts; only upward / clearly sideways gives up.
                            if (dy > slop * 0.35f && dy > kotlin.math.abs(dx) * 0.6f) {
                                claimed = true
                                ccGestureActive = true
                                lastY = downY
                            } else if (dy < -slop * 4f || (kotlin.math.abs(dx) > slop * 4f && kotlin.math.abs(dx) > kotlin.math.abs(dy) * 2f)) {
                                // Di tepi bezel titik sentuh sering goyang dulu: jangan langsung menyerah.
                                ignored = true
                            }
                        }
                        if (claimed) {
                            controller.dragBy((e.rawY - lastY) * CC_PULL_GAIN, maxStage())
                            lastY = e.rawY
                        }
                    }
                }
                MotionEvent.ACTION_UP -> finish(e, canceled = false)
                MotionEvent.ACTION_CANCEL -> finish(e, canceled = true)
            }
            true
        }
        ccSwipeParams = WindowManager.LayoutParams(
            (realScreen().x * ControlCenterPreferences.state.value.swipeWidth).roundToInt().coerceAtLeast(1),
            (ControlCenterPreferences.state.value.swipeHeight * resources.displayMetrics.density).roundToInt().coerceAtLeast(1),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            title = "HoislyCcSwipe"
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            fitInsetsTypes = 0
        }
        ccSwipe.visibility = View.GONE
        ccSwipe.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) { v.post { updateCcSwipe() } }
            override fun onViewDetachedFromWindow(v: View) {}
        })
        wm.addView(ccSwipe, ccSwipeParams)
        applyCcSwipeGeometry()
        updateCcSwipe()
    }

    private fun applyCcSwipeGeometry() {
        if (!::ccSwipeParams.isInitialized || !::ccSwipe.isInitialized) return
        val cc = ControlCenterPreferences.state.value
        val h = (cc.swipeHeight * resources.displayMetrics.density).roundToInt().coerceAtLeast(1)
        val w = (realScreen().x * cc.swipeWidth).roundToInt().coerceAtLeast(1)
        ccSwipe.setBackgroundColor(if (cc.swipeShowZone) 0x400A84FF else 0)
        if (ccSwipeParams.height != h || ccSwipeParams.width != w) {
            ccSwipeParams.height = h
            ccSwipeParams.width = w
            try { wm.updateViewLayout(ccSwipe, ccSwipeParams) } catch (_: Exception) {}
        }
    }

    private fun ccSwipeAllowed(): Boolean {
        if (!ControlCenterPreferences.state.value.controlCenterEnabled || !ControlCenterPreferences.state.value.swipeEnabled || stripsDisabledInLandscape()) return false
        if (keyguard.isKeyguardLocked) return false
        if (controller.wantsOpen || controller.expansion.value >= STRIP_BACK_AT) return false
        if (ncVisible() || switcherState.shown) return false
        return true
    }

    /** Panel bawaan hanya dimatikan bila Hoisly menyediakan kedua sisinya (CC kanan, Notification Center kiri). */
    private fun updateShadeBlock() {
        val cc = ControlCenterPreferences.state.value
        val nc = NotificationCenterPreferences.state.value
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val block = cc.controlCenterEnabled && (landscape || cc.swipeEnabled) &&
            LockScreenPreferences.state.value.ncEnabled && nc.globalEnabled &&
            !keyguard.isKeyguardLocked
        ShadeBlock.set(block, com.hoisly.launcher.statusbar.CleanBarController.isActive(this))
    }

    private fun updateCcSwipe() {
        if (!::ccSwipe.isInitialized || !::controller.isInitialized) return
        updateShadeBlock()
        val allowed = ccSwipeAllowed()
        val vis = if (allowed || ccGestureActive) View.VISIBLE else View.GONE
        if (ccSwipe.visibility != vis) ccSwipe.visibility = vis
        val touchable = (allowed && !replaying) || ccGestureActive
        val flag = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        val newFlags = if (touchable) ccSwipeParams.flags and flag.inv() else ccSwipeParams.flags or flag
        if (newFlags != ccSwipeParams.flags) {
            ccSwipeParams.flags = newFlags
            try { wm.updateViewLayout(ccSwipe, ccSwipeParams) } catch (_: Exception) {}
        }
    }

    /** True when a screen point falls on the (visible) Control Center tap strip, which sits partly under the swipe strip. */
    private fun pointInsideHandle(x: Float, y: Float): Boolean {
        if (!::handle.isInitialized || handle.visibility != View.VISIBLE || !handle.isAttachedToWindow) return false
        val loc = IntArray(2)
        handle.getLocationOnScreen(loc)
        return x >= loc[0] && x <= loc[0] + handle.width && y >= loc[1] && y <= loc[1] + handle.height
    }

    /**
     * A strip window cannot pass a touch through, so a tap or swipe that is not a pull-down is replayed into
     * whatever is underneath: the strips turn untouchable for a moment and the same stroke is injected again.
     * That is what lets the strips sit over an app's top edge without ever blocking it.
     */
    private fun replayIntoApp(x0: Float, y0: Float, x1: Float, y1: Float, elapsedMs: Long) {
        replaying = true
        updateNcStrip()
        updateCcSwipe()
        mainHandler.removeCallbacks(replayDone)
        mainHandler.postDelayed({
            val duration = elapsedMs.coerceIn(1L, 1500L)
            val ok = try {
                val path = android.graphics.Path().apply {
                    moveTo(x0, y0)
                    if (kotlin.math.hypot(x1 - x0, y1 - y0) > 4f) lineTo(x1, y1)
                }
                val gesture = GestureDescription.Builder()
                    .addStroke(GestureDescription.StrokeDescription(path, 0L, duration))
                    .build()
                dispatchGesture(gesture, object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) { mainHandler.post(replayDone) }
                    override fun onCancelled(gestureDescription: GestureDescription?) { mainHandler.post(replayDone) }
                }, null)
            } catch (_: Throwable) { false }
            // Safety net: the strips must never stay untouchable if the callback does not arrive.
            mainHandler.postDelayed(replayDone, if (ok) duration + 800L else 0L)
        }, 6L)
    }

    // endregion

    // region TileHost

    override fun launch(intent: Intent) {
        controller.close()
        try {
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
        }
    }

    override fun collapse() = controller.close()

    override fun globalAction(action: Int) {
        performGlobalAction(action)
    }

    // endregion

    fun sendPendingIntent(pi: PendingIntent?) {
        controller.close()
        pi ?: return
        val options = ActivityOptions.makeBasic()
        if (Build.VERSION.SDK_INT >= 34) {
            // Notification click intents are started from the background; lend them our
            // accessibility-service start privilege, as SystemUI does with its own.
            @Suppress("DEPRECATION")
            options.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
        }
        try {
            pi.send(this, 0, null, null, null, null, options.toBundle())
        } catch (_: Exception) {
        }
    }

    // region AssistiveTouch: semua membuka versi Hoisly

    fun assistiveControlCenter() {
        ControlCenterPreferences.init(this)
        tiles.refresh()
        if (controller.expansion.value < 0.01f) startOneShot()
        // Sama seperti ketukan strip: landscape langsung ke tahap penuh.
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        controller.open(if (landscape) 2f else 1f)
    }

    /** false kalau Notification Center Hoisly sedang dimatikan di pengaturan. */
    fun assistiveNotificationCenter(): Boolean {
        if (!::ncState.isInitialized) return false
        val on = com.hoisly.launcher.lockscreen.LockScreenPreferences.state.value.ncEnabled &&
            NotificationCenterPreferences.state.value.globalEnabled
        if (!on) return false
        if (controller.isOpen) controller.closeNow()
        ncFrontPkg = topPkg
        ncState.settle(open = true)
        return true
    }

    fun assistiveRecents() = openRecents()

    fun assistiveVolume(dir: Int) = volumeHud.press(dir)

    // endregion

    fun openShade() {
        if (!ControlCenterPreferences.state.value.controlCenterEnabled) return
        tiles.refresh()
        if (controller.expansion.value < 0.01f) startOneShot()
        controller.open(1f)
    }

    /** Inline reply for the notification action [index] of [key]. */
    fun openReply(key: String, index: Int) {
        launch(
            Intent(this, ReplyActivity::class.java)
                .putExtra(ReplyActivity.EXTRA_KEY, key)
                .putExtra(ReplyActivity.EXTRA_INDEX, index),
        )
    }

    /** Pixel's own output switcher (devices, cast, volume) for one player. */
    fun openOutputSwitcher(pkg: String, token: android.media.session.MediaSession.Token) {
        allowSystemUiUntil = android.os.SystemClock.uptimeMillis() + 2000
        controller.close()
        sendBroadcast(
            Intent("com.android.systemui.action.LAUNCH_MEDIA_OUTPUT_DIALOG")
                .setComponent(android.content.ComponentName("com.android.systemui", "com.android.systemui.media.dialog.MediaOutputDialogReceiver"))
                .putExtra("package_name", pkg)
                .putExtra("key_media_session_token", token),
        )
    }

    fun openSystemShade() {
        controller.closeNow()
        performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
    }
}
