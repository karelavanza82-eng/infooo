package com.hoisly.launcher.lockscreen

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.clipPath
import com.hoisly.launcher.ui.glass.GlassMode
import com.hoisly.launcher.ui.glass.LocalGlassStyle
import com.hoisly.launcher.ui.glass.isLiquidGlassReady
import com.hoisly.launcher.ui.glass.resolveGlassMode
import com.hoisly.launcher.ui.glass.glass
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.hoisly.launcher.R
import kotlin.math.min

/** SF Pro Rounded Semibold — the date / label font of the "PRESET V11 iOS GLASS" KLCK preset. */
val LockRoundedFont = FontFamily(Font(R.font.hoisly_lock_date))

/**
 * The fixed big iOS-Glass clock: the preset's own tall, narrow "MyFontlarge" digits, filling the
 * given box (as large as fits, centred horizontally, hanging from the top).
 *
 * The digits are RAISED glass, like the iOS lock screen: a bevel lit from the top-left (bright inner
 * edge), shaded on the bottom-right, a thin specular rim and a soft cast shadow around them. The body
 * follows the global glass mode of Hoisly:
 *  - Frosted: the blurred wallpaper under the digits with a milky tint and a wide, soft bevel;
 *  - Liquid: clear glass (the sharp wallpaper, no blur, almost no tint) with a crisper bevel.
 *
 * The digits are drawn from their real outlines (Paint.getTextPath) so the ink — not the font's
 * line box — fills the box. [brightness] adjusts the tint and the strength of the bevel.
 */
@Composable
fun GlassClock(
    text: String,
    brightness: Float,
    modifier: Modifier = Modifier,
    fontRes: Int = R.font.hoisly_lock_clock,
    tint: Color = Color.White,
    aod: Boolean = false,
    /** -1 = thinnest .. 0 = the font as it is .. 1 = boldest. Same typeface, only the outline is grown / eroded. */
    weight: Float = 0f,
    /** True: the digits fill the box exactly (width and height stretched independently) instead of keeping the font's proportions. */
    stretch: Boolean = false,
) {
    val typeface = rememberClockTypeface(fontRes)
    val outline = remember(text, typeface, weight) { clockOutline(typeface, text, weight) }
    val b = brightness.coerceIn(0f, 1f)
    // The same decision the rest of Hoisly uses: Liquid only when asked for AND supported, else Frosted.
    val style = LocalGlassStyle.current
    val liquid = resolveGlassMode(style.mode, Build.VERSION.SDK_INT, isLiquidGlassReady()) == GlassMode.Liquid
    // The glass renderer's rim/lens belongs to the BOX around the digits. Where the ink touches the box it would
    // show up as a hard line on the numerals, so inside the clock the rim and refraction are switched off;
    // the bevel below is drawn along the real digit outline instead.
    CompositionLocalProvider(LocalGlassStyle provides style.copy(edge = false, refraction = 0f)) {
        Spacer(
            modifier
                .drawWithCache {
                    val bounds = outline.second
                    if (bounds.width() <= 0f || bounds.height() <= 0f || size.width <= 0f || size.height <= 0f) {
                        return@drawWithCache onDrawWithContent { drawContent() }
                    }
                    val scaleX: Float
                    val scaleY: Float
                    if (stretch) {
                        scaleX = size.width / bounds.width()
                        scaleY = size.height / bounds.height()
                    } else {
                        val uniform = min(size.width / bounds.width(), size.height / bounds.height())
                        scaleX = uniform
                        scaleY = uniform
                    }
                    val dx = if (stretch) -bounds.left * scaleX else (size.width - bounds.width() * scaleX) / 2f - bounds.left * scaleX
                    val dy = -bounds.top * scaleY
                    val glyph = Path(outline.first).apply {
                        transform(Matrix().apply { setScale(scaleX, scaleY); postTranslate(dx, dy) })
                    }
                    val clip = glyph.asComposePath()
                    val pad = 18.dp.toPx().toInt()
                    // Rendered once per size / mode / brightness, so each frame is one clipped glass draw + one bitmap.
                    val relief = bevelOverlay(
                        glyph, size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1),
                        pad, 2.2.dp.toPx(), liquid, b,
                    ).asImageBitmap()
                    onDrawWithContent {
                        // AOD uses a solid white digit fill; the original relief bitmap remains on top,
                        // preserving the clock typeface's crisp raised outline without sampling wallpaper.
                        if (aod) {
                            clipPath(clip) { drawRect(Color.White) }
                        } else {
                            clipPath(clip) { this@onDrawWithContent.drawContent() }
                        }
                        drawImage(relief, topLeft = Offset(-pad.toFloat(), -pad.toFloat()))
                    }
                }
                // The numerals themselves are the glass: no rectangular plate is drawn around them.
                .then(
                    if (aod) Modifier
                    else Modifier.glass(
                        RoundedCornerShape(1.dp),
                        tint = tint.copy(alpha = if (liquid) lerp(0.20f, 0.46f, b) else lerp(0.24f, 0.50f, b)),
                    ),
                ),
        )
    }
}

