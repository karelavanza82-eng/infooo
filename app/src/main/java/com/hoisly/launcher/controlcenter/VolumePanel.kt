package com.hoisly.launcher.controlcenter

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.media.AudioManager
import android.os.Build
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Every volume side by side, opened by holding the volume pill. Only a drag changes a level, so the
 * finger that opened the panel (or a stray tap) never moves anything. Tap outside to close.
 */
internal class VolumePanel(private val context: Context, private val wm: WindowManager) {
    private var view: PanelView? = null

    val isOpen get() = view != null

    fun show() {
        if (view != null) return
        val v = PanelView(context) { close() }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        if (runCatching { wm.addView(v, params) }.isFailure) return
        view = v
        v.enter()
        v.restartTimer()
    }

    /** A hardware key changed a volume while the panel is open. */
    fun refresh() {
        view?.let { it.invalidate(); it.restartTimer() }
    }

    fun close() {
        view?.let { runCatching { wm.removeView(it) } }
        view = null
    }

    private class Item(val stream: Int) {
        val rect = RectF()
    }

    private class PanelView(context: Context, private val onClose: () -> Unit) : View(context) {
        private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        private val items = listOf(
            Item(AudioManager.STREAM_MUSIC),
            Item(AudioManager.STREAM_VOICE_CALL),
            Item(AudioManager.STREAM_RING),
            Item(AudioManager.STREAM_NOTIFICATION),
            Item(AudioManager.STREAM_ALARM),
            Item(AudioManager.STREAM_SYSTEM),
        )
        private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF55555C.toInt() }
        private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1B1B1D.toInt()
            style = Paint.Style.STROKE
            strokeWidth = context.resources.displayMetrics.density
        }
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFAFFFFFF.toInt() }
        private val clip = Path()
        private val slop = ViewConfiguration.get(context).scaledTouchSlop
        private val autoClose = Runnable { onClose() }

        private var active: Item? = null
        private var downX = 0f
        private var downY = 0f
        private var anchorY = 0f
        private var startLevel = 0f
        private var dragLevel = 0f
        private var dragging = false
        private var moved = false

        private var elapsed = 0f
        private val entrance = ValueAnimator.ofFloat(0f, ENTER_TOTAL_MS).apply {
            duration = ENTER_TOTAL_MS.toLong()
            interpolator = LinearInterpolator()
            addUpdateListener { elapsed = it.animatedValue as Float; invalidate() }
        }

        /** Capsules start stacked on the first slot, then slide out to the right; no fading. */
        fun enter() = entrance.start()

        fun restartTimer() {
            removeCallbacks(autoClose)
            postDelayed(autoClose, IDLE_MS)
        }

        override fun onDetachedFromWindow() {
            removeCallbacks(autoClose)
            entrance.cancel()
            super.onDetachedFromWindow()
        }

        override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
            val short = min(w, h).toFloat()
            // Same size as the single volume pill (HoislyVolumeHud.geometry).
            val width = short * 0.11f
            val gap = short * 0.04f
            val height = max(w, h) * 0.165f
            var x = (w - width * items.size - gap * (items.size - 1)) / 2f
            val y = (h - height) / 2f
            items.forEach {
                it.rect.set(x, y, x + width, y + height)
                x += width + gap
            }
        }

        private fun level(stream: Int): Float =
            audio.getStreamVolume(stream).toFloat() / audio.getStreamMaxVolume(stream).coerceAtLeast(1)

        private fun apply(stream: Int, frac: Float) {
            val max = audio.getStreamMaxVolume(stream)
            val step = (frac * max).roundToInt().coerceIn(audio.getStreamMinVolume(stream), max)
            // Ring / notification can be refused in silent or Do Not Disturb mode; the bar then stays put.
            if (step != audio.getStreamVolume(stream)) runCatching { audio.setStreamVolume(stream, step, 0) }
        }

        override fun onDraw(c: Canvas) {
            c.drawColor(0xB3000000.toInt())
            // Drawn last to first, so the first capsule (media) sits on top of the stack.
            for (index in items.indices.reversed()) {
                val item = items[index]
                val r = item.rect
                val t = ((elapsed - HOLD_MS - index * STAGGER_MS) / SPREAD_MS).coerceIn(0f, 1f)
                val spread = 1f - (1f - t) * (1f - t) * (1f - t)
                val frame = c.save()
                c.translate((items[0].rect.left - r.left) * (1f - spread), 0f)
                val real = level(item.stream)
                val shown = if (dragging && item === active) dragLevel else real
                clip.reset()
                clip.addRoundRect(r, r.width() / 2f, r.width() / 2f, Path.Direction.CW)
                val save = c.save()
                c.clipPath(clip)
                c.drawRect(r, track)
                c.drawRect(r.left, r.bottom - r.height() * shown, r.right, r.bottom, fill)
                c.restoreToCount(save)
                c.drawPath(clip, edge)
                val cy = r.bottom - r.width() * 0.62f
                val covered = r.height() * shown > r.width() * 0.9f
                drawVolumeIcon(
                    c, item.stream, shown, r.centerX(), cy, r.width() / 44f, 1f,
                    if (covered) 0xFF2B2B2E.toInt() else 0xFFFFFFFF.toInt(),
                )
                c.restoreToCount(frame)
            }
        }

        override fun onTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    removeCallbacks(autoClose)
                    downX = e.x; downY = e.y
                    dragging = false; moved = false
                    active = items.firstOrNull { it.rect.contains(e.x, e.y) }
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!moved && hypot(e.x - downX, e.y - downY) > slop) {
                        moved = true
                        active?.let {
                            dragging = true
                            anchorY = e.y
                            startLevel = level(it.stream)
                        }
                    }
                    val item = active
                    if (dragging && item != null) {
                        dragLevel = (startLevel + (anchorY - e.y) / item.rect.height()).coerceIn(0f, 1f)
                        apply(item.stream, dragLevel)
                        invalidate()
                    }
                }
                MotionEvent.ACTION_UP -> {
                    val outside = active == null && !moved
                    dragging = false; active = null
                    if (outside) onClose() else { invalidate(); restartTimer() }
                }
                MotionEvent.ACTION_CANCEL -> {
                    dragging = false; active = null
                    invalidate(); restartTimer()
                }
            }
            return true
        }
    }

    private companion object {
        const val IDLE_MS = 5000L
        const val HOLD_MS = 110f
        const val STAGGER_MS = 15f
        const val SPREAD_MS = 280f
        const val ENTER_TOTAL_MS = HOLD_MS + STAGGER_MS * 5 + SPREAD_MS
    }
}
