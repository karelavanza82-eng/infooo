package com.hoisly.launcher.controlcenter

import android.accessibilityservice.AccessibilityService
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
import androidx.compose.runtime.snapshotFlow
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
    private val scope = CoroutineScope(SupervisorJob() + AndroidUiDispatcher.Main)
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
    private val keyguard by lazy { getSystemService(KeyguardManager::class.java) }
    private lateinit var shadeRoot: FrameLayout
    private lateinit var shadeParams: WindowManager.LayoutParams
    private var blurEnabled = false
    private var refreshJob: Job? = null

    override val context: Context get() = this

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            if (i.action == Intent.ACTION_SCREEN_OFF) { hideSwitcher(); controller.closeNow(); statusBarRevealed = false; com.hoisly.launcher.statusbar.StatusBarStore.setLandscapeGestureActive(false) }
            if (i.action == Intent.ACTION_SCREEN_OFF || i.action == Intent.ACTION_USER_PRESENT) {
                com.hoisly.launcher.lockscreen.LockScreenPreferences.sessionActive = false
            }
            if (i.action == Intent.ACTION_SCREEN_OFF) {
                // Get ready BEFORE the screen lights up: navigation lock already in place, wallpaper already decoded.
                com.hoisly.launcher.lockscreen.LockScreenShizuku.arm(this@ShadeService)
                com.hoisly.launcher.lockscreen.LockWallpaperCache.preload(this@ShadeService)
            }
            if (i.action == Intent.ACTION_SCREEN_ON) {
                showHoislyLockScreen()
                // Safety net: if no keyguard came up, nothing may stay disabled.
                scope.launch {
                    kotlinx.coroutines.delay(2500)
                    com.hoisly.launcher.lockscreen.LockScreenShizuku.watchdog(this@ShadeService)
                }
            }
            // Watchdog: whatever happened to the lock screen, an unlocked device never keeps navigation disabled.
            if (i.action == Intent.ACTION_USER_PRESENT) {
                com.hoisly.launcher.lockscreen.LockScreenShizuku.release(this@ShadeService)
                com.hoisly.launcher.lockscreen.LockWallpaperCache.clear()
            }
            updateHandle()
        }
    }

    private val shizukuListener = rikka.shizuku.Shizuku.OnBinderReceivedListener {
        com.hoisly.launcher.lockscreen.LockScreenShizuku.onShizukuReady(this)
    }

    private fun showLockScreenIfAlreadyLocked() {
        val power = getSystemService(android.os.PowerManager::class.java)
        if (power?.isInteractive == true && keyguard?.isKeyguardLocked == true &&
            !com.hoisly.launcher.lockscreen.LockScreenPreferences.visible
        ) showHoislyLockScreen()
    }

    /** Menampilkan lockscreen Hiosly di atas Keyguard. Android tetap memegang kunci dan autentikasi. */
    private fun showHoislyLockScreen() {
        val prefs = com.hoisly.launcher.lockscreen.LockScreenPreferences
        prefs.init(this)
        if (!prefs.state.value.enabled) {
            prefs.lastLaunch.value = "Hoisly lock screen is switched off in settings"
            return
        }
        // CLEAR_TASK on top of NEW_TASK: Hoisly's lock screen becomes the sole, fresh root of its
        // task every time the screen turns on, instead of stacking behind whatever task was
        // already running, which is what let a recent-apps swipe reveal the app underneath.
        val intent = Intent(this, com.hoisly.launcher.lockscreen.HoislyLockScreenActivity::class.java)
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TASK or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS,
            )
        try {
            startActivity(intent)
            prefs.lastLaunch.value = "startActivity dipanggil saat layar menyala"
        } catch (e: Exception) {
            prefs.lastLaunch.value = "startActivity gagal: ${e.javaClass.simpleName}"
        }
        // Do not post a persistent/full-screen notification fallback. Android may still
        // restrict background Activity launches on some ROMs; this is documented in patch notes.
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        running = this
        wm = getSystemService(WindowManager::class.java)
        owner.start()
        tiles = TileRepository(this)
        blurEnabled = wm.isCrossWindowBlurEnabled

        val dm = resources.displayMetrics
        // Layouts are proportional to the OnePlus 12's 360dp width, so distances scale the same way.
        val unit = dm.density * (dm.widthPixels / dm.density / 360f)
        controller = ShadeController(
            scope,
            openDistance = 150f * unit,
            expandDistance = 220f * unit,
            flingVelocity = 250f * dm.density,
            onShownChange = ::setShadeShown,
        )

        ControlCenterPreferences.init(this)
        scope.launch { ShadeBackdrop.loadWallpaper(this@ShadeService) }
        addShadeWindow()
        addHandleWindow()
        addRecentsWindow()
        addSwitcherWindow()
        scope.launch { blurredWallpaper() } // warm the cache so the first open is instant
        scope.launch { ControlCenterPreferences.state.collect {
            applyHandleGeometry()
            updateHandle()
            if (::shadeRoot.isInitialized) applyBlur(controller.expansion.value)
        } }

        registerReceiver(screenReceiver, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        })
        updateHandle()
        com.hoisly.launcher.lockscreen.LockScreenShizuku.onServiceStart(this)
        // Reboot / service restart: the screen-on broadcast already happened before this service existed, so
        // without this the lock screen would only appear after the NEXT screen-on. Show it right now instead.
        com.hoisly.launcher.lockscreen.LockWallpaperCache.preload(this)
        showLockScreenIfAlreadyLocked()
        // Shizuku usually starts later than the service after a reboot: lock navigation as soon as it is there.
        runCatching { rikka.shizuku.Shizuku.addBinderReceivedListenerSticky(shizukuListener) }

        scope.launch {
            snapshotFlow { controller.expansion.value }.collect { expansion ->
                applyBlur(expansion)
                updateHandle()
                val landscape = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
                // Keep the custom status bar visible between the first and second landscape pulls.
                com.hoisly.launcher.statusbar.StatusBarStore.setLandscapeGestureActive(landscape && (expansion > 0.01f || controller.isOpen || statusBarRevealed))
            }
        }
    }

    // While SystemUI opens a dialog we asked for (the output switcher), don't treat it as the system shade.
    private var allowSystemUiUntil = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && pkg != "com.android.systemui" && pkg != imePackage()) {
            if (!(pkg == packageName && switcherState.shown)) topPkg = pkg
            // The user went to another app / Home while the switcher was up: get out of the way.
            if (::switcherRoot.isInitialized && switcherState.shown && pkg != packageName) hideSwitcher(launched = true)
        }
        // Lock screen guard: Recents / Home opened while the Hoisly lock screen is up -> push it back to the front.
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            com.hoisly.launcher.lockscreen.LockScreenGuard.shouldBounce(this, pkg, event.className?.toString())
        ) {
            com.hoisly.launcher.lockscreen.LockScreenGuard.bringToFront(this)
            return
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

    private var frontPkg: String? = null
    private var openedAt = 0L
    /** Covers the dismiss loop in takeOverFromSystemShade, which runs for about 1.5 s. */
    private val REFOCUS_GRACE_MS = 1600L
    private val BLUR_STEPS = 5

    override fun onInterrupt() {}

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (newConfig.orientation != Configuration.ORIENTATION_LANDSCAPE) {
            statusBarRevealed = false
            com.hoisly.launcher.statusbar.StatusBarStore.setLandscapeGestureActive(false)
        }
        applyHandleGeometry()
        updateHandle()
    }

    override fun onDestroy() {
        running = null
        com.hoisly.launcher.statusbar.StatusBarStore.setLandscapeGestureActive(false)
        try { unregisterReceiver(screenReceiver) } catch (_: Exception) {}
        runCatching { rikka.shizuku.Shizuku.removeBinderReceivedListener(shizukuListener) }
        try { wm.removeView(handle) } catch (_: Exception) {}
        try { wm.removeView(recents) } catch (_: Exception) {}
        try { wm.removeView(switcherRoot) } catch (_: Exception) {}
        try { wm.removeView(shadeRoot) } catch (_: Exception) {}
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
            setContent {
                ShadePanel(
                    controller = controller,
                    tiles = tiles,
                    host = this@ShadeService,
                    blurEnabled = blurEnabled,
                )
            }
        }
        shadeRoot.addView(compose, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        shadeRoot.visibility = View.GONE
        shadeParams = baseParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
        ).apply {
            title = "OpShade"
            if (blurEnabled) flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
            blurBehindRadius = 0
        }
        wm.addView(shadeRoot, shadeParams)
    }

    private fun setShadeShown(shown: Boolean) {
        if (shown) openedAt = android.os.SystemClock.uptimeMillis()
        val f = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        shadeParams.flags = if (shown) shadeParams.flags and f.inv() else shadeParams.flags or f
        if (!shown) shadeParams.blurBehindRadius = 0
        shadeRoot.visibility = if (shown) View.VISIBLE else View.GONE
        // Pixel's adaptive refresh rate maps the "high" category to 90 Hz on this panel,
        // so ask for the panel's full 120 Hz explicitly while the shade is on screen.
        shadeParams.preferredRefreshRate = if (shown) maxRefreshRate else 0f
        setFrameRateVote(shadeRoot, if (shown) maxRefreshRate else View.REQUESTED_FRAME_RATE_CATEGORY_DEFAULT)
        wm.updateViewLayout(shadeRoot, shadeParams)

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

    private val maxRefreshRate: Float by lazy {
        @Suppress("DEPRECATION")
        wm.defaultDisplay.supportedModes.maxOf { it.refreshRate }
    }

    private fun setFrameRateVote(v: View, rate: Float) {
        if (Build.VERSION.SDK_INT >= 35) v.requestedFrameRate = rate
        if (v is android.view.ViewGroup) for (i in 0 until v.childCount) setFrameRateVote(v.getChildAt(i), rate)
    }

    private fun applyBlur(expansion: Float) {
        if (!blurEnabled || shadeRoot.visibility != View.VISIBLE) return
        // The blur ramps in over the first third of the pull, but in a few coarse steps: every change
        // is a WindowManager round trip, and doing one per few pixels is what made the pull stutter.
        val prefs = ControlCenterPreferences.state.value
        val max = (96 * resources.displayMetrics.density * prefs.blurIntensity).roundToInt()
        val step = ((expansion / 0.33f).coerceIn(0f, 1f) * BLUR_STEPS).roundToInt()
        val r = if (prefs.backgroundMode == 0) 0 else step * max / BLUR_STEPS
        if (r != shadeParams.blurBehindRadius) {
            shadeParams.blurBehindRadius = r
            wm.updateViewLayout(shadeRoot, shadeParams)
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
        handle.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = e.rawX; downY = e.rawY }
                MotionEvent.ACTION_UP -> {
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

    private fun setStatusBarRevealed(on: Boolean) {
        statusBarRevealed = on
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        com.hoisly.launcher.statusbar.StatusBarStore.setLandscapeGestureActive(
            landscape && (on || controller.isOpen || controller.expansion.value > 0.01f),
        )
        updateHandle()
    }

    /** Landscape with Hoisly's status bar hidden at rest (games etc.): the strip must be "unlocked" by a swipe first. */
    private fun landscapeGated(): Boolean {
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        return landscape && barHiddenAtRestInLandscape()
    }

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
        val gated = landscapeGated()
        if (gated && !statusBarRevealed) return
        ShadeBackdrop.sample(this)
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
        if (attach && ::handle.isInitialized && handle.isAttachedToWindow) {
            try { wm.updateViewLayout(handle, handleParams) } catch (_: Exception) {}
        }
        applyRecentsGeometry(attach)
    }

    /** Hidden only while the panel is open or the phone is locked; opacity comes from the setting. */
    private fun updateHandle() {
        if (!::handle.isInitialized || !::controller.isInitialized) return
        val show = !keyguard.isKeyguardLocked && !controller.isOpen && controller.expansion.value < 0.01f
        // Landscape + status bar hidden at rest: the strip stays invisible until the first swipe reveals the bar.
        handlePill.alpha = if (landscapeGated() && !statusBarRevealed) 0f else ControlCenterPreferences.state.value.handleAlpha
        val vis = if (show) View.VISIBLE else View.GONE
        if (handle.visibility != vis) handle.visibility = vis
        updateRecents()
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
        val doubleWindow = ViewConfiguration.getDoubleTapTimeout().toLong() + 150L
        val doubleSlop = slop * 10f
        var downX = 0f
        var downY = 0f
        var lastTapAt = 0L
        var lastX = 0f
        var lastY = 0f
        recents.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = e.rawX; downY = e.rawY }
                MotionEvent.ACTION_UP -> {
                    val moved = abs(e.rawX - downX) > slop * 2 || abs(e.rawY - downY) > slop * 2
                    if (moved) {
                        lastTapAt = 0L
                    } else {
                        val now = android.os.SystemClock.uptimeMillis()
                        val isDouble = lastTapAt != 0L && now - lastTapAt <= doubleWindow &&
                            abs(e.rawX - lastX) <= doubleSlop && abs(e.rawY - lastY) <= doubleSlop
                        if (isDouble) {
                            lastTapAt = 0L
                            v.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                            openRecents()
                        } else {
                            lastTapAt = now
                            lastX = e.rawX
                            lastY = e.rawY
                        }
                    }
                }
                MotionEvent.ACTION_CANCEL -> lastTapAt = 0L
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

    private fun openRecents() {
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

    private fun imePackage(): String? = try {
        Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.substringBefore('/')
    } catch (_: Throwable) { null }

    /** Screenshot of the display through the accessibility service, or null if Android refuses (it rate-limits). */
    private suspend fun screenshotNow(): ImageBitmap? = suspendCancellableCoroutine { cont ->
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
            setContent {
                RecentsSwitcher(
                    state = switcherState,
                    onOpen = ::openTask,
                    onRemove = { t -> scope.launch { RecentTasks.remove(t.taskId) } },
                    onClearAll = { val ids = switcherState.tasks.map { it.taskId }; scope.launch { ids.forEach { RecentTasks.remove(it) } } },
                    onClose = { hideSwitcher() },
                    onHidden = ::finishHidingSwitcher,
                )
            }
        }
        switcherRoot.addView(compose, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        switcherRoot.visibility = View.GONE
        switcherParams = baseParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
        ).apply {
            title = "OpRecentsSwitcher"
            if (blurEnabled) flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
            blurBehindRadius = 0
        }
        wm.addView(switcherRoot, switcherParams)
    }

    private fun showSwitcher() {
        val f = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        switcherParams.flags = switcherParams.flags and f.inv()
        val blurDp = if (switcherState.wallpaper != null) 24 else 60
        switcherParams.blurBehindRadius = if (blurEnabled) (blurDp * resources.displayMetrics.density).roundToInt() else 0
        switcherParams.preferredRefreshRate = maxRefreshRate
        switcherRoot.visibility = View.VISIBLE
        try { wm.updateViewLayout(switcherRoot, switcherParams) } catch (_: Exception) {}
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
        try { wm.updateViewLayout(switcherRoot, switcherParams) } catch (_: Exception) {}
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
        val center = prefs.recentsPosition == ControlCenterPreferences.RECENTS_CENTER
        recentsParams.gravity = Gravity.TOP or (if (center) Gravity.CENTER_HORIZONTAL else Gravity.START)
        recentsParams.x = if (center) 0 else (12 * d).roundToInt()
        recentsParams.width = ((prefs.recentsLength + 24f) * d).roundToInt()
        recentsParams.y = (statusBarHeight() - 14 * d).roundToInt().coerceAtLeast(0)
        if (::recentsPill.isInitialized) {
            (recentsPill.layoutParams as? FrameLayout.LayoutParams)?.let { it.width = (prefs.recentsLength * d).roundToInt(); recentsPill.layoutParams = it }
        }
        if (attach && ::recents.isInitialized && recents.isAttachedToWindow) {
            try { wm.updateViewLayout(recents, recentsParams) } catch (_: Exception) {}
        }
    }

    private fun updateRecents() {
        if (!::recents.isInitialized || !::controller.isInitialized) return
        val prefs = ControlCenterPreferences.state.value
        val show = prefs.recentsEnabled && !keyguard.isKeyguardLocked && !controller.isOpen && controller.expansion.value < 0.01f
        recentsPill.alpha = if (landscapeGated() && !statusBarRevealed) 0f else prefs.recentsAlpha
        val vis = if (show) View.VISIBLE else View.GONE
        if (recents.visibility != vis) recents.visibility = vis
    }

    // endregion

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

    fun openShade() {
        tiles.refresh()
        if (controller.expansion.value < 0.01f) ShadeBackdrop.sample(this)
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
