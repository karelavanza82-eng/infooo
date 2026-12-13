package com.hoisly.launcher.controlcenter

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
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

    /**
     * Light or dark decision. The backdrop is first darkened by the user's dim scrim, then the
     * choice is made with a margin: above [LIGHT_ABOVE] the light card and black text are used.
     */
    fun isLight(backdropLuminance: Float, dim: Float): Boolean {
        val behindGlass = backdropLuminance * (1f - dim) + 0.04f * dim
        return behindGlass > LIGHT_ABOVE
    }

    const val LIGHT_ABOVE = 0.60f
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
