package com.hoisly.launcher.controlcenter

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.media.AudioAttributes
import android.media.AudioManager

/** The volume that matters right now: call, ringing, alarm, otherwise media. */
internal fun AudioManager.contextStream(): Int = when (mode) {
    AudioManager.MODE_IN_CALL, AudioManager.MODE_IN_COMMUNICATION -> AudioManager.STREAM_VOICE_CALL
    AudioManager.MODE_RINGTONE -> AudioManager.STREAM_RING
    else ->
        if (activePlaybackConfigurations.any { it.audioAttributes.usage == AudioAttributes.USAGE_ALARM }) {
            AudioManager.STREAM_ALARM
        } else {
            AudioManager.STREAM_MUSIC
        }
}

/** Small vector icon for a volume stream, drawn on a 44-unit capsule ([u] = one unit in px). */
internal fun drawVolumeIcon(
    c: Canvas, stream: Int, level: Float, cx: Float, cy: Float, u: Float, alpha: Float, color: Int,
) {
    val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    fill.color = color
    fill.alpha = (255 * alpha).toInt()
    val line = Paint(fill).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 2f * u
    }
    val p = Path()
    fun move(x: Float, y: Float) = p.moveTo(cx + x * u, cy + y * u)
    fun to(x: Float, y: Float) = p.lineTo(cx + x * u, cy + y * u)
    fun seg(x1: Float, y1: Float, x2: Float, y2: Float) =
        c.drawLine(cx + x1 * u, cy + y1 * u, cx + x2 * u, cy + y2 * u, line)
    fun box(l: Float, t: Float, r: Float, b: Float) = RectF(cx + l * u, cy + t * u, cx + r * u, cy + b * u)

    when (stream) {
        AudioManager.STREAM_VOICE_CALL -> {
            line.strokeWidth = 4.5f * u
            move(-6f, -7f); p.quadTo(cx - 7 * u, cy + 7 * u, cx + 7 * u, cy + 6 * u)
            c.drawPath(p, line)
            c.drawCircle(cx - 6 * u, cy - 6 * u, 3 * u, fill)
            c.drawCircle(cx + 6 * u, cy + 6 * u, 3 * u, fill)
        }
        AudioManager.STREAM_RING -> {
            move(-8f, 5f); to(-5.5f, 2f); to(-5.5f, -2f)
            p.cubicTo(cx - 5.5f * u, cy - 10 * u, cx + 5.5f * u, cy - 10 * u, cx + 5.5f * u, cy - 2 * u)
            to(5.5f, 2f); to(8f, 5f); p.close()
            c.drawPath(p, fill)
            c.drawCircle(cx, cy + 7.5f * u, 2 * u, fill)
        }
        AudioManager.STREAM_NOTIFICATION -> {
            c.drawRoundRect(box(-8f, -7f, 8f, 5f), 4 * u, 4 * u, fill)
            move(-5f, 4f); to(-5f, 9f); to(1f, 4f); p.close()
            c.drawPath(p, fill)
        }
        AudioManager.STREAM_ALARM -> {
            c.drawCircle(cx, cy + u, 7 * u, line)
            seg(0f, 1f, 0f, -3f); seg(0f, 1f, 3f, 2f)
            seg(-8f, -5f, -5f, -8f); seg(8f, -5f, 5f, -8f)
        }
        AudioManager.STREAM_SYSTEM -> {
            c.drawRoundRect(box(-5f, -9f, 5f, 9f), 2.5f * u, 2.5f * u, line)
            seg(-1.5f, 6f, 1.5f, 6f)
        }
        else -> {
            move(-8f, -3f); to(-4f, -3f); to(1f, -8f); to(1f, 8f); to(-4f, 3f); to(-8f, 3f); p.close()
            c.drawPath(p, fill)
            if (level <= 0.001f) {
                seg(4f, -3f, 9f, 3f); seg(9f, -3f, 4f, 3f)
            } else {
                c.drawArc(box(-3f, -5f, 7f, 5f), -50f, 100f, false, line)
                if (level > 0.5f) c.drawArc(box(-6f, -9f, 10f, 9f), -50f, 100f, false, line)
            }
        }
    }
}
