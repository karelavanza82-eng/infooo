package com.hoisly.launcher.ui.home

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.exp
import kotlin.math.pow

/**
 * The three animations played when the Hoisly lock screen is unlocked. They were measured frame by frame
 * from the reference recording (30 fps, the three phones labelled 1, 2 and 3):
 *
 * 1. [BLOOM]  a white glow blooms from the fingerprint spot while the lock picture zooms and blurs; Home then
 *             appears blurred with its icons about 2.9x too big and zooms back to normal size (dock last).
 * 2. [FROST]  a frosted white layer wipes up from the bottom over the lock screen, then fades away slowly and
 *             reveals Home (icons stay at normal size, only the blur clears).
 * 3. [BLUR]   the lock picture zooms and blurs (its clock shrinks), then Home appears blurred and 1.22x zoomed
 *             and settles to normal size and focus.
 *
 * The animation has two halves because the lock screen and Home are two different Activities: the lock half
 * ([UnlockMotion.lockFx]) runs on the lock screen, the home half ([UnlockMotion.homeFx]) runs on Home right
 * after. The settings preview runs the very same functions, so preview and real unlock always match.
 */
enum class UnlockStyle(val key: String, val title: String, val hint: String) {
    BLOOM("BLOOM", "Bloom Zoom", "Cahaya putih mekar dari sidik jari, lalu ikon Home zoom masuk dari besar ke normal"),
    FROST("FROST", "Frost Veil", "Lapisan kaca putih naik dari bawah, lalu memudar pelan membuka Home"),
    BLUR("BLUR", "Blur Zoom", "Lockscreen zoom lalu buram, Home muncul buram dan zoom lalu menjadi fokus");

    companion object {
        fun from(key: String?): UnlockStyle = entries.firstOrNull { it.key == key } ?: BLOOM
    }
}

/** What the lock screen shows at one moment of its half of the animation. */
@Immutable
data class UnlockLockFx(
    val wallpaperScale: Float = 1f,
    val wallpaperBlurDp: Float = 0f,
    val contentScale: Float = 1f,
    val contentAlpha: Float = 1f,
    val glowAlpha: Float = 0f,
    /** Glow radius as a fraction of the screen width. */
    val glowRadius: Float = 0f,
    /** Top edge of the frosted wipe as a fraction of the screen height; 2 = nothing covered yet. */
    val frontY: Float = 2f,
    val veilAlpha: Float = 0f,
)

/** What Home shows at one moment of its half of the animation. */
@Immutable
data class UnlockHomeFx(
    val contentScale: Float = 1f,
    val contentAlpha: Float = 1f,
    val contentBlurDp: Float = 0f,
    val wallpaperScale: Float = 1f,
    /** Opacity of the blurred wallpaper laid over the sharp one. */
    val wallpaperBlurAlpha: Float = 0f,
    val glowAlpha: Float = 0f,
    val glowRadius: Float = 0f,
    val frontY: Float = -1f,
    val veilAlpha: Float = 0f,
)

object UnlockMotion {
    /** Reference timing is the recording; the default speed (30 %) plays it 1:1, 100 % plays it twice as fast. */
    fun speedFactor(percent: Int): Float = (1.3f - percent.coerceIn(0, 100) / 100f).coerceIn(0.5f, 1.5f)

    /** Milliseconds of the lock-screen half at factor 1. */
    fun lockMs(style: UnlockStyle): Int = when (style) {
        UnlockStyle.BLOOM -> 200
        UnlockStyle.FROST -> 130
        UnlockStyle.BLUR -> 220
    }

    /** Milliseconds of the Home half at factor 1. */
    fun homeMs(style: UnlockStyle): Int = when (style) {
        UnlockStyle.BLOOM -> 900
        UnlockStyle.FROST -> 700
        UnlockStyle.BLUR -> 480
    }

    private val EaseOut = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    private val EaseInOut = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

    /** Exponential settle: 1 - e^(-5x), normalised. Matches how the icons of animation 1 slow down. */
    private val Expo = Easing { x -> (1f - exp(-x * 5f)) / (1f - exp(-5f)) }

    private fun unit(x: Float): Float = x.coerceIn(0f, 1f)

