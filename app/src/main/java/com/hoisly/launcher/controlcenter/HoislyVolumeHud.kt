package com.hoisly.launcher.controlcenter

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import kotlin.math.roundToInt

/**
 * Hoisly's own iOS-style volume HUD: a slim vertical pill at the left edge that widens with a speaker icon on a
 * volume-key press, then shrinks to a thin bar and fades out. Portrait and landscape. It is fixed on purpose
 * (no settings, nothing to customise), so it stays light: one plain View, no Compose.
 */
class HoislyVolumeHud(private val context: Context, private val wm: WindowManager) {
    private val handler = Handler(Looper.getMainLooper())
    private var view: HudView? = null
    private val audio get() = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    /** Handles a hardware volume key. Returns true when consumed (the system panel must not also appear). */
    fun onKey(event: KeyEvent): Boolean {
        val code = event.keyCode
        if (code != KeyEvent.KEYCODE_VOLUME_UP && code != KeyEvent.KEYCODE_VOLUME_DOWN) return false
        if (event.action == KeyEvent.ACTION_DOWN) {
            val stream = when (audio.mode) {
                AudioManager.MODE_IN_CALL, AudioManager.MODE_IN_COMMUNICATION -> AudioManager.STREAM_VOICE_CALL
                AudioManager.MODE_RINGTONE -> AudioManager.STREAM_RING
                else -> AudioManager.STREAM_MUSIC
            }
            runCatching {
                audio.adjustStreamVolume(
                    stream,
                    if (code == KeyEvent.KEYCODE_VOLUME_UP) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
                    0,
                )
            }
            show(audio.getStreamVolume(stream).toFloat() / audio.getStreamMaxVolume(stream).coerceAtLeast(1))
        }
        return true
    }

    private fun show(level: Float) {
        val v = view ?: HudView(context).also { hud ->
            val p = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT,
            )
            p.gravity = Gravity.START or Gravity.CENTER_VERTICAL
            p.x = (10 * context.resources.displayMetrics.density).roundToInt()
            runCatching { wm.addView(hud, p) }
            view = hud
        }
        v.requestLayout()
        v.setLevel(level)
        v.expand()
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ v.collapse() }, EXPANDED_MS)
        handler.postDelayed({ v.fadeOut { remove() } }, EXPANDED_MS + COLLAPSED_MS)
    }

    fun remove() {
        handler.removeCallbacksAndMessages(null)
        view?.let { runCatching { wm.removeView(it) } }
        view = null
    }

    private class HudView(context: Context) : View(context) {
        private val d = context.resources.displayMetrics.density
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
        private val back = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66808088 }
        private val icon = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2B2B2E.toInt() }
        private val iconStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF2B2B2E.toInt(); style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeWidth = 2f * d
        }
        private val rect = RectF()
        private val speaker = Path()
        private var level = 0f
        private var shown = 0f      // animated level
        private var wide = 0f       // 1 = expanded pill, 0 = thin bar
        private var anim: ValueAnimator? = null
        private var levelAnim: ValueAnimator? = null

        // Landscape has little height: the pill adapts to the current screen every time it is measured.
        override fun onMeasure(w: Int, h: Int) {
            val dm = resources.displayMetrics
            val barH = minOf(170f * d, dm.heightPixels * 0.5f)
            setMeasuredDimension((44f * d).roundToInt(), barH.roundToInt())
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

        fun expand() { alpha = 1f; animateWide(1f, 220) }
        fun collapse() { animateWide(0f, 260) }
        fun fadeOut(done: () -> Unit) {
            animate().alpha(0f).setDuration(220).withEndAction(done).start()
        }

        private fun animateWide(to: Float, ms: Long) {
            animate().cancel()
            anim?.cancel()
            anim = ValueAnimator.ofFloat(wide, to).apply {
                duration = ms; interpolator = DecelerateInterpolator()
                addUpdateListener { wide = it.animatedValue as Float; invalidate() }
                start()
            }
        }

        override fun onDraw(c: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            val barW = (7f + 37f * wide) * d
            val left = 0f
            rect.set(left, 0f, left + barW, h)
            val r = barW / 2f
            val save = c.save()
            val clip = Path().apply { addRoundRect(rect, r, r, Path.Direction.CW) }
            c.clipPath(clip)
            c.drawRoundRect(rect, r, r, back)
            val fh = h * shown
            c.drawRect(left, h - fh, left + barW, h, fill)
            c.restoreToCount(save)
            if (wide > 0.5f) drawSpeaker(c, left + barW / 2f, h - 24f * d, (wide - 0.5f) * 2f)
        }

        private fun drawSpeaker(c: Canvas, cx: Float, cy: Float, a: Float) {
            val s = d
            icon.alpha = (255 * a).toInt(); iconStroke.alpha = (255 * a).toInt()
            speaker.reset()
            speaker.moveTo(cx - 8 * s, cy - 3 * s); speaker.lineTo(cx - 4 * s, cy - 3 * s)
            speaker.lineTo(cx + 1 * s, cy - 8 * s); speaker.lineTo(cx + 1 * s, cy + 8 * s)
            speaker.lineTo(cx - 4 * s, cy + 3 * s); speaker.lineTo(cx - 8 * s, cy + 3 * s); speaker.close()
            c.drawPath(speaker, icon)
            if (level <= 0.001f) {
                c.drawLine(cx + 4 * s, cy - 3 * s, cx + 9 * s, cy + 3 * s, iconStroke)
                c.drawLine(cx + 9 * s, cy - 3 * s, cx + 4 * s, cy + 3 * s, iconStroke)
            } else {
                val arc = RectF(cx - 3 * s, cy - 5 * s, cx + 7 * s, cy + 5 * s)
                c.drawArc(arc, -50f, 100f, false, iconStroke)
                if (level > 0.5f) c.drawArc(RectF(cx - 6 * s, cy - 9 * s, cx + 10 * s, cy + 9 * s), -50f, 100f, false, iconStroke)
            }
        }
    }

    private companion object {
        const val EXPANDED_MS = 1800L
        const val COLLAPSED_MS = 1200L
    }
}