// Android system typeface aliases used by the Lock Screen clock picker. These affect only the lock-screen clock.
internal const val LOCK_FONT_SAMSUNG = -7101 // clean One UI-inspired sans (system sans)
internal const val LOCK_FONT_CONDENSED = -7102
internal const val LOCK_FONT_ROUNDED = -7103
internal const val LOCK_FONT_LIGHT = -7104
internal const val LOCK_FONT_HEAVY = -7105

internal fun lockClockFontRes(id: String): Int = when (id) {
    "sf" -> R.font.lock_sf_ui
    "rothe" -> R.font.lock_rothefight
    "disclaimer" -> R.font.lock_disclaimer
    "hy" -> R.font.lock_hywenhei
    "samsung" -> LOCK_FONT_SAMSUNG
    "condensed" -> LOCK_FONT_CONDENSED
    "rounded" -> LOCK_FONT_ROUNDED
    "light" -> LOCK_FONT_LIGHT
    "heavy" -> LOCK_FONT_HEAVY
    else -> R.font.hoisly_lock_clock
}

@Composable
private fun rememberClockTypeface(fontRes: Int): android.graphics.Typeface {
    val context = LocalContext.current
    return remember(fontRes) {
        when (fontRes) {
            LOCK_FONT_SAMSUNG -> android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
            LOCK_FONT_CONDENSED -> android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.NORMAL)
            LOCK_FONT_ROUNDED -> android.graphics.Typeface.create("sans-serif-rounded", android.graphics.Typeface.NORMAL)
            LOCK_FONT_LIGHT -> android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL)
            LOCK_FONT_HEAVY -> android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.NORMAL)
            else -> runCatching { ResourcesCompat.getFont(context, fontRes) }.getOrNull()
                ?: android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
        }
    }
}

/**
 * Outline of [text] in [typeface] at 1000 px, with its ink bounds. [weight] only changes the thickness of the strokes:
 * above 0 the outline is grown by a stroked copy of itself (union), below 0 it is eroded (difference), so the SAME
 * font is used and nothing but the boldness changes.
 */
internal fun clockOutline(typeface: android.graphics.Typeface, text: String, weight: Float): Pair<Path, RectF> {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = typeface
        textSize = 1000f
    }
    val path = Path()
    paint.getTextPath(text, 0, text.length, 0f, 0f, path)
    val w = weight.coerceIn(-1f, 1f)
    if (kotlin.math.abs(w) > 0.01f) {
        val half = if (w > 0f) w * CLOCK_BOLD_HALF_STROKE else -w * CLOCK_THIN_HALF_STROKE
        val stroker = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = half * 2f
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        val ring = Path()
        stroker.getFillPath(path, ring)
        path.op(ring, if (w > 0f) Path.Op.UNION else Path.Op.DIFFERENCE)
    }
    val bounds = RectF()
    @Suppress("DEPRECATION")
    path.computeBounds(bounds, true)
    return path to bounds
}

/** Half stroke (px at 1000 px text size) added / removed at full weight. The digit stems are about 22 px thick. */
private const val CLOCK_BOLD_HALF_STROKE = 13f
private const val CLOCK_THIN_HALF_STROKE = 8f

/** Width and height (px at 1000 px text size) of the ink of [text]; the lock screen sizes the clock box from it. */
@Composable
fun rememberClockInk(text: String, fontRes: Int, weight: Float): Pair<Float, Float> {
    val typeface = rememberClockTypeface(fontRes)
    return remember(text, typeface, weight) {
        val bounds = clockOutline(typeface, text, weight).second
        bounds.width() to bounds.height()
    }
}

/**
 * The relief of the digits as one transparent bitmap ([pad] px larger than the box on every side, so the
 * cast shadow is not cut). It is deliberately CRISP, like the clock of the iOS lock screen: a tight shadow and
 * a dark hairline just outside the digits, then — clipped to the digits — a top-lit sheen, a thin sharp bevel
 * (light on the top-left inner edge, shade on the bottom-right) and a clean specular rim. Nothing is blurred
 * more than a pixel or two, so the numerals read as hard-edged glass and not as soft "bubble" lettering.
 * Drawn with android.graphics so the blur filters run once instead of every frame.
 */