    /** [progress] runs 0..1 over [lockMs]. */
    fun lockFx(style: UnlockStyle, progress: Float): UnlockLockFx {
        val p = unit(progress)
        return when (style) {
            UnlockStyle.BLOOM -> {
                val e = EaseOut.transform(p)
                UnlockLockFx(
                    wallpaperScale = 1f + 0.20f * e,
                    wallpaperBlurDp = 20f * e,
                    contentScale = 1f + 0.06f * e,
                    contentAlpha = 1f - unit(p / 0.7f),
                    glowAlpha = 0.95f * unit(p / 0.3f),
                    glowRadius = 0.06f + 0.40f * EaseOut.transform(unit(p / 0.65f)),
                )
            }
            UnlockStyle.FROST -> {
                val e = p.pow(1.1f)
                UnlockLockFx(
                    wallpaperBlurDp = 8f * e,
                    contentAlpha = 1f - 0.8f * e,
                    frontY = 1f - 1.2f * e,
                    veilAlpha = FROST_VEIL_ALPHA,
                )
            }
            UnlockStyle.BLUR -> {
                val e = EaseInOut.transform(p)
                UnlockLockFx(
                    wallpaperScale = 1f + 0.22f * e,
                    wallpaperBlurDp = 22f * e,
                    contentScale = 1f - 0.14f * e,
                    contentAlpha = 1f - 0.35f * e,
                )
            }
        }
    }

    /** [progress] runs 0..1 over [homeMs]. */
    fun homeFx(style: UnlockStyle, progress: Float): UnlockHomeFx {
        val p = unit(progress)
        return when (style) {
            UnlockStyle.BLOOM -> {
                val t = p * 0.9f // seconds at factor 1
                UnlockHomeFx(
                    contentScale = 2.9f - 1.9f * Expo.transform(unit(t / 0.85f)),
                    contentAlpha = unit(t / 0.08f),
                    contentBlurDp = 14f * (1f - Expo.transform(unit(t / 0.45f))),
                    wallpaperScale = 1.10f - 0.10f * EaseOut.transform(unit(t / 0.6f)),
                    wallpaperBlurAlpha = 1f - EaseOut.transform(unit(t / 0.55f)),
                    glowAlpha = 0.95f * (1f - unit(t / 0.25f)),
                    glowRadius = 0.46f + 0.12f * unit(t / 0.25f),
                )
            }
            UnlockStyle.FROST -> {
                val t = p * 0.7f
                UnlockHomeFx(
                    contentBlurDp = 10f * (1f - unit(t / 0.55f)),
                    wallpaperBlurAlpha = (1f - unit(t / 0.6f)).pow(1.2f),
                    veilAlpha = FROST_VEIL_ALPHA * (1f - p).pow(1.3f),
                )
            }
            UnlockStyle.BLUR -> {
                val e = EaseOut.transform(p)
                val scale = 1.22f - 0.22f * e
                UnlockHomeFx(
                    contentScale = scale,
                    contentBlurDp = 20f * (1f - e),
                    wallpaperScale = scale,
                    wallpaperBlurAlpha = 1f - e,
                )
            }
        }
    }

    private const val FROST_VEIL_ALPHA = 0.88f
    /** Radius of the blurred wallpaper copy shown while Home is un-blurring. */
    fun wallpaperBlurRadiusDp(style: UnlockStyle): Float = when (style) {
        UnlockStyle.BLOOM -> 24f
        UnlockStyle.FROST -> 14f
        UnlockStyle.BLUR -> 26f
    }
}

private val FrostColor = Color(0xFFEAF0EC)

/** Draws the glow (animation 1) and the frosted wipe / veil (animation 2) over the whole drawing area. */
fun DrawScope.drawUnlockOverlay(glowAlpha: Float, glowRadius: Float, frontY: Float, veilAlpha: Float) {
    if (veilAlpha > 0.001f) {
        val front = frontY * size.height
        if (front < size.height) {
            val top = front.coerceAtLeast(0f)
            drawRect(FrostColor.copy(alpha = veilAlpha), Offset(0f, top), Size(size.width, size.height - top))
            val soft = size.height * 0.18f
            if (front > 0f) {
                val from = (front - soft).coerceAtLeast(0f)
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(FrostColor.copy(alpha = 0f), FrostColor.copy(alpha = veilAlpha)),
                        startY = front - soft,
                        endY = front,
                    ),
                    topLeft = Offset(0f, from),
                    size = Size(size.width, front - from),
                )
            }
        }
    }
    if (glowAlpha > 0.001f && glowRadius > 0f) {
        val radius = glowRadius * size.width
        val center = Offset(size.width * 0.5f, size.height * 0.80f)
        drawCircle(
            brush = Brush.radialGradient(
                0f to Color.White.copy(alpha = glowAlpha),
                0.35f to Color.White.copy(alpha = glowAlpha * 0.85f),
                1f to Color.Transparent,
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
        )
    }
}
