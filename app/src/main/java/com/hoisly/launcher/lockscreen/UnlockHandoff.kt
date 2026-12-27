package com.hoisly.launcher.lockscreen

import android.os.SystemClock
import androidx.compose.runtime.mutableStateOf

/** The lock screen's half of the unlock animation: how fast the user wants it played (see UnlockMotion). */
data class UnlockExit(val speedPercent: Int)  // = the unlock SPRING percent

/**
 * The lock screen and Home are two Activities, so the animation is played in two halves. When the lock
 * screen starts its half it [arm]s this hand-off; Home picks it up with [consume] as soon as it is back in
 * front and plays the second half. A hand-off that nobody picked up within [MAX_AGE_MS] (the lock screen was
 * closed over some other app, not over Home) is dropped, so it can never play at a random later moment.
 */
object UnlockHandoff {
    private const val MAX_AGE_MS = 2_500L

    @Volatile private var armedAt = NOT_ARMED

    /** True sejak layar mati sampai Home benar-benar memutar animasi unlock. Tanpa batas waktu. */
    @Volatile var owed = false

    /**
     * True from [arm] until Home's half has finished (or the hand-off was dropped). Home watches it to put its icons
     * into the start state while the translucent lock screen is still on top, so nothing flashes at the hand-over.
     */
    val pending = mutableStateOf(false)

    /** True once the lock screen has closed: Home may start right away instead of waiting for onResume. */
    val lockGone = mutableStateOf(false)

    /** The lock screen's half is over. The age is counted from here, so a slow lock half never drops the hand-off. */
    fun lockClosed() {
        if (armedAt == NOT_ARMED) return
        armedAt = SystemClock.uptimeMillis()
        lockGone.value = true
    }

    fun arm() {
        lockGone.value = false
        armedAt = SystemClock.uptimeMillis()
        pending.value = true
    }

    fun clear() {
        armedAt = NOT_ARMED
        pending.value = false
    }

    /** Home is done with the hand-off (its half has played, or nobody picked it up). */
    fun release() {
        pending.value = false
    }

    /** True when a fresh hand-off exists. Each hand-off is returned once. */
    fun consume(): Boolean {
        val at = armedAt
        armedAt = NOT_ARMED
        return at != NOT_ARMED && SystemClock.uptimeMillis() - at <= MAX_AGE_MS
    }

    private const val NOT_ARMED = -1L
}
