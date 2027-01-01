package com.hoisly.launcher.controlcenter

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.hardware.display.DisplayManager
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.PathInterpolator
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Hoisly's own iOS-style volume HUD. One fixed design, nothing to customise (light on purpose: one plain View).
 *
 *  - A volume key press pops up a big pill; after a moment it shrinks by itself to a thin flat bar that STAYS.
 *  - Holding the key keeps changing the volume (no repeated tapping needed).
 *  - The pill (big or thin) can be dragged with a finger once it is on screen. Touching alone changes nothing.
 *  - Holding the pill still opens every volume as its own capsule ([VolumePanel]).
 *  - Portrait: vertical, left edge, exactly centred on the real screen height. Landscape: horizontal, top centre.
 *  - Every size is a share of the real screen, so it fits every phone.
 */
class HoislyVolumeHud(private val context: Context, private val wm: WindowManager) {
    private val ui = Handler(Looper.getMainLooper())
    private val repeater = Handler(Looper.getMainLooper())
    private val audio get() = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val displays get() = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private var view: HudView? = null
    private var stream = AudioManager.STREAM_MUSIC
    private var heldDir = 0
    private var heldSince = 0L
    private val panel = VolumePanel(context, wm)

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {}
        override fun onDisplayRemoved(displayId: Int) {}
        override fun onDisplayChanged(displayId: Int) { relayout() }
    }

    /** Hardware volume key. Returns true when consumed (the system volume panel must not also appear). */
    fun onKey(event: KeyEvent): Boolean {
        val code = event.keyCode
        if (code != KeyEvent.KEYCODE_VOLUME_UP && code != KeyEvent.KEYCODE_VOLUME_DOWN) return false
        // This phone ignored our volume changes before: leave the keys to the system.
        if (isUnsupported(context)) return false
        val dir = if (code == KeyEvent.KEYCODE_VOLUME_UP) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
        when (event.action) {
            KeyEvent.ACTION_DOWN -> if (event.repeatCount == 0) {
                stream = audio.contextStream()
                step(dir, true)
                // Holding the key keeps going: our own repeat, so it works the same on every ROM.
                heldDir = dir
                heldSince = SystemClock.uptimeMillis()
                repeater.removeCallbacksAndMessages(null)
                repeater.postDelayed(repeat, FIRST_REPEAT_MS)
            }
            KeyEvent.ACTION_UP -> stopRepeat()
        }
        return true
    }

    /** Dipakai AssistiveTouch: naik / turun volume sesuai situasi dengan HUD Hoisly (bukan panel bawaan). */
    fun press(dir: Int) {
        stream = audio.contextStream()
        step(dir, view == null)
    }

    private val repeat = object : Runnable {
        override fun run() {
            if (heldDir == 0 || SystemClock.uptimeMillis() - heldSince > MAX_HOLD_MS) { stopRepeat(); return }
            step(heldDir, false)
            repeater.postDelayed(this, REPEAT_MS)
        }
    }

    private fun stopRepeat() {
        heldDir = 0
        repeater.removeCallbacksAndMessages(null)
    }

    private fun step(dir: Int, newPress: Boolean) {
        val before = audio.getStreamVolume(stream)
        runCatching { audio.adjustStreamVolume(stream, dir, 0) }
        if (isRefused(before, dir)) {
            if (++refused >= 2) { markUnsupported(); return }
        } else refused = 0
        // While every capsule is open the keys just move the matching one; no second HUD on top.
        if (panel.isOpen) panel.refresh() else show(newPress)
    }

    private var refused = 0

    /** The level should have moved but did not. Raising with headphones is skipped: the safe-volume limit looks the same. */
    private fun isRefused(before: Int, dir: Int): Boolean {
        if (audio.getStreamVolume(stream) != before) return false
        if (dir == AudioManager.ADJUST_LOWER) return before > audio.getStreamMinVolume(stream)
        val headphones = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any {
            it.type != android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER &&
                it.type != android.media.AudioDeviceInfo.TYPE_BUILTIN_EARPIECE &&
                it.type != android.media.AudioDeviceInfo.TYPE_TELEPHONY
        }
        return !headphones && before < audio.getStreamMaxVolume(stream)
    }

    private fun markUnsupported() {
        setUnsupported(context, true)
        stopRepeat()
        ui.post { remove() }
        android.widget.Toast.makeText(context, UNSUPPORTED_TEXT, android.widget.Toast.LENGTH_LONG).show()
    }

    private fun currentLevel(): Float =
        audio.getStreamVolume(stream).toFloat() / audio.getStreamMaxVolume(stream).coerceAtLeast(1)

    /** Finger on the pill: [frac] 0..1 along the bar. */
    private fun setFromTouch(frac: Float) {
        val f = frac.coerceIn(0f, 1f)
        val max = audio.getStreamMaxVolume(stream).coerceAtLeast(1)
        val step = (f * max).roundToInt().coerceAtLeast(audio.getStreamMinVolume(stream))
        if (step != audio.getStreamVolume(stream)) runCatching { audio.setStreamVolume(stream, step, 0) }
        // The bar follows the finger continuously (not the 15 audio steps) so dragging is smooth, never jumpy.
        view?.setLevelDirect(f)
    }

    private fun screen(): Pair<Int, Int> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val b = wm.maximumWindowMetrics.bounds
            if (b.width() > 0 && b.height() > 0) return b.width() to b.height()
        }
        val dm = context.resources.displayMetrics
        return dm.widthPixels to dm.heightPixels
    }

    /** Geometry from the REAL screen: every size is a share of it, so it fits any phone. */
    private fun geometry(): Geometry {
        val (w, h) = screen()
        val landscape = w > h
        val shortSide = min(w, h).toFloat()
        return if (landscape) {
            val len = w * 0.30f
            Geometry(true, len, shortSide * 0.095f, shortSide * 0.02f, (w - len) / 2f, h * 0.06f)
        } else {
            val len = h * 0.165f
            Geometry(false, len, shortSide * 0.11f, shortSide * 0.022f, w * 0.026f, (h - len) / 2f)
        }
    }

    private class Geometry(val landscape: Boolean, val length: Float, val thick: Float, val thin: Float, val x: Float, val y: Float)

    private fun params(g: Geometry, expandedWindow: Boolean): WindowManager.LayoutParams {
        // The thin state keeps a little extra touch width so a finger can still grab it.
        val cross = if (expandedWindow) g.thick else maxOf(g.thin * 3f, 22f * context.resources.displayMetrics.density)
        val wPx = (if (g.landscape) g.length else cross).roundToInt()
        val hPx = (if (g.landscape) cross else g.length).roundToInt()
        return WindowManager.LayoutParams(
            wPx, hPx,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).also {
            it.gravity = Gravity.TOP or Gravity.START
            it.x = g.x.roundToInt()
            it.y = g.y.roundToInt()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                it.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        }
    }

    private var expandedWindow = true

    private fun ensureView(): HudView {
        view?.let { return it }
        val g = geometry()
        val hud = HudView(context, object : HudView.Host {
            override fun onTouchLevel(frac: Float) = setFromTouch(frac)
            override fun onTouchState(down: Boolean) {
                ui.removeCallbacksAndMessages(null)
                if (down) { expandWindow(true); view?.expand() }
                else scheduleHide()
            }
            override fun onCollapsed() { expandWindow(false) }
            override fun onLongPress() {
                stopRepeat()
                ui.removeCallbacksAndMessages(null)
                dismissWindow()
                panel.show()
            }
            override fun onGone() { dismissWindow() }
        })
        hud.configure(g.landscape, g.thick, g.thin)
        hud.stream = stream
        expandedWindow = true
        runCatching { wm.addView(hud, params(g, true)) }
        runCatching { displays.registerDisplayListener(displayListener, ui) }
        view = hud
        return hud
    }

    private fun expandWindow(on: Boolean) {
        val v = view ?: return
        if (expandedWindow == on) return
        expandedWindow = on
        runCatching { wm.updateViewLayout(v, params(geometry(), on)) }
    }

    private fun relayout() {
        val v = view ?: return
        val g = geometry()
        v.configure(g.landscape, g.thick, g.thin)
        runCatching { wm.updateViewLayout(v, params(g, expandedWindow)) }
    }

    /** Every interaction restarts the countdown: after a short idle the HUD fades away completely. */
    private fun scheduleHide() {
        ui.removeCallbacksAndMessages(null)
        ui.postDelayed({ view?.hide() }, IDLE_MS)
    }

    /**
     * Press 1 -> big pill. Press 2 (while visible) -> shrinks to the thin bar.
     * Further presses keep the thin bar and change the volume. No press for IDLE_MS -> disappears.
     */
    private fun show(newPress: Boolean) {
        val existing = view
        val v = ensureView()
        expandWindow(true)
        v.stream = stream
        if (existing == null || !v.isShowing()) {
            v.setLevelDirect(currentLevel())
            v.appear()                      // first press: big pill
        } else {
            v.setLevel(currentLevel())
            if (newPress) v.shrink()        // second press: thin bar (holding the key does not count again)
        }
        scheduleHide()
    }

    /** Fully removes the HUD window once it has faded out (nothing stays on screen). */
    private fun dismissWindow() {
        view?.let { runCatching { wm.removeView(it) } }
        view = null
        expandedWindow = true
        runCatching { displays.unregisterDisplayListener(displayListener) }
    }

    fun remove() {
        stopRepeat()
        panel.close()
        ui.removeCallbacksAndMessages(null)
        runCatching { displays.unregisterDisplayListener(displayListener) }
        view?.let { runCatching { wm.removeView(it) } }
        view = null
    }

    private class HudView(context: Context, private val host: Host) : View(context) {
        interface Host {
            fun onTouchLevel(frac: Float)
            fun onTouchState(down: Boolean)
            fun onCollapsed()
            fun onLongPress()
            fun onGone()
        }

        private val d = context.resources.displayMetrics.density
        private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x73787880 }
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFAFFFFFF.toInt() }
        private val clip = Path()
        private val rect = RectF()
        private var landscape = false
        private var thick = 0f
        private var thin = 0f
        private var level = 0f
        private var shown = 0f
        private var wide = 1f          // 1 = big pill, 0 = thin bar
        private var anim: ValueAnimator? = null
        private var levelAnim: ValueAnimator? = null
        private var touching = false
        private var alphaAnim: ValueAnimator? = null
        private var visibleState = false

        // One shared set of curves + durations so portrait and landscape feel identical.
        private val easeOut = PathInterpolator(0.22f, 1f, 0.36f, 1f)
        private val easeIn = PathInterpolator(0.4f, 0f, 0.9f, 0.6f)
        private val easeInOut = PathInterpolator(0.4f, 0f, 0.2f, 1f)
        private var enter = 0f         // 0 = hidden (off the edge, transparent), 1 = fully in

        init { alpha = 0f }   // starts invisible so there is no flash before the slide-in

        fun isShowing() = visibleState

        var stream = AudioManager.STREAM_MUSIC
            set(value) { field = value; invalidate() }

        private val slop = ViewConfiguration.get(context).scaledTouchSlop
        private var downX = 0f
        private var downY = 0f
        private var anchor = 0f
        private var startLevel = 0f
        private var dragging = false
        private var held = false
        private val longPress = Runnable {
            held = true
            touching = false
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            host.onLongPress()
        }

        override fun onDetachedFromWindow() {
            removeCallbacks(longPress)
            super.onDetachedFromWindow()
        }

        /** Slide in from the screen edge (left in portrait, top in landscape) + fade + a tiny scale. */
        private fun applyEnter(p: Float) {
            enter = p
            val k = 1f - p
            val slide = thick * 0.8f * k
            alpha = p.coerceIn(0f, 1f)
            if (landscape) { translationX = 0f; translationY = -slide } else { translationX = -slide; translationY = 0f }
            val sc = 1f - 0.06f * k
            scaleX = sc; scaleY = sc
        }

        override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
            super.onSizeChanged(w, h, ow, oh)
            if (landscape) { pivotX = w / 2f; pivotY = 0f } else { pivotX = 0f; pivotY = h / 2f }
        }

        fun appear() {
            visibleState = true
            wide = 1f; invalidate()
            animateEnter(1f, 420, easeOut, null)
        }

        fun shrink() { animateEnter(1f, 200, easeOut, null); animateWide(0f, 420, easeInOut) { host.onCollapsed() } }

        fun hide() {
            if (touching) return
            visibleState = false
            animateEnter(0f, 320, easeIn) { host.onGone() }
        }

        private fun animateEnter(to: Float, ms: Long, ip: android.animation.TimeInterpolator, end: (() -> Unit)?) {
            alphaAnim?.cancel()
            alphaAnim = ValueAnimator.ofFloat(enter, to).apply {
                duration = ms; interpolator = ip
                addUpdateListener { applyEnter(it.animatedValue as Float) }
                if (end != null) addListener(object : android.animation.AnimatorListenerAdapter() {
                    private var cancelled = false
                    override fun onAnimationCancel(a: android.animation.Animator) { cancelled = true }
                    override fun onAnimationEnd(a: android.animation.Animator) { if (!cancelled) end() }
                })
                start()
            }
        }

        /** Follows the finger 1:1 - no easing, so a drag is perfectly even. */
        fun setLevelDirect(v: Float) {
            levelAnim?.cancel()
            level = v.coerceIn(0f, 1f); shown = level; invalidate()
        }

        fun configure(landscape: Boolean, thick: Float, thin: Float) {
            this.landscape = landscape; this.thick = thick; this.thin = thin
            if (landscape) { pivotX = width / 2f; pivotY = 0f } else { pivotX = 0f; pivotY = height / 2f }
            applyEnter(enter)
            invalidate()
        }

        fun setLevel(v: Float) {
            level = v.coerceIn(0f, 1f)
            levelAnim?.cancel()
            levelAnim = ValueAnimator.ofFloat(shown, level).apply {
                duration = 140; interpolator = DecelerateInterpolator()
                addUpdateListener { shown = it.animatedValue as Float; invalidate() }
                start()
            }
        }

        fun expand() { visibleState = true; animateEnter(1f, 200, easeOut, null); animateWide(1f, 340, easeOut, null) }

        private fun animateWide(to: Float, ms: Long, ip: android.animation.TimeInterpolator = easeOut, end: (() -> Unit)?) {
            anim?.cancel()
            anim = ValueAnimator.ofFloat(wide, to).apply {
                duration = ms; interpolator = ip
                addUpdateListener { wide = it.animatedValue as Float; invalidate() }
                if (end != null) addListener(object : android.animation.AnimatorListenerAdapter() {
                    private var cancelled = false
                    override fun onAnimationCancel(a: android.animation.Animator) { cancelled = true }
                    override fun onAnimationEnd(a: android.animation.Animator) { if (!cancelled) end() }
                })
                start()
            }
        }

        /**
         * Touching never changes the volume by itself. A real drag moves the level relative to where it was;
         * a finger held still opens all capsules. Raw coordinates, because the window resizes under the finger.
         */
        override fun onTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    touching = true; dragging = false; held = false
                    downX = e.rawX; downY = e.rawY
                    host.onTouchState(true)
                    postDelayed(longPress, HOLD_MS)
                }
                MotionEvent.ACTION_MOVE -> if (!held) {
                    val pos = if (landscape) e.rawX else -e.rawY
                    if (!dragging && hypot(e.rawX - downX, e.rawY - downY) > slop) {
                        dragging = true
                        removeCallbacks(longPress)
                        anchor = pos; startLevel = shown
                    }
                    if (dragging) {
                        val length = (if (landscape) width else height).coerceAtLeast(1)
                        host.onTouchLevel(startLevel + (pos - anchor) / length)
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    removeCallbacks(longPress)
                    if (!held) { touching = false; host.onTouchState(false) }
                }
            }
            return true
        }

        override fun onDraw(c: Canvas) {
            val t = thin + (thick - thin) * wide
            val w = width.toFloat(); val h = height.toFloat()
            if (landscape) rect.set(0f, 0f, w, t) else rect.set(0f, 0f, t, h)
            val r = t / 2f
            clip.reset(); clip.addRoundRect(rect, r, r, Path.Direction.CW)
            val save = c.save()
            c.clipPath(clip)
            c.drawRect(rect, track)
            if (landscape) c.drawRect(0f, 0f, w * shown, t, fill) else c.drawRect(0f, h * (1f - shown), t, h, fill)
            c.restoreToCount(save)
            val a = ((wide - 0.5f) * 2f).coerceIn(0f, 1f)
            if (a > 0f) {
                val cx = if (landscape) thick * 0.62f else t / 2f
                val cy = if (landscape) t / 2f else h - thick * 0.62f
                val covered = if (landscape) w * shown > cx + thick * 0.3f else h * shown > thick * 0.62f + thick * 0.3f
                drawVolumeIcon(c, stream, level, cx, cy, thick / 44f, a, if (covered) 0xFF2B2B2E.toInt() else 0xFFFFFFFF.toInt())
            }
        }
    }

    companion object {
        const val UNSUPPORTED_TEXT = "Perangkat kamu tidak mendukung Volume Hoisly. Tombol volume memakai bawaan HP."

        private fun prefs(c: Context) = c.getSharedPreferences("hoisly_volume", Context.MODE_PRIVATE)
        fun isUnsupported(c: Context) = prefs(c).getBoolean("unsupported", false)
        fun setUnsupported(c: Context, value: Boolean) = prefs(c).edit().putBoolean("unsupported", value).apply()
        const val IDLE_MS = 2500L
        const val HOLD_MS = 350L
        const val FIRST_REPEAT_MS = 380L
        const val REPEAT_MS = 70L
        const val MAX_HOLD_MS = 12000L
    }
}
