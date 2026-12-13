package com.hoisly.launcher.controlcenter

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.hoisly.launcher.ui.glass.GlassSource
import com.hoisly.launcher.ui.glass.WallpaperBlur
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** True while the shade sits over a bright backdrop: notification text turns dark, cards turn light. */
val LocalShadeLight = staticCompositionLocalOf { false }

/**
 * State shared by the Control Center service and panel for the backdrop behind the shade.
 *
 * The background blur is the SYSTEM's real-time window blur (FLAG_BLUR_BEHIND on the shade window, radius driven by the
 * Control Center blur slider, see ShadeService.applyBlur). The compositor blurs whatever is really behind the shade,
 * every frame: an app, a video, Home. No screenshots, no accessibility capture, no wallpaper picture is ever drawn in
 * its place, so it can neither lag nor collide with the screen behind.
 */
object ShadeBackdrop {
    /**
     * Tone of the text on the shade. Like iOS, the Control Center stays on the "dark material" tone (white text); the
     * user's "Gelapkan latar" dim keeps it readable over bright apps. Nothing is measured from the screen.
     */
    private val mutable = MutableStateFlow(0.15f)
    val luminance: StateFlow<Float> = mutable

    /** True while the shade asks the system for window blur (blur on, strength above 0, phone allows it). */
    val windowBlur = MutableStateFlow(false)

    /** Diagnostics shown in Control Center settings: whether the phone allows window blur right now. */
    val crossBlurAllowed = MutableStateFlow(false)
    val status = MutableStateFlow("blur real-time dari sistem (tanpa screenshot)")

    // ---- Wallpaper bait (only over Home, only when the phone does not blur windows) ------------------------------------
    // Over Home the wallpaper IS what is behind the shade, so showing it blurred is honest and in sync. Over an app it is
    // never drawn. When the system window blur works it is not drawn either: the real blur does the job.

    /** True while the blurred wallpaper stands in for the backdrop (Home in front, window blur unavailable). */
    val wallpaperFallback = MutableStateFlow(false)
    private val mutableWallpaperBackdrop = MutableStateFlow<ImageBitmap?>(null)
    /** The wallpaper, blurred with the Control Center blur slider. */
    val wallpaperBackdrop: StateFlow<ImageBitmap?> = mutableWallpaperBackdrop
    private val mutableWallpaperGlass = MutableStateFlow<GlassSource?>(null)
    /** Glass source made from the wallpaper, so tiles stay frosted on phones without window blur. */
    val wallpaperGlass: StateFlow<GlassSource?> = mutableWallpaperGlass

    @Volatile private var wallSmall: Bitmap? = null
    @Volatile private var blurStrength = 0.72f
    private var wallId = -2
    private val worker by lazy { Executors.newSingleThreadExecutor() }

    private fun blurRadiusPx(): Int {
        val density = android.content.res.Resources.getSystem().displayMetrics.density
        return (MAX_BLUR_DP * blurStrength * density / DOWNSCALE).toInt().coerceIn(1, 60)
    }

    /** Loads a small copy of the wallpaper once per wallpaper (off the main thread) and blurs it. Changing the wallpaper is picked up here. */
    suspend fun prepareWallpaper(ctx: Context) {
        val id = runCatching { WallpaperBlur.wallpaperId(ctx) }.getOrDefault(-1)
        if (wallSmall != null && id == wallId) return
        val img = try { WallpaperBlur.loadPreview(ctx) } catch (_: Throwable) { null } ?: return
        val soft = runCatching { img.asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false) }.getOrNull() ?: return
        val dm = android.content.res.Resources.getSystem().displayMetrics
        val small = runCatching {
            Bitmap.createScaledBitmap(soft, (dm.widthPixels / DOWNSCALE).coerceAtLeast(1), (dm.heightPixels / DOWNSCALE).coerceAtLeast(1), true)
        }.getOrNull() ?: return
        wallId = id
        wallSmall = small
        mutableWallpaperGlass.value = runCatching { WallpaperBlur.fromScreenshot(soft, deepFrost = true) }.getOrNull()
        mutableWallpaperBackdrop.value = runCatching { WallpaperBlur.blurCopy(small, blurRadiusPx()).asImageBitmap() }.getOrNull()
        if (small !== soft) soft.recycle()
    }

    /** Blur slider moved: redo the blur of the wallpaper copy (off the main thread). */
    fun setBlurStrength(value: Float) {
        val v = value.coerceIn(0f, 1f)
        if (kotlin.math.abs(v - blurStrength) < 0.005f) return
        blurStrength = v
        val small = wallSmall ?: return
        worker.execute { runCatching { WallpaperBlur.blurCopy(small, blurRadiusPx()).asImageBitmap() }.getOrNull()?.let { mutableWallpaperBackdrop.value = it } }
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
    private const val DOWNSCALE = 4
    private const val MAX_BLUR_DP = 72f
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
