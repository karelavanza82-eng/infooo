package org.iosclone.keyboard.theme

import android.content.Context

/**
 * Hoisly's global glass settings (the launcher's "settings" preferences, same app / same process as the keyboard).
 * The keyboard follows them live: Liquid glass on => see-through glass panel, and the blur strength is the global one.
 * The blur itself is the system's window blur, so what is behind the keyboard is blurred in real time.
 */
object GlobalGlass {
    const val PREFS = "settings"
    private const val KEY_MODE = "glass_mode"
    private const val KEY_BLUR = "glass_blur_strength_v1"
    private const val DEFAULT_BLUR = 0.65f

    /** Keyboard-side switch: on (default) = follow Hoisly's global glass + blur, off = the keyboard's own appearance settings. */
    const val KEY_FOLLOW = "follow_global_glass"

    fun blurStrength(ctx: Context): Float =
        runCatching { ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getFloat(KEY_BLUR, DEFAULT_BLUR) }
            .getOrDefault(DEFAULT_BLUR).coerceIn(0f, 1f)

    /** Any stored mode (Liquid or Frosted) is a glass look; the keyboard is glass in both, never a solid panel. */
    fun glassOn(ctx: Context): Boolean = true

    /** Window blur radius in px for the current global strength (12dp .. 52dp). */
    fun blurRadiusPx(ctx: Context): Int {
        val d = ctx.resources.displayMetrics.density
        return ((12f + 40f * blurStrength(ctx)) * d).toInt()
    }
}
