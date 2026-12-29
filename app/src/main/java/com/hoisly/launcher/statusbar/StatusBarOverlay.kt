package com.hoisly.launcher.statusbar

import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import com.hoisly.launcher.controlcenter.ScreenRecordService
import com.akira.island.data.SettingsRepo
import com.akira.island.core.LiveKind
import android.accessibilityservice.AccessibilityService
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import com.akira.island.core.IslandBus
import com.hoisly.launcher.lockscreen.LockScreenPreferences
import com.hoisly.launcher.lockscreen.LockUiBus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Shows [StatusBarView] as a transparent, untouchable accessibility overlay across the whole system.
 * Lives inside the Dynamic Island accessibility service (the only window the launcher may add over
 * other apps) and follows [StatusBarStore]. The window has no background and never takes touches.
 */
class StatusBarOverlay(
    private val service: AccessibilityService,
    private val scope: CoroutineScope,
) {
    private val wm = service.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val sampler = BackdropSampler(service) { onLuminance(it) }

    private var view: StatusBarView? = null
    private var monitor: DeviceStatusMonitor? = null
    private var prefs = StatusBarPreferences()
    private var blackIcons: Boolean? = null
    private var barHeight = 0
    private var layout: WindowManager.LayoutParams? = null
    private var jobs = emptyList<Job>()

    private val poll = object : Runnable {
        override fun run() {
            ensureAttached()
            updateVisibility()
            sampleNow()
            // ensureAttached() may have re-posted this runnable already.
            handler.removeCallbacks(this)
            handler.postDelayed(this, POLL_MS)
        }
    }

    fun start() {
        StatusBarStore.init(service)
        jobs = listOf(
            scope.launch { StatusBarStore.state.collect { apply(it) } },
            scope.launch {
                combine(IslandBus.shadeOpen, IslandBus.keyguard, IslandBus.screenOn) { shade, keyguard, on ->
                    Triple(shade, keyguard, on)
                }.collect { (shade, keyguard, on) ->
                    shadeOpenState = shade
                    keyguardState = keyguard
                    screenOnState = on
                    updateVisibility()
                }
            },
            // A notification pill is open in the island: the bar slides out to both edges, and slides back when it closes.
            scope.launch {
                IslandBus.noticeWidening.collect { view?.setSlidAway(it) }
            },
            // Icons under the capsule or its bubbles hide until it shrinks again.
            scope.launch {
                combine(IslandBus.capsuleSpan, IslandBus.islandVisible) { span, visible -> span.takeIf { visible } }
                    .collect { view?.capsuleSpan = it }
            },
            // Dynamic Island on/off and the services Android only reveals through notifications.
            scope.launch {
                SettingsRepo.state.map { it.enabled }.distinctUntilChanged().collect {
                    islandOn = it
                    view?.islandOn = it
                }
            },
            scope.launch {
                combine(IslandBus.chrono, ScreenRecordService.active) { chrono, own ->
                    own || chrono.values.any { it.screenRecording }
                }.distinctUntilChanged().collect {
                    recording = it
                    view?.recordingActive = it
                }
            },
            scope.launch {
                IslandBus.live.map { m -> m.values.any { it.kind == LiveKind.NAV } }.distinctUntilChanged().collect {
                    navigating = it
                    view?.navigationActive = it
                }
            },
            scope.launch {
                StatusBarStore.landscapeGesture.collect { landscapeGestureActive = it; updateVisibility() }
            },
            scope.launch {
                StatusBarStore.controlCenterShown.collect { controlCenterShownState = it; updateVisibility() }
            },
            scope.launch {
                LockScreenPreferences.aodActiveState.collect { updateVisibility() }
            },
            // Lock screen sheet lift / unlock progress: the strip under the icons follows it.
            scope.launch {
                LockUiBus.state.collect { view?.setLockLift(it.lift, it.exit) }
            },
            // The Hoisly lock screen (own activity) is up: clock hidden + strip, even though the system keyguard flag is off.
            scope.launch {
                LockUiBus.showing.collect { updateVisibility() }
            },
            // Lock-screen editor open: the editor covers the full page, no status bar on top of it.
            scope.launch {
                LockUiBus.editing.collect { updateVisibility() }
            },
        )
    }

    fun stop() {
        jobs.forEach { it.cancel() }
        jobs = emptyList()
        detach()
        SystemIconHider.apply(service, hide = false)
        sampler.close()
    }

    /** Window or content changed in some app: re-measure the background soon. */
    fun onAccessibilityEvent() {
        if (view != null && prefs.colorMode == StatusBarColorMode.Auto) sampleBurst()
        updateVisibility()
    }

    /** Rotation or display-size change: the status bar height differs, and the window may have been dropped. */
    fun onConfigurationChanged() {
        val v = view ?: return
        val height = statusBarHeightPx()
        layout?.let { lp ->
            if (height != barHeight || lp.height != height) {
                barHeight = height
                lp.height = height
                runCatching { wm.updateViewLayout(v, lp) }
            }
        }
        ensureAttached()
        updateVisibility()
    }

    /** The system can silently drop an accessibility overlay (service reconnect, display change). */
    private fun ensureAttached() {
        val v = view ?: return
        if (v.isAttachedToWindow || v.windowToken != null) return
        detach()
        if (prefs.enabled) apply(prefs)
    }

    /** Called by the service when the user grants READ_PHONE_STATE, so the 5G label shows up. */
    fun refreshTelephony() {
        monitor?.refreshTelephony()
    }

    private var lastHide: Boolean? = null
    private var lastHideAt = 0L
    private var screenOnState = true
    private var shadeOpenState = false
    private var keyguardState = false
    private var landscapeGestureActive = false
    private var controlCenterShownState = false
    private var islandOn = true
    private var recording = false
    private var navigating = false

    private fun apply(next: StatusBarPreferences) {
        prefs = next
        if (!next.enabled) {
            detach()
            SystemIconHider.apply(service, hide = false)
            return
        }
        attach()
        view?.applyPrefs(next)
        SystemIconHider.apply(service, next.hideSystemIcons)
        when (next.colorMode) {
            StatusBarColorMode.Black -> setBlack(true)
            StatusBarColorMode.White -> setBlack(false)
            StatusBarColorMode.Auto -> sampleBurst()
        }
        updateVisibility()
    }

    private fun attach() {
        if (view != null) return
        barHeight = statusBarHeightPx()
        val v = StatusBarView(service)
        v.islandOn = islandOn
        v.recordingActive = recording
        v.navigationActive = navigating
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            barHeight,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            title = "HoislyStatusBar"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        }
        if (runCatching { wm.addView(v, lp) }.isFailure) return
        view = v
        layout = lp
        monitor = DeviceStatusMonitor(service) { v.state = it }.also { it.start() }
        handler.postDelayed(poll, POLL_MS)
    }

    private fun detach() {
        handler.removeCallbacks(poll)
        burstRun.values.forEach { handler.removeCallbacks(it) }
        monitor?.stop()
        monitor = null
        view?.let { runCatching { wm.removeView(it) } }
        view = null
        layout = null
        blackIcons = null
    }

    private fun updateVisibility() {
        val v = view ?: return
        val landscape = service.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        // In landscape the custom bar stays hidden at rest, but is revealed while the user
        // pulls down from the top edge. The native icons remain hidden to avoid duplication.
        val show = screenOnState && !controlCenterShownState &&
            (!shadeOpenState || keyguardState || (landscape && landscapeGestureActive)) &&
            (!landscape || !prefs.hideInLandscape || landscapeGestureActive)
        val aod = LockScreenPreferences.aodActive
        v.lockMode = (keyguardState || LockUiBus.showing.value) && screenOnState && !aod
        val target = if (show && !aod && !LockUiBus.editing.value) View.VISIBLE else View.INVISIBLE
        if (v.visibility != target) v.visibility = target
        // Runs on every accessibility event: touch system settings only on a change, or once a second.
        val hide = aod || prefs.hideSystemIcons || (landscape && prefs.hideInLandscape)
        val now = android.os.SystemClock.uptimeMillis()
        if (hide != lastHide || now - lastHideAt >= POLL_MS) {
            lastHide = hide
            lastHideAt = now
            SystemIconHider.apply(service, hide)
        }
    }

    /**
     * A window change starts an animation (app opening, page sliding in), so the first frame is often still the OLD
     * page. Measure right away AND a few more times while the new page settles; the last one wins.
     */
    private fun sampleBurst() {
        burstRun.values.forEach { handler.removeCallbacks(it) }
        sampleNow()
        burstRun.forEach { (d, r) -> handler.postDelayed(r, d) }
    }

    private val burstRun: Map<Long, Runnable> = BURST_DELAYS_MS.associateWith { Runnable { sampleNow() } }

    private fun sampleNow() {
        if (prefs.colorMode != StatusBarColorMode.Auto || view == null || !IslandBus.screenOn.value) return
        sampler.sample(barHeight)
    }

    private fun onLuminance(luminance: Float) {
        if (view == null || prefs.colorMode != StatusBarColorMode.Auto) return
        setBlack(IconContrast.blackIconsOn(luminance, blackIcons))
    }

    private fun setBlack(black: Boolean) {
        blackIcons = black
        view?.setBlackIcons(black, animate = true)
    }

    private fun statusBarHeightPx(): Int {
        val res = service.resources
        val id = res.getIdentifier("status_bar_height", "dimen", "android")
        val px = if (id != 0) res.getDimensionPixelSize(id) else 0
        return if (px > 0) px else (28 * res.displayMetrics.density).toInt()
    }

    private companion object {
        /** Safety net for backgrounds that change without an accessibility event (scrolling, video). */
        const val POLL_MS = 1000L
        /** Follow-up measurements after a window change, while its opening animation finishes. */
        val BURST_DELAYS_MS = longArrayOf(200L, 450L, 800L, 1300L).toList()
    }
}

private const val NOTICE_BAR_FAILSAFE_MS = 1200L
