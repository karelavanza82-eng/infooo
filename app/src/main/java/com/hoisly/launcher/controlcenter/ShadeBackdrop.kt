package com.hoisly.launcher.controlcenter

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.Display
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.hoisly.launcher.ui.glass.WallpaperBlur
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.Executors

/** True while the shade sits over a bright backdrop: notification text turns dark, cards turn light. */
val LocalShadeLight = staticCompositionLocalOf { false }

/**
 * How bright the screen is behind the shade, so notification text can pick black or white by itself.
 *
 * Preferred source: a screenshot taken just before the shade opens (whatever app is in front).
 * Fallback: the wallpaper, when the service cannot take screenshots. Only a single number is
 * kept; nothing is stored or sent.
 */
object ShadeBackdrop {
    private val mutable = MutableStateFlow(0.15f)
    val luminance: StateFlow<Float> = mutable

    /**
     * Small copy of what was really on screen just before the shade opened (app, game, home...). Used as the
     * backdrop on devices without cross-window blur, instead of a static wallpaper picture.
     */
    private val mutableSnapshot = MutableStateFlow<ImageBitmap?>(null)
    val snapshot: StateFlow<ImageBitmap?> = mutableSnapshot

    /**
     * Glass source made from the same screenshot: the Control Center glass (Liquid or Frosted) refracts / blurs
     * what is REALLY behind the shade, so the glass follows the app instead of showing a static wallpaper slice.
     */
    private val mutableGlass = MutableStateFlow<com.hoisly.launcher.ui.glass.GlassSource?>(null)
    val glassSource: StateFlow<com.hoisly.launcher.ui.glass.GlassSource?> = mutableGlass

    /** Forget the last screen when the shade closes, so the next open never shows a stale picture of an old app. */
    fun clear() {
        mutableSnapshot.value = null
        mutableGlass.value = null
    }

    private val worker by lazy { Executors.newSingleThreadExecutor() }
    @Volatile private var busy = false
    private var lastRequest = 0L

    /** Takes a screenshot (off the main thread) and publishes its median brightness. Call before the shade is visible. */
    fun sample(service: AccessibilityService) {
        val now = SystemClock.uptimeMillis()
        if (busy || now - lastRequest < MIN_INTERVAL_MS) return
        busy = true
        lastRequest = now
        val started = runCatching {
            service.takeScreenshot(Display.DEFAULT_DISPLAY, worker, object : AccessibilityService.TakeScreenshotCallback {
                override fun onSuccess(result: AccessibilityService.ScreenshotResult) {
                    runCatching { measure(result) }.getOrNull()?.let { mutable.value = it }
                    busy = false
                }

                override fun onFailure(errorCode: Int) {
                    busy = false
                }
            })
        }.isSuccess
        if (!started) busy = false
    }

    /** Wallpaper brightness: the starting value, and the answer when screenshots are not allowed. */
    suspend fun loadWallpaper(ctx: Context) {
        val map = try { WallpaperBlur.load(ctx)?.luminance } catch (_: Throwable) { null } ?: return
        mutable.value = map.mean(0f, 0f, map.width.toFloat(), map.height.toFloat())
    }

    private fun measure(result: AccessibilityService.ScreenshotResult): Float {
        val buffer = result.hardwareBuffer
        try {
            val hardware = Bitmap.wrapHardwareBuffer(buffer, result.colorSpace) ?: error("no bitmap")
            val soft = hardware.copy(Bitmap.Config.ARGB_8888, false)
            hardware.recycle()
            try {
                // Keep a small live copy of the real screen for the no-window-blur fallback backdrop.
                runCatching { mutableGlass.value = com.hoisly.launcher.ui.glass.WallpaperBlur.fromScreenshot(soft, deepFrost = true) }
                runCatching {
                    val sw = (soft.width / SNAPSHOT_DOWNSCALE).coerceAtLeast(1)
                    val sh = (soft.height / SNAPSHOT_DOWNSCALE).coerceAtLeast(1)
                    mutableSnapshot.value = Bitmap.createScaledBitmap(soft, sw, sh, true).asImageBitmap()
                }
                val w = soft.width
                val h = soft.height
                val row = IntArray(w)
                val picked = ArrayList<Float>(((w / STEP) + 1) * ((h / STEP) + 1))
                var y = 0
                while (y < h) {
                    soft.getPixels(row, 0, w, 0, y, w, 1)
                    var x = 0
                    while (x < w) {
                        val p = row[x]
                        val r = (p shr 16) and 0xFF
                        val g = (p shr 8) and 0xFF
                        val b = p and 0xFF
                        picked.add((0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f)
                        x += STEP
                    }
                    y += STEP
                }
                picked.sort()
                return if (picked.isEmpty()) mutable.value else picked[picked.size / 2]
            } finally {
                soft.recycle()
            }
        } finally {
            buffer.close()
        }
    }

    /**
     * Light or dark decision. The backdrop is first darkened by the user's dim scrim, then the
     * choice is made with a margin: above [LIGHT_ABOVE] the light card and black text are used.
     */
    fun isLight(backdropLuminance: Float, dim: Float): Boolean {
        val behindGlass = backdropLuminance * (1f - dim) + 0.04f * dim
        return behindGlass > LIGHT_ABOVE
    }

    const val LIGHT_ABOVE = 0.60f
    private const val STEP = 24
    private const val SNAPSHOT_DOWNSCALE = 8
    private const val MIN_INTERVAL_MS = 120L
}

/** Text and chip colours for the notification side, picked from the backdrop. */
fun ShadePalette.adaptTo(light: Boolean): ShadePalette {
    val ink = if (light) Color(0xFF111113) else Color.White
    return copy(
        dark = !light,
        text = ink,
        textSecondary = ink.copy(alpha = if (light) 0.68f else 0.74f),
        onInactive = ink,
        inactive = ink.copy(alpha = 0.14f),
        chip = ink.copy(alpha = 0.16f),
        card = ink.copy(alpha = 0.10f),
        handle = ink.copy(alpha = 0.40f),
        active = ink,
        onActive = if (light) Color.White else Color(0xFF111113),
    )
}
