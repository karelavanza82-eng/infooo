package com.hoisly.launcher.lockscreen

import android.os.SystemClock

/** The lock screen's half of the unlock animation: how fast the user wants it played (see UnlockMotion). */
data class UnlockExit(val speedPercent: Int)

/**
 * The lock screen and Home are two Activities, so the animation is played in two halves. When the lock
 * screen starts its half it [arm]s this hand-off; Home picks it up with [consume] as soon as it is back in
 * front and plays the second half. A hand-off that nobody picked up within [MAX_AGE_MS] (the lock screen was
 * closed over some other app, not over Home) is dropped, so it can never play at a random later moment.
 */
object UnlockHandoff {
    private const val MAX_AGE_MS = 2_500L

    @Volatile private var armedAt = NOT_ARMED

    fun arm() {
        armedAt = SystemClock.uptimeMillis()
    }

    fun clear() {
        armedAt = NOT_ARMED
    }

    /** True when a fresh hand-off exists. Each hand-off is returned once. */
    fun consume(): Boolean {
        val at = armedAt
        armedAt = NOT_ARMED
        return at != NOT_ARMED && SystemClock.uptimeMillis() - at <= MAX_AGE_MS
    }

    private const val NOT_ARMED = -1L
}
