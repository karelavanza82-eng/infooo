package com.hoisly.launcher.ui.home

import android.os.SystemClock

/**
 * How the app in front was turned when it is closed. The launcher is portrait-only, so an app that was in landscape
 * leaves the screen turned by a quarter; the closing surface starts turned the same way and swings back upright
 * while it shrinks, instead of snapping to portrait first.
 *
 * Written by the accessibility service on display rotation changes, read once when a closing surface starts.
 */
object AppOrientationHint {
    @Volatile private var degrees = 0f
    @Volatile private var upright = 0L

    /** [rotation] is a `Surface.ROTATION_*` value of the default display while another app is in front. */
    fun onDisplayRotation(rotation: Int) {
        when (rotation) {
            android.view.Surface.ROTATION_90 -> { degrees = 90f; upright = 0L }
            android.view.Surface.ROTATION_270 -> { degrees = -90f; upright = 0L }
            else -> if (upright == 0L) upright = SystemClock.uptimeMillis()
        }
    }

    /** Forgets the previous app: called when a new app is started from the launcher. */
    fun reset() { degrees = 0f; upright = 0L }

    /**
     * The turn (degrees, clockwise) the closing surface starts with, or 0. Going Home turns the display back to
     * portrait just before the launcher resumes, so an upright reading that is only a moment old still counts.
     */
    fun consume(): Float {
        val d = degrees
        val u = upright
        degrees = 0f; upright = 0L
        if (d == 0f) return 0f
        return if (u == 0L || SystemClock.uptimeMillis() - u < RECENT_MS) d else 0f
    }

    private const val RECENT_MS = 900L
}
