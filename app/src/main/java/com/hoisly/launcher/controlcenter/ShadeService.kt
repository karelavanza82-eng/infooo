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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Hosts the replacement shade. A thin window over the status bar catches the pull-down
 * (accessibility overlays sit above the system status bar, so the system shade never sees it),
 * and a full-screen window draws the OxygenOS-style panel.
 *
 * On the lock screen the catcher is removed, so the system shade keeps working there and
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

    private lateinit var catcher: View
    private lateinit var catcherParams: WindowManager.LayoutParams
    private lateinit var shadeRoot: FrameLayout
    private lateinit var shadeParams: WindowManager.LayoutParams
    private var blurEnabled = false
    private var refreshJob: Job? = null

    override val context: Context get() = this

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            if (i.action == Intent.ACTION_SCREEN_OFF) controller.closeNow()
            if (i.action == Intent.ACTION_SCREEN_OFF || i.action == Intent.ACTION_USER_PRESENT) {
                com.hoisly.launcher.lockscreen.LockScreenPreferences.sessionActive = false
            }
            if (i.action == Intent.ACTION_SCREEN_ON) showHoislyLockScreen()
            // Watchdog: whatever happened to the lock screen, an unlocked device never keeps navigation disabled.
            if (i.action == Intent.ACTION_USER_PRESENT) com.hoisly.launcher.lockscreen.LockScreenShizuku.release(this@ShadeService)
            updateCatcher()
        }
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
        addCatcherWindow()
        scope.launch { ControlCenterPreferences.state.collect {
            applyCatcherGeometry()
            if (::shadeRoot.isInitialized) applyBlur(controller.expansion.value)
        } }

        registerReceiver(screenReceiver, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        })
        updateCatcher()
        com.hoisly.launcher.lockscreen.LockScreenShizuku.onServiceStart(this)

        scope.launch {
            snapshotFlow { controller.expansion.value }.collect { expansion ->
                applyBlur(expansion)
                val landscape = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
                // Keep the custom status bar visible between the first and second landscape pulls.
                com.hoisly.launcher.statusbar.StatusBarStore.setLandscapeGestureActive(landscape && (expansion > 0.01f || controller.isOpen))
            }
        }
    }

    private var takeoverJob: Job? = null

    /**
     * A CANCEL means Android/SystemUI won the pointer stream. If the user had already made a
     * deliberate downward pull, hand off in sequence: dismiss the system shade first, then show
     * Hoisly only after SystemUI reports that its shade is closed. Never draw both panels together.
     */
    private fun takeOverFromSystemShade(stage: Float) {
        takeoverJob?.cancel()
        takeoverJob = scope.launch {
            // Give SystemUI a short window to publish its shade-open event after ACTION_CANCEL.
            var systemShadeStarted = IslandBus.shadeOpen.value
            repeat(5) {
                if (!systemShadeStarted) {
                    delay(40)
                    systemShadeStarted = IslandBus.shadeOpen.value
                }
            }
            if (systemShadeStarted) {
                for (attempt in 0 until 3) {
                    if (!IslandBus.shadeOpen.value) break
                    performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
                    delay(if (attempt == 0) 100 else 180)
                }
                // Safety wins over showing two stacked shades on ROMs that refuse dismissal.
                if (IslandBus.shadeOpen.value) return@launch
            }
            tiles.refresh()
            controller.open(stage)
        }
    }

    /** Close a system shade that raced with a completed Hoisly gesture; one action is sufficient. */
    private fun dismissSystemShadeAfterGesture() {
        if (!IslandBus.shadeOpen.value) return
        takeoverJob?.cancel()
        takeoverJob = scope.launch {
            performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
        }
    }

    // While SystemUI opens a dialog we asked for (the output switcher), don't treat it as the system shade.
    private var allowSystemUiUntil = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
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
        applyCatcherGeometry()
    }

    override fun onDestroy() {
        running = null
        com.hoisly.launcher.statusbar.StatusBarStore.setLandscapeGestureActive(false)
        try { unregisterReceiver(screenReceiver) } catch (_: Exception) {}
        try { wm.removeView(catcher) } catch (_: Exception) {}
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

    @SuppressLint("ClickableViewAccessibility")
    private fun addCatcherWindow() {
        catcher = View(this)
        catcherParams = baseParams(statusBarHeight(), WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
            .apply { title = "OpShadeCatcher" }
        applyCatcherGeometry()
        val slop = ViewConfiguration.get(this).scaledTouchSlop
        var downY = 0f
        var lastY = 0f
        var startExpansion = 0f
        var dragging = false
        var twoFinger = false
        var tracker: VelocityTracker? = null

        catcher.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downY = e.rawY; lastY = e.rawY; dragging = false; twoFinger = false
                    startExpansion = controller.expansion.value
                    if (startExpansion < 0.01f) ShadeBackdrop.sample(this@ShadeService)
                    tracker?.recycle(); tracker = VelocityTracker.obtain()
                    tracker?.addMovement(e)
                    tiles.refresh()
                }
                MotionEvent.ACTION_POINTER_DOWN -> twoFinger = true
                MotionEvent.ACTION_MOVE -> {
                    tracker?.addMovement(e)
                    if (!dragging && e.rawY - downY > slop) {
                        dragging = true
                        lastY = e.rawY
                        com.hoisly.launcher.statusbar.StatusBarStore.setLandscapeGestureActive(
                            resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE,
                        )
                    }
                    if (dragging) {
                        // Landscape uses two deliberate stages: first reveal only the status bar,
                        // then a second pull opens Control Center. Portrait keeps its one-stage shade.
                        val landscape = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
                        val maxStage = if (landscape && startExpansion >= 0.99f) 2f else 1f
                        controller.dragBy(e.rawY - lastY, maxStage = maxStage)
                        lastY = e.rawY
                    }
                }
                MotionEvent.ACTION_UP -> {
                    tracker?.addMovement(e)
                    tracker?.computeCurrentVelocity(1000)
                    val vy = tracker?.yVelocity ?: 0f
                    tracker?.recycle(); tracker = null
                    if (dragging) {
                        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                        val maxStage = if (landscape && startExpansion >= 0.99f) 2f else 1f
                        controller.settle(vy, maxStage = maxStage)
                        dismissSystemShadeAfterGesture()
                    }
                    dragging = false
                }
                MotionEvent.ACTION_CANCEL -> {
                    // Some ROMs cancel the accessibility overlay stream as SystemUI starts its
                    // shade. Recover only after a real single-finger downward drag, and serialize
                    // the hand-off so the two shades can never be visible at the same time.
                    val dy = e.rawY - downY
                    val takeoverThreshold = maxOf(slop.toFloat(), 24f * resources.displayMetrics.density)
                    val shouldTakeOver = !twoFinger && dy >= takeoverThreshold
                    tracker?.recycle(); tracker = null
                    if (shouldTakeOver) takeOverFromSystemShade(1f)
                    dragging = false
                    twoFinger = false
                    val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                    com.hoisly.launcher.statusbar.StatusBarStore.setLandscapeGestureActive(landscape && controller.isOpen)
                }
            }
            true
        }
        wm.addView(catcher, catcherParams)
    }

    /**
     * The swipe-down zone: a band that starts [ControlCenterPreferences.triggerTop] dp below the top
     * edge, so a pull from the very top still opens the phone's own shade and the two don't stack.
     */
    private fun applyCatcherGeometry() {
        if (!::catcherParams.isInitialized) return
        val density = resources.displayMetrics.density
        // Landscape (games hide the system bar): the zone starts at the very top edge, so the FIRST swipe is
        // ours and shows Hoisly's status bar instead of the phone's. Portrait keeps the user's offset.
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        catcherParams.y = if (landscape) 0 else (ControlCenterPreferences.state.value.triggerTop * density).roundToInt()
        // Keep the catcher as a very thin gesture strip. The previous 48dp-high transparent
        // window consumed taps in the top content area of apps (e.g. TikTok) even when the user
        // was not swiping. A narrow strip preserves the pull gesture while restoring nearly all
        // underlying touch area to the foreground app.
        catcherParams.height = (8 * density).roundToInt().coerceAtLeast(1)
        if (::catcher.isInitialized && catcher.isAttachedToWindow) wm.updateViewLayout(catcher, catcherParams)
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

    private fun updateCatcher() {
        if (!::catcher.isInitialized) return
        val locked = getSystemService(KeyguardManager::class.java).isKeyguardLocked
        catcher.visibility = if (locked) View.GONE else View.VISIBLE
        val f = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        catcherParams.flags = if (locked) catcherParams.flags or f else catcherParams.flags and f.inv()
        wm.updateViewLayout(catcher, catcherParams)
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
