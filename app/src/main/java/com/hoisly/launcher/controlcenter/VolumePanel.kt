package com.hoisly.launcher.controlcenter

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
import com.hoisly.launcher.R
import kotlin.math.hypot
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
        v.alpha = 0f
        v.animate().alpha(1f).setDuration(220).start()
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

    private class Item(val stream: Int, val label: Int) {
        val rect = RectF()
    }

    private class PanelView(context: Context, private val onClose: () -> Unit) : View(context) {
        private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        private val items = listOf(
            Item(AudioManager.STREAM_MUSIC, R.string.volume_media),
            Item(AudioManager.STREAM_VOICE_CALL, R.string.volume_call),
            Item(AudioManager.STREAM_RING, R.string.volume_ring),
            Item(AudioManager.STREAM_NOTIFICATION, R.string.volume_notification),
            Item(AudioManager.STREAM_ALARM, R.string.volume_alarm),
            Item(AudioManager.STREAM_SYSTEM, R.string.volume_system),
        )
        private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x73787880 }
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFAFFFFFF.toInt() }
        private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textAlign = Paint.Align.CENTER
        }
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

        fun restartTimer() {
            removeCallbacks(autoClose)
            postDelayed(autoClose, IDLE_MS)
        }

        override fun onDetachedFromWindow() {
            removeCallbacks(autoClose)
            super.onDetachedFromWindow()
        }

        override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
            val short = min(w, h).toFloat()
            val width = short * 0.125f
            val gap = short * 0.028f
            val height = if (w > h) h * 0.56f else h * 0.26f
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
            items.forEach { item ->
                val r = item.rect
                val real = level(item.stream)
                val shown = if (dragging && item === active) dragLevel else real
                clip.reset()
                clip.addRoundRect(r, r.width() / 2f, r.width() / 2f, Path.Direction.CW)
                val save = c.save()
                c.clipPath(clip)
                c.drawRect(r, track)
                c.drawRect(r.left, r.bottom - r.height() * shown, r.right, r.bottom, fill)
                c.restoreToCount(save)
                val cy = r.bottom - r.width() * 0.62f
                val covered = r.height() * shown > r.width() * 0.9f
                drawVolumeIcon(
                    c, item.stream, shown, r.centerX(), cy, r.width() / 44f, 1f,
                    if (covered) 0xFF2B2B2E.toInt() else 0xFFFFFFFF.toInt(),
                )
                val slot = r.width() * 1.2f
                val label = context.getString(item.label)
                text.textSize = r.width() * 0.25f
                val measured = text.measureText(label)
                if (measured > slot) text.textSize *= slot / measured
                c.drawText(label, r.centerX(), r.bottom + r.width() * 0.45f, text)
                text.textSize = r.width() * 0.23f
                c.drawText("${(shown * 100).roundToInt()}%", r.centerX(), r.top - r.width() * 0.22f, text)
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
    }
}