private fun bevelOverlay(glyph: Path, w: Int, h: Int, pad: Int, bw: Float, liquid: Boolean, b: Float): Bitmap {
    val bmp = Bitmap.createBitmap(w + 2 * pad, h + 2 * pad, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.translate(pad.toFloat(), pad.toFloat())
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    fun argb(a: Float, v: Int = 255) = android.graphics.Color.argb((a.coerceIn(0f, 1f) * 255).toInt(), v, v, v)
    val bevel = if (liquid) bw else bw * 1.1f
    val depth = lerp(0.85f, 1f, b)

    // 1) Tight cast shadow around the digits only (clipped OUT of the glyph, so the glass is not darkened).
    c.save()
    c.clipOutPath(glyph)
    p.style = Paint.Style.FILL
    p.maskFilter = BlurMaskFilter(bevel * 0.9f, BlurMaskFilter.Blur.NORMAL)
    p.color = argb(if (liquid) 0.22f else 0.30f, 0)
    c.translate(bevel * 0.15f, bevel * 0.45f)
    c.drawPath(glyph, p)
    c.restore()
    p.maskFilter = null

    c.save()
    c.clipPath(glyph)
    // 2) Top-lit sheen over the whole digit, so it has a body of its own on any wallpaper.
    p.style = Paint.Style.FILL
    p.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), argb((if (liquid) 0.16f else 0.20f) * depth), argb(0.02f), Shader.TileMode.CLAMP)
    c.drawPath(glyph, p)
    p.shader = null
    // 3) Bevel: the part of the digit that its copy shifted down-right does not cover is the lit top-left
    //    edge; shifted up-left, the shaded bottom-right edge. Only a pixel of blur, so the edge stays sharp.
    val d = bevel * 0.9f
    val lit = Path().apply { op(glyph, Path(glyph).apply { offset(d, d) }, Path.Op.DIFFERENCE) }
    val shade = Path().apply { op(glyph, Path(glyph).apply { offset(-d, -d) }, Path.Op.DIFFERENCE) }
    p.maskFilter = BlurMaskFilter(bevel * 0.18f, BlurMaskFilter.Blur.NORMAL)
    p.color = argb(0.95f * depth)
    c.drawPath(lit, p)
    p.color = argb(if (liquid) 0.55f else 0.60f, 0)
    c.drawPath(shade, p)
    p.maskFilter = null
    c.restore()
    return bmp
}


/** Derive a wallpaper-aware clock ink: use a harmonious hue from the wallpaper and
 * choose a dark/light luminance opposite to the sampled background for legibility. */
fun adaptiveLockClockTint(wallpaper: ImageBitmap?): Color {
    if (wallpaper == null || wallpaper.width <= 0 || wallpaper.height <= 0) return Color.White
    return runCatching {
        val pixels = wallpaper.toPixelMap()
        var red = 0.0; var green = 0.0; var blue = 0.0; var count = 0
        val stepX = (wallpaper.width / 24).coerceAtLeast(1)
        val stepY = (wallpaper.height / 32).coerceAtLeast(1)
        for (y in stepY until wallpaper.height step stepY) {
            for (x in stepX until wallpaper.width step stepX) {
                val c = pixels[x, y]
                red += c.red; green += c.green; blue += c.blue; count++
            }
        }
        val r = (red / count).toFloat(); val g = (green / count).toFloat(); val b = (blue / count).toFloat()
        val luminance = .2126f * r + .7152f * g + .0722f * b
        val hsv = FloatArray(3)
        android.graphics.Color.RGBToHSV((r * 255).toInt(), (g * 255).toInt(), (b * 255).toInt(), hsv)
        hsv[1] = hsv[1].coerceIn(.28f, .58f)
        hsv[2] = if (luminance > .52f) .24f else .94f
        Color(android.graphics.Color.HSVToColor(hsv))
    }.getOrDefault(Color.White)
}

fun lockClockTint(id: String): Color = when (id) {
    // The default iOS raised-glass finish: neutral silver-grey, not pure white.
    "white" -> Color(0xFFC4C5C8)
    "black" -> Color(0xFF08090B)
    "ice" -> Color(0xFFFFD85F)
    "mint" -> Color(0xFFE86FB7)
    "blue" -> Color(0xFF9FCBFF)
    "violet" -> Color(0xFFE991B9)
    "amber" -> Color(0xFFF4B9A5)
    "pink" -> Color(0xFFFFA8C8)
    "rose" -> Color(0xFFE98AC5)
    "rainbow" -> Color(0xFFB5A4FF)
    else -> Color.White
}

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

/** "Senin, 2 Nov" above the clock, SF Pro Rounded, white at 74 % like the preset. */
@Composable
fun LockDate(text: String, modifier: Modifier = Modifier, fontRes: Int = R.font.hoisly_lock_date) {
    val selectedFont = remember(fontRes) { FontFamily(Font(fontRes)) }
    Text(
        text,
        modifier = modifier,
        color = Color.White.copy(alpha = 0.74f),
        style = TextStyle(fontFamily = selectedFont, fontSize = 20.sp, textAlign = TextAlign.Center),
        maxLines = 1,
    )
}
