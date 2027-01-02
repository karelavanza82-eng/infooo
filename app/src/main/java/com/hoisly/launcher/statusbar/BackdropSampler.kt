package com.hoisly.launcher.statusbar

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Display
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Measures how bright the screen is right behind the status bar, whatever app is in front.
 * Uses the accessibility screenshot (the service already declares canTakeScreenshot), keeps only
 * the top strip and reports its median luminance on the main thread. Nothing is stored or sent.
 */
class BackdropSampler(
    private val service: AccessibilityService,
    private val onLuminance: (Float) -> Unit,
) {
    private val worker: ExecutorService = Executors.newSingleThreadExecutor { r ->
        Thread(r, "hoisly-backdrop").apply { priority = Thread.MIN_PRIORITY }
    }
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var busy = false
    @Volatile private var busySince = 0L
    @Volatile private var again = false
    @Volatile private var failures = 0
    private var lastRequest = 0L
    private var lastStrip = 0
    private var scheduled = false

    private val scheduledRun = Runnable {
        scheduled = false
        sample(lastStrip)
    }

    /**
     * [stripHeightPx] is the status bar height. A call that comes too early (or while a screenshot is still being
     * measured) is NOT thrown away any more: it is remembered and runs as soon as the system allows it, so the last
     * change on screen is always measured. Before, such a call was dropped and the colour stayed wrong until the next
     * poll, which on a black page could take 10-15 seconds.
     */
    fun sample(stripHeightPx: Int) {
        if (stripHeightPx <= 0) return
        lastStrip = stripHeightPx
        val now = SystemClock.uptimeMillis()
        // Watchdog: a screenshot callback that never came back must not block sampling forever.
        if (busy && now - busySince > BUSY_TIMEOUT_MS) busy = false
        if (busy) {
            again = true
            return
        }
        // Notification Center sedang ditarik: jangan rebut jatah screenshot-nya.
        val wait = maxOf(MIN_INTERVAL_MS - (now - lastRequest), com.hoisly.launcher.lockscreen.NotificationCenterBridge.shotHoldUntil - now)
        if (wait > 0) {
            schedule(wait)
            return
        }
        busy = true
        busySince = now
        lastRequest = now
        again = false
        val started = runCatching {
            service.takeScreenshot(Display.DEFAULT_DISPLAY, worker, object : AccessibilityService.TakeScreenshotCallback {
                override fun onSuccess(result: AccessibilityService.ScreenshotResult) {
                    val luminance = runCatching { measure(result, stripHeightPx) }.getOrNull()
                    busy = false
                    if (luminance != null) {
                        failures = 0
                        main.post { onLuminance(luminance) }
                    } else {
                        retryAfterFailure()
                    }
                    if (again) main.post { schedule(MIN_INTERVAL_MS) }
                }

                override fun onFailure(errorCode: Int) {
                    busy = false
                    retryAfterFailure()
                    if (again) main.post { schedule(MIN_INTERVAL_MS) }
                }
            })
        }.isSuccess
        if (!started) {
            busy = false
            main.post { retryAfterFailure() }
        }
    }

    private fun schedule(delayMs: Long) {
        if (scheduled) return
        scheduled = true
        main.postDelayed(scheduledRun, delayMs.coerceAtLeast(0L))
    }

    /** The system refused the screenshot (too soon after the last one, a transition in progress ...): try again shortly. */
    private fun retryAfterFailure() {
        if (++failures > MAX_RETRIES) {
            failures = 0
            return
        }
        main.post { schedule(RETRY_MS) }
    }

    private fun measure(result: AccessibilityService.ScreenshotResult, stripHeightPx: Int): Float {
        val buffer = result.hardwareBuffer
        try {
            val hardware = Bitmap.wrapHardwareBuffer(buffer, result.colorSpace) ?: error("no bitmap")
            // Only the status bar strip is needed. Copying the whole screen to ARGB_8888 on every sample was a big
            // allocation + GPU readback that caused dropped frames while scrolling, so crop first and copy the strip.
            val cropH = stripHeightPx.coerceIn(1, hardware.height)
            val soft = runCatching {
                val strip = Bitmap.createBitmap(hardware, 0, 0, hardware.width, cropH)
                val copy = strip.copy(Bitmap.Config.ARGB_8888, false)
                if (strip !== hardware) strip.recycle()
                copy
            }.getOrNull() ?: hardware.copy(Bitmap.Config.ARGB_8888, false)
            hardware.recycle()
            try {
                val w = soft.width
                val h = stripHeightPx.coerceIn(1, soft.height)
                val strip = IntArray(w * h)
                soft.getPixels(strip, 0, w, 0, 0, w, h)
                val picked = IntArray(((w + STEP_X - 1) / STEP_X) * ((h + STEP_Y - 1) / STEP_Y))
                var n = 0
                var y = 0
                while (y < h) {
                    var x = 0
                    while (x < w) {
                        picked[n++] = strip[y * w + x]
                        x += STEP_X
                    }
                    y += STEP_Y
                }
                return IconContrast.medianLuminance(picked.copyOf(n))
            } finally {
                soft.recycle()
            }
        } finally {
            buffer.close()
        }
    }

    fun close() {
        main.removeCallbacks(scheduledRun)
        scheduled = false
        worker.shutdown()
    }

    private companion object {
        /** The system itself refuses screenshots closer than about 333 ms; a little above that is the fastest that works. */
        const val MIN_INTERVAL_MS = 350L
        const val RETRY_MS = 300L
        const val MAX_RETRIES = 4
        const val BUSY_TIMEOUT_MS = 2_000L
        const val STEP_X = 16
        const val STEP_Y = 6
    }
}
