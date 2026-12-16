package com.hoisly.launcher.lockscreen

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RuntimeShader
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.IntSize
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.isSpecified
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
    /** true = polished silver body; false = see-through frosted glass like the "Liquid Fake" preset. */
    silver: Boolean = true,
    /** true = Prismal liquid glass (AGSL lens refraction at the digit edges, API 33+). Falls back to the old silver/glass body below API 33. */
    prismal: Boolean = true,
    /** true = the KLCK preset look (iOS 26 beta2 by Alan): pastel gradient colour + blur + a bright edge highlight. Only the lock-screen big clock sets this. */
    klck: Boolean = false,
) {
    val prismalOn = prismal && !aod && !klck && Build.VERSION.SDK_INT >= 33
    val glassLayer = rememberGraphicsLayer()
    val typeface = rememberClockTypeface(fontRes)
    val outline = remember(text, typeface, weight) { clockOutline(typeface, text, weight) }
    val b = brightness.coerceIn(0f, 1f)
    // The same decision the rest of Hoisly uses: Liquid only when asked for AND supported, else Frosted.
    val globalStyle = LocalGlassStyle.current
    // The lock-screen clock has its own always-Liquid material; it must not follow the
    // Home/Control Center Frosted-vs-Liquid selector. The shared Glassmio-style relief
    // renderer below supplies the crisp raised silver bevel seen in the reference.
    val style = globalStyle.copy(mode = GlassMode.Liquid, edge = false, refraction = 0f)
    val liquid = resolveGlassMode(GlassMode.Liquid, Build.VERSION.SDK_INT, isLiquidGlassReady()) == GlassMode.Liquid
    // Plain white = the default look: polished SILVER. Any other tint is a colour the user picked: it dominates
    // the body, the silver stays faintly visible underneath, and the relief (blur, bevel, shadow) is untouched.
    val custom = tint.takeIf { it.isSpecified && it != Color.White }
    val cache = remember { ClockReliefCache() }
    val silverLook = silver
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
                    val pad = 18.dp.toPx().toInt()
                    val w = size.width.toInt().coerceAtLeast(1)
                    val h = size.height.toInt().coerceAtLeast(1)
                    val bevelWidth = 2.2.dp.toPx()
                    // The glyph path and the relief bitmap do not depend on the colour, so dragging a colour slider
                    // (which redraws this every frame) only repaints the cheap fill below and never rebuilds them.
                    val key = ReliefKey(outline.first, w, h, scaleX, scaleY, dx, dy, liquid, b, aod, prismalOn, klck)
                    if (cache.key != key) {
                        val glyph = Path(outline.first).apply {
                            transform(Matrix().apply { setScale(scaleX, scaleY); postTranslate(dx, dy) })
                        }
                        cache.clip = glyph.asComposePath()
                        cache.relief = (if (klck && !aod) klckEdgeOverlay(glyph, w, h, pad, 1.7.dp.toPx()) else bevelOverlay(glyph, w, h, pad, bevelWidth, liquid, b)).asImageBitmap()
                        cache.blur = if (klck && !aod && Build.VERSION.SDK_INT >= 31) {
                            runCatching { android.graphics.RenderEffect.createBlurEffect(KLCK_BLUR_DP.dp.toPx(), KLCK_BLUR_DP.dp.toPx(), Shader.TileMode.CLAMP) }.getOrNull()
                        } else null
                        cache.effect = if (prismalOn) {
                            runCatching {
                                prismalGlyphEffect(
                                    lensMask(glyph, w, h, 6.dp.toPx()),
                                    amount = 11.dp.toPx(), dispersion = 0.14f, saturation = 1.45f,
                                )
                            }.getOrNull()
                        } else null
                        cache.key = key
                    }
                    val clip = cache.clip!!
                    val relief = cache.relief!!
                    val silverBrush = Brush.verticalGradient(
                        0f to SilverTop, 0.5f to SilverMid, 1f to SilverBottom,
                        startY = 0f, endY = size.height,
                    )
                    val silverAlpha = lerp(0.74f, 0.86f, b)
                    onDrawWithContent {
                        // AOD uses a solid white digit fill; the original relief bitmap remains on top,
                        // preserving the clock typeface's crisp raised outline without sampling wallpaper.
                        val effect = cache.effect
                        if (aod) {
                            clipPath(clip) { drawRect(Color.White) }
                        } else if (klck) {
                            // KLCK preset look: blurred wallpaper inside the digits, a soft pastel top-to-bottom colour
                            // (the preset's clr palette, or the picked colour) and the bright edge highlight on top.
                            clipPath(clip) {
                                val blurFx = cache.blur
                                if (blurFx != null) {
                                    glassLayer.renderEffect = blurFx.asComposeRenderEffect()
                                    glassLayer.record(this@onDrawWithContent, layoutDirection, IntSize(w, h)) {
                                        this@onDrawWithContent.drawContent()
                                    }
                                    drawLayer(glassLayer)
                                } else {
                                    this@onDrawWithContent.drawContent()
                                }
                                val top = custom ?: KlckTop
                                val mid = custom?.let { lerpColor(it, Color.White, 0.18f) } ?: KlckMid
                                val bottom = custom?.let { lerpColor(it, Color.White, 0.38f) } ?: KlckBottom
                                drawRect(
                                    Brush.verticalGradient(0f to top, 0.5f to mid, 1f to bottom, startY = 0f, endY = size.height),
                                    alpha = lerp(0.62f, 0.82f, b),
                                )
                            }
                        } else if (prismalOn && effect != null) {
                            // Prismal liquid glass: the sharp wallpaper seen through the digits is bent at the edges by the
                            // AGSL lens (arc-lift refraction + slight dispersion) and given Prismal's vibrancy; a faint veil
                            // and the picked colour (if any) sit on top. The raised bevel/specular below is unchanged.
                            clipPath(clip) {
                                glassLayer.renderEffect = effect.asComposeRenderEffect()
                                glassLayer.record(this@onDrawWithContent, layoutDirection, IntSize(w, h)) {
                                    this@onDrawWithContent.drawContent()
                                }
                                drawLayer(glassLayer)
                                drawRect(Color.White, alpha = lerp(0.07f, 0.16f, b))
                                if (custom != null) drawRect(custom.copy(alpha = CUSTOM_INK_ALPHA))
                            }
                        } else {
                            clipPath(clip) {
                                this@onDrawWithContent.drawContent()
                                // Silver: almost opaque polished silver. Glass: only a faint white veil, the wallpaper shows through.
                                if (silverLook) drawRect(silverBrush, alpha = silverAlpha) else drawRect(Color.White, alpha = 0.10f)
                                // ... and a picked colour on top of it: it dominates, the silver only shows through faintly.
                                if (custom != null) drawRect(custom.copy(alpha = CUSTOM_INK_ALPHA))
                            }
                        }
                        drawImage(relief, topLeft = Offset(-pad.toFloat(), -pad.toFloat()))
                    }
                }
                // The numerals themselves are the glass: no rectangular plate is drawn around them. Only a thin
                // silver tint here (the colour is painted above, so it never depends on the glass renderer).
                .then(
                    if (aod) Modifier
                    else Modifier.glass(RoundedCornerShape(1.dp), tint = if (prismalOn || klck) Color.White.copy(alpha = 0.06f) else if (silver) SilverMid.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.24f)),
                ),
        )
    }
}

