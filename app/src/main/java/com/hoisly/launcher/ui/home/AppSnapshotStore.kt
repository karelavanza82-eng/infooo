package com.hoisly.launcher.ui.home

import android.os.SystemClock
import androidx.compose.ui.graphics.ImageBitmap

/**
 * The last picture of the app that is in front, kept only in memory, so that closing it into the Dynamic Island
 * can shrink the REAL app (for example TikTok) instead of a plain coloured card.
 *
 * Written by the accessibility service ([com.hoisly.launcher.controlcenter.ShadeService]) a little less than once a
 * second while another app is in front and the island close style is selected; read once when the closing starts.
 * Nothing here is ever written to disk or sent anywhere.
 */
object AppSnapshotStore {
    private class Entry(val image: ImageBitmap, val takenAt: Long)

    /** Only true while the island close style is chosen: otherwise the service takes no pictures at all. */
    @Volatile var enabled: Boolean = false

    private val ring = ArrayDeque<Entry>()

    /** Forgets everything: called when a new app is started from the launcher. */
    @Synchronized fun reset() { ring.clear() }

    @Synchronized fun put(image: ImageBitmap) {
        ring.addLast(Entry(image, SystemClock.uptimeMillis()))
        while (ring.size > RING_SIZE) ring.removeFirst()
    }

    /**
     * The picture to shrink. Going Home starts the system's own app-leaving motion a moment before the launcher
     * is back, and a picture taken during it would show an already shrunken app, so the newest picture that is a
     * little older than now wins; if there is none, the oldest one we have.
     */
    @Synchronized fun consume(): ImageBitmap? {
        val limit = SystemClock.uptimeMillis() - SETTLE_MS
        val pick = ring.lastOrNull { it.takenAt <= limit } ?: ring.firstOrNull()
        ring.clear()
        return pick?.image
    }

    private const val RING_SIZE = 3
    private const val SETTLE_MS = 450L
}
