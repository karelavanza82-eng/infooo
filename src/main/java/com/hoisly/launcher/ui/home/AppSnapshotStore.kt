package com.hoisly.launcher.ui.home

import android.os.SystemClock
import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import kotlin.math.sqrt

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
        return pick?.image?.also { it.asAndroidBitmap().prepareToDraw() }
    }

    // ---- Per-app last picture, used when OPENING an app (the card shows the real app instead of a coloured card) ----

    private val perApp = LinkedHashMap<String, ArrayDeque<Entry>>()

    private fun bytes(e: Entry): Long = e.image.width.toLong() * e.image.height.toLong() * 4L

    /**
     * Remembers the NEWEST picture of [pkg]. Every good picture replaces the older ones, so the opening card always shows
     * the app as it was LAST seen (scrolled, on its last page), not the page it showed when it was first opened.
     * There is no limit on the number of apps (20-30 apps in Recents all keep their picture); only a very large memory
     * budget ([BUDGET_BYTES]) drops the least recently used apps, so a phone can never run out of memory.
     */
    @Synchronized fun putFor(pkg: String, image: ImageBitmap) {
        image.asAndroidBitmap().prepareToDraw()
        val q = perApp.remove(pkg) ?: ArrayDeque()
        q.addLast(Entry(image, SystemClock.uptimeMillis()))
        while (q.size > PER_APP) q.removeFirst()
        perApp[pkg] = q // re-insert = most recently used goes last
        var total = perApp.values.sumOf { d -> d.sumOf { bytes(it) } }
        while (total > BUDGET_BYTES && perApp.size > 1) {
            val oldest = perApp.keys.first()
            if (oldest == pkg) break
            total -= perApp.remove(oldest)?.sumOf { bytes(it) } ?: 0L
        }
    }

    /**
     * The app just left the screen at [leftAt]: Android starts its own shrinking motion a moment before the window event
     * arrives, so pictures taken in the last [SETTLE_MS] show an already shrunken app and are dropped. Only the newest
     * clean picture stays (one per app keeps the memory small).
     */
    @Synchronized fun seal(pkg: String, leftAt: Long) {
        val q = perApp[pkg] ?: return
        val limit = leftAt - SETTLE_MS
        val clean = q.lastOrNull { it.takenAt <= limit }
        val keep = clean ?: q.firstOrNull() ?: return
        q.clear()
        q.addLast(keep)
    }

    /** The newest picture of [pkg] for the opening card, or `null` if the app was never seen in front (cold start). */
    @Synchronized fun peekFor(pkg: String): ImageBitmap? = perApp[pkg]?.lastOrNull()?.image?.also { it.asAndroidBitmap().prepareToDraw() }

    /** Does [pkg] already have a picture? */
    @Synchronized fun hasFor(pkg: String): Boolean = perApp[pkg]?.isNotEmpty() == true

    /** The app was removed from Recents (or is not running any more): its old picture must not be shown again. */
    @Synchronized fun forget(pkg: String) { perApp.remove(pkg) }

    @Synchronized fun forgetAll() { perApp.clear() }

    /** Membuang gambar aplikasi yang tidak ada di [packages] (sudah digeser dari recent). */
    @Synchronized fun retainOnly(packages: Set<String>) { perApp.keys.retainAll(packages) }

    /**
     * `false` for a picture that is (nearly) one flat colour or almost pure black: that is an app that is still starting
     * (black window before its first frame) or a blank page, never the app's real content. Such a picture must not become
     * the opening / closing card, or the card shows up black ("sometimes the animation is just a black rectangle").
     * Returns `true` when the check itself fails, so a picture is never thrown away because of an error here.
     */
    fun isUsable(image: ImageBitmap): Boolean = try {
        val w = 24
        val h = 40
        var src = image.asAndroidBitmap()
        if (src.config == Bitmap.Config.HARDWARE) src = src.copy(Bitmap.Config.ARGB_8888, false) ?: return true
        val small = Bitmap.createScaledBitmap(src, w, h, true)
        val px = IntArray(w * h)
        small.getPixels(px, 0, w, 0, 0, w, h)
        var sum = 0.0
        var sumSq = 0.0
        for (p in px) {
            val l = 0.299 * ((p shr 16) and 255) + 0.587 * ((p shr 8) and 255) + 0.114 * (p and 255)
            sum += l
            sumSq += l * l
        }
        val n = px.size
        val mean = sum / n
        val std = sqrt((sumSq / n - mean * mean).coerceAtLeast(0.0))
        // flat colour: nothing to see; very dark and almost flat: a black window that has not drawn yet
        !(std < 4.0 || (mean < 14.0 && std < 14.0))
    } catch (_: Throwable) { true }

    private const val RING_SIZE = 3
    private const val SETTLE_MS = 650L
    private const val PER_APP = 3
    /** About 60 pictures of 1100 px; far more than anybody keeps in Recents. */
    private const val BUDGET_BYTES = 140L * 1024L * 1024L
}