// KLCK preset palette (clr5 B4CFFF / clr4 A4EAFE of "iOS 26 beta2 by Alan"), deepened a little at the top like the reference photo.
private val KlckTop = Color(0xFF7FA8FF)
private val KlckMid = Color(0xFF9CC6FF)
private val KlckBottom = Color(0xFFA4EAFE)
private const val KLCK_BLUR_DP = 4f

private fun lerpColor(a: Color, b: Color, t: Float) = Color(
    red = lerp(a.red, b.red, t), green = lerp(a.green, b.green, t), blue = lerp(a.blue, b.blue, t), alpha = a.alpha,
)

/**
 * The edge highlight of the KLCK clock, on the real digit outline only: a bright rim (strongest top-left, softer bottom-right),
 * a soft inner glow just inside the edge and a very faint hairline outside. No dark bevel and no cast shadow.
 */
private fun klckEdgeOverlay(glyph: Path, w: Int, h: Int, pad: Int, bw: Float): Bitmap {
    val bmp = Bitmap.createBitmap(w + 2 * pad, h + 2 * pad, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.translate(pad.toFloat(), pad.toFloat())
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    fun argb(a: Float) = android.graphics.Color.argb((a.coerceIn(0f, 1f) * 255).toInt(), 255, 255, 255)
    // faint outer hairline
    c.save(); c.clipOutPath(glyph)
    p.style = Paint.Style.STROKE; p.strokeWidth = bw * 0.9f; p.color = argb(0.60f)
    c.drawPath(glyph, p)
    c.restore()
    c.save(); c.clipPath(glyph)
    // soft inner glow along the edge
    p.style = Paint.Style.STROKE; p.strokeWidth = bw * 3.5f
    p.maskFilter = BlurMaskFilter(bw * 2.2f, BlurMaskFilter.Blur.NORMAL)
    p.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), argb(0.60f), argb(0.22f), Shader.TileMode.CLAMP)
    c.drawPath(glyph, p)
    p.maskFilter = null
    // crisp rim
    p.strokeWidth = bw * 2.6f
    p.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), argb(1f), argb(0.85f), Shader.TileMode.CLAMP)
    c.drawPath(glyph, p)
    p.shader = null
    c.restore()
    return bmp
}

private val SilverTop = Color(0xFFF3F4F6)
private val SilverMid = Color(0xFFCDCFD4)
private val SilverBottom = Color(0xFF9EA1A8)

