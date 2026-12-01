package com.hoisly.launcher.lockscreen

import android.os.SystemClock

/** The unlock animation the lock screen should play before it closes (see UnlockMotion). */
data class UnlockExit(val style: String, val speedPercent: Int)

/**
 * The lock screen and Home are two Activities, so the animation is played in two halves. When the lock
 * screen starts its half it [arm]s this hand-off; Home picks it up with [consume] as soon as it is back in
 * front and plays the second half. A hand-off that nobody picked up within [MAX_AGE_MS] (the lock screen was
 * closed over some other app, not over Home) is dropped, so it can never play at a random later moment.
 */
object UnlockHandoff {
    private const val MAX_AGE_MS = 2_500L

    @Volatile private var style: String? = null
    @Volatile private var armedAt = 0L

    fun arm(style: String) {
        this.style = style
        armedAt = SystemClock.uptimeMillis()
    }

    fun clear() {
        style = null
    }

    /** The style to play on Home, or null when no fresh hand-off exists. Each hand-off is returned once. */
    fun consume(): String? {
        val pending = style ?: return null
        style = null
        return if (SystemClock.uptimeMillis() - armedAt <= MAX_AGE_MS) pending else null
    }
}