/** How strongly a picked colour covers the silver body (the rest of the silver stays faintly visible). */
private const val CUSTOM_INK_ALPHA = 0.68f

private data class ReliefKey(
    val outline: Path, val w: Int, val h: Int, val sx: Float, val sy: Float, val dx: Float, val dy: Float,
    val liquid: Boolean, val b: Float, val aod: Boolean, val prismal: Boolean = false, val klck: Boolean = false,
)

private class ClockReliefCache {
    var key: ReliefKey? = null
    var clip: androidx.compose.ui.graphics.Path? = null
    var relief: ImageBitmap? = null
    var effect: android.graphics.RenderEffect? = null
    var blur: android.graphics.RenderEffect? = null
}

/** Soft white copy of the digits: ~0.5 on the outline, 1 deep inside. The lens shader reads its gradient as the edge normal. */
private fun lensMask(glyph: Path, w: Int, h: Int, blur: Float): Bitmap {
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.FILL
        maskFilter = BlurMaskFilter(blur.coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
    }
    Canvas(bmp).drawPath(glyph, p)
    return bmp
}

/** Prismal's rect_refraction_dispersion recipe, re-targeted from a rounded-rect SDF to the digit outline. */
private const val PRISMAL_GLYPH_AGSL = """
uniform shader content;
uniform shader mask;
uniform float amount;
uniform float dispersion;

half4 main(float2 coord) {
    float m = mask.eval(coord).a;
    float e = 1.5;
    float gx = mask.eval(coord + float2(e, 0.0)).a - mask.eval(coord - float2(e, 0.0)).a;
    float gy = mask.eval(coord + float2(0.0, e)).a - mask.eval(coord - float2(0.0, e)).a;
    float2 g = float2(gx, gy);
    float glen = length(g);
    if (glen < 0.0005) { return content.eval(coord); }
    float2 outward = -g / glen;
    float x = clamp(1.0 - smoothstep(0.50, 0.98, m), 0.0, 1.0);
    float d = amount * (1.0 - sqrt(max(1.0 - x * x, 0.0)));
    float2 base = d * outward;
    half4 r = content.eval(coord + base * (1.0 + dispersion));
    half4 gc = content.eval(coord + base);
    half4 b = content.eval(coord + base * (1.0 - dispersion));
    return half4(r.r, gc.g, b.b, gc.a);
}
"""

@androidx.annotation.RequiresApi(33)
private fun prismalGlyphEffect(mask: Bitmap, amount: Float, dispersion: Float, saturation: Float): android.graphics.RenderEffect {
    val shader = RuntimeShader(PRISMAL_GLYPH_AGSL)
    shader.setInputShader("mask", BitmapShader(mask, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP))
    shader.setFloatUniform("amount", amount)
    shader.setFloatUniform("dispersion", dispersion)
    val lens = android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content")
    val vibrancy = android.graphics.RenderEffect.createColorFilterEffect(
        ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(saturation) }),
    )
    return android.graphics.RenderEffect.createChainEffect(vibrancy, lens)
}

@Composable
private fun rememberClockTypeface(fontRes: Int): android.graphics.Typeface {
    val context = LocalContext.current
    return remember(fontRes) {
        runCatching { ResourcesCompat.getFont(context, fontRes) }.getOrNull()
            ?: android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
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
    p.maskFilter = BlurMaskFilter(bevel * 0.55f, BlurMaskFilter.Blur.NORMAL)
    p.color = argb(if (liquid) 0.20f else 0.24f, 0)
    c.translate(bevel * 0.10f, bevel * 0.35f)
    c.drawPath(glyph, p)
    c.restore()
    p.maskFilter = null

    c.save()
    c.clipPath(glyph)
    // 2) Top-lit sheen over the whole digit, so it has a body of its own on any wallpaper.
    p.style = Paint.Style.FILL
    p.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), argb((if (liquid) 0.10f else 0.12f) * depth), argb(0.0f), Shader.TileMode.CLAMP)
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
    p.color = argb(if (liquid) 0.38f else 0.42f, 0)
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
fun LockDate(text: String, modifier: Modifier = Modifier, fontRes: Int = R.font.hoisly_lock_date, lockColor: Boolean = true) {
    val selectedFont = remember(fontRes) { FontFamily(Font(fontRes)) }
    // The colour picked in the lock-screen edit mode (shared by the lock screen and the Notification Center).
    val picked = if (lockColor) com.hoisly.launcher.ui.widgets.WidgetColors.text(com.hoisly.launcher.ui.widgets.LOCK_DATE_COLOR_ID) else null
    Text(
        text,
        modifier = modifier,
        color = picked ?: Color.White.copy(alpha = 0.74f),
        style = TextStyle(fontFamily = selectedFont, fontSize = 20.sp, textAlign = TextAlign.Center),
        maxLines = 1,
    )
}
