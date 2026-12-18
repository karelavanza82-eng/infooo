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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.BlendMode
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
    val prismalOn = (prismal || klck) && !aod && Build.VERSION.SDK_INT >= 33
    val glassLayer = rememberGraphicsLayer()
    val typeface = rememberClockTypeface(fontRes)
    // The default lock-screen font is replaced by the newest clock (own glyph paths + silver glass relief);
    // the other fonts the user can pick keep their own digits.
    val newClock = fontRes == R.font.hoisly_lock_clock
    // Digit shapes: the old font digits (hoisly_lock_clock.otf) or the new own glyph paths. The new glass style stays either way.
    val ownGlyphs = newClock && CLOCK_OWN_GLYPHS
    // The Hoisly clock font is a traced bitmap (coarse outline points), so its diagonals / curves are stair-stepped.
    // The outline is smoothed (no outline is added, the shape just gets clean edges); other fonts are untouched.
    val outline = remember(text, typeface, weight, ownGlyphs, newClock) { clockOutline(typeface, text, weight, ownGlyphs, smooth = newClock) }
    // "Kaca" look of the lock clock: clear blurred glass like the iOS 26 reference, no rim / outline.
    val glassLook = klck && newClock && !silver && !aod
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
    CompositionLocalProvider(LocalGlassStyle provides style.copy(edge = false, refraction = 0f, blurStrength = if (klck) KLCK_BLUR else style.blurStrength)) {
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
                    val key = ReliefKey(outline.first, w, h, scaleX, scaleY, dx, dy, liquid, b, aod, prismalOn, klck, newClock, glassLook)
                    if (cache.key != key) {
                        val glyph = Path(outline.first).apply {
                            transform(Matrix().apply { setScale(scaleX, scaleY); postTranslate(dx, dy) })
                        }
                        cache.clip = glyph.asComposePath()
                        // Everything outside the digits: a big rectangle with the digits cut out (even-odd fill).
                        cache.inverse = androidx.compose.ui.graphics.Path().apply {
                            fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
                            addRect(androidx.compose.ui.geometry.Rect(-pad.toFloat(), -pad.toFloat(), size.width + pad, size.height + pad))
                            addPath(cache.clip!!)
                        }
                        cache.relief = (when {
                            klck && !aod && newClock -> {
                                // The relief (rim, shadow, glints) is sized in the new glyphs' design units (digit height 637).
                                // The font digits are shorter (~450), so rescale to keep the glass look exactly the same.
                                val unit = if (ownGlyphs) 1f else bounds.height() / CLOCK_DESIGN_HEIGHT
                                if (glassLook) ClockGlassRelief.renderGlass(glyph, w, h, pad, (scaleX + scaleY) / 2f * unit)
                                else ClockGlassRelief.render(glyph, w, h, pad, (scaleX + scaleY) / 2f * unit)
                            }
                            klck && !aod -> klckEdgeOverlay(glyph, w, h, pad, 1.4.dp.toPx())
                            else -> bevelOverlay(glyph, w, h, pad, bevelWidth, liquid, b)
                        }).asImageBitmap()
                        cache.effect = if (prismalOn) {
                            runCatching {
                                prismalGlyphEffect(
                                    lensMask(glyph, w, h, 6.dp.toPx()),
                                    amount = (if (glassLook) 14 else if (klck) 18 else 11).dp.toPx(),
                                    dispersion = if (glassLook) 0.05f else 0.14f,
                                    saturation = if (glassLook) 1.08f else if (klck) 1.15f else 1.45f,
                                    blur = if (glassLook) GLASS_BLUR_DP.dp.toPx() else 0f,
                                )
                            }.getOrNull()
                        } else null
                        cache.key = key
                    }
                    val clip = cache.clip!!
                    val inverse = cache.inverse!!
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
                            drawPath(clip, Color.White)
                        } else if (klck) {
                            // Clear HD glass: nothing is blurred or resampled. The wallpaper behind stays at full
                            // resolution; the digits are a thin see-through fill on an anti-aliased path (no clipPath,
                            // which would leave jagged edges) plus the edge reflections from the relief bitmap.
                            val strength = lerp(0.85f, 1.15f, b)
                            // Clear glass: the wallpaper shows through, the edges carry the shape.
                            val top = if (silver) 0.20f else 0.12f
                            val mid = if (silver) 0.09f else 0.05f
                            val low = if (silver) 0.14f else 0.08f
                            val ink = custom ?: Color.White
                            // Lens: the unblurred wallpaper, bent along the inside of every digit.
                            if (prismalOn && effect != null) aaClip(inverse) {
                                glassLayer.renderEffect = effect.asComposeRenderEffect()
                                glassLayer.record(this@onDrawWithContent, layoutDirection, IntSize(w, h)) {
                                    this@onDrawWithContent.drawContent()
                                }
                                drawLayer(glassLayer)
                            } else aaClip(inverse) { this@onDrawWithContent.drawContent() }
                            if (!newClock) drawPath(
                                clip,
                                Brush.verticalGradient(
                                    0f to ink.copy(alpha = (top * strength).coerceAtMost(1f)),
                                    0.55f to ink.copy(alpha = (mid * strength).coerceAtMost(1f)),
                                    1f to ink.copy(alpha = (low * strength).coerceAtMost(1f)),
                                    startY = 0f, endY = size.height,
                                ),
                            )
                        } else if (prismalOn && effect != null) {
                            // Prismal liquid glass: the sharp wallpaper seen through the digits is bent at the edges by the
                            // AGSL lens (arc-lift refraction + slight dispersion) and given Prismal's vibrancy; a faint veil
                            // and the picked colour (if any) sit on top. The raised bevel/specular below is unchanged.
                            aaClip(inverse) {
                                glassLayer.renderEffect = effect.asComposeRenderEffect()
                                glassLayer.record(this@onDrawWithContent, layoutDirection, IntSize(w, h)) {
                                    this@onDrawWithContent.drawContent()
                                }
                                drawLayer(glassLayer)
                                drawRect(Color.White, alpha = lerp(0.07f, 0.16f, b))
                                if (custom != null) drawRect(custom.copy(alpha = CUSTOM_INK_ALPHA))
                            }
                        } else {
                            aaClip(inverse) {
                                this@onDrawWithContent.drawContent()
                                // Silver: almost opaque polished silver. Glass: only a faint white veil, the wallpaper shows through.
                                if (silverLook) drawRect(silverBrush, alpha = silverAlpha) else drawRect(Color.White, alpha = 0.10f)
                                // ... and a picked colour on top of it: it dominates, the silver only shows through faintly.
                                if (custom != null) drawRect(custom.copy(alpha = CUSTOM_INK_ALPHA))
                            }
                        }
                        drawImage(relief, topLeft = Offset(-pad.toFloat(), -pad.toFloat()))
                        // New clock: a picked colour tints the silver glass (cheap overlay, so the colour slider never rebuilds the relief).
                        if (newClock && klck && !aod && custom != null) drawPath(clip, custom.copy(alpha = 0.5f))
                    }
                }
                // The numerals themselves are the glass: no rectangular plate is drawn around them. Only a thin
                // silver tint here (the colour is painted above, so it never depends on the glass renderer).
                .then(
                    // The KLCK clock now blurs the backdrop seen through the digits (frosted glass), like the other glass.
                    if (aod) Modifier
                    else Modifier.glass(RoundedCornerShape(1.dp), tint = if (klck) Color.White.copy(alpha = 0.05f) else if (prismalOn) Color.White.copy(alpha = 0.06f) else if (silver) SilverMid.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.24f)),
                ),
        )
    }
}

/**
 * Clips [block] to the digits with an ANTI-ALIASED edge. Canvas.clipPath is hard (1-bit), which is what made the diagonal and
 * curved parts (the flag of the "1") stair-stepped. The glass is drawn into a layer, then EVERYTHING OUTSIDE the digits is erased
 * with [outside] (the digits' path inverted, blend Clear). Edge pixels lose only their uncovered share, so they keep smooth
 * sub-pixel coverage. No outline is added and nothing outside the digits stays visible.
 */
private inline fun DrawScope.aaClip(outside: androidx.compose.ui.graphics.Path, crossinline block: DrawScope.() -> Unit) {
    val scope = this
    drawIntoCanvas { canvas ->
        canvas.saveLayer(androidx.compose.ui.geometry.Rect(0f, 0f, scope.size.width, scope.size.height), androidx.compose.ui.graphics.Paint())
        scope.block()
        scope.drawPath(outside, Color.Black, blendMode = BlendMode.Clear)
        canvas.restore()
    }
}

/**
 * Edge reflections of the HD clock: a thin crisp line round every digit so the shape stays sharp, a brighter
 * catch of light top-left and bottom-right only (never the whole outline) and a faint glow just inside.
 */
private fun klckEdgeOverlay(glyph: Path, w: Int, h: Int, pad: Int, bw: Float): Bitmap {
    val bmp = Bitmap.createBitmap(w + 2 * pad, h + 2 * pad, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.translate(pad.toFloat(), pad.toFloat())
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND }
    fun argb(a: Float) = android.graphics.Color.argb((a.coerceIn(0f, 1f) * 255).toInt(), 255, 255, 255)
    fun diagonal(a: Float, b: Float, m: Float, d: Float, e: Float) = LinearGradient(
        0f, 0f, w.toFloat(), h.toFloat(),
        intArrayOf(argb(a), argb(b), argb(m), argb(d), argb(e)), floatArrayOf(0f, 0.3f, 0.52f, 0.74f, 1f),
        Shader.TileMode.CLAMP,
    )
    // Soft inner rim. Masked with an anti-aliased fill: clipPath would leave jagged edges.
    c.saveLayer(null, null)
    p.strokeWidth = bw * 6f
    p.maskFilter = BlurMaskFilter(bw * 1.4f, BlurMaskFilter.Blur.NORMAL)
    p.shader = diagonal(0.55f, 0.18f, 0.06f, 0.14f, 0.42f)
    c.drawPath(glyph, p)
    val mask = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN) }
    val inside = Path().apply { addPath(glyph) }
    c.saveLayer(null, mask)
    c.drawPath(inside, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE })
    c.restore()
    c.restore()
    p.maskFilter = null
    // dark hairline just outside, so the edge stays firm on bright wallpaper
    p.shader = null
    p.strokeWidth = bw * 1.6f
    p.color = android.graphics.Color.argb(60, 0, 0, 0)
    c.drawPath(glyph, p)
    // thin definition line
    p.shader = null
    p.strokeWidth = bw * 0.8f
    p.color = argb(0.75f)
    c.drawPath(glyph, p)
    // light caught on the edge
    p.strokeWidth = bw
    p.color = argb(1f)
    p.shader = diagonal(1f, 0.55f, 0.06f, 0.30f, 0.85f)
    c.drawPath(glyph, p)
    return bmp
}

/** Blur radius (dp) of the wallpaper seen through the "Kaca" lock clock. */
private const val GLASS_BLUR_DP = 3.5f

/** How strongly the wallpaper seen through the lock-screen digits is blurred (0 = clear, 1 = fully frosted). */
private const val KLCK_BLUR = 0.85f

private val SilverTop = Color(0xFFF3F4F6)
private val SilverMid = Color(0xFFCDCFD4)
private val SilverBottom = Color(0xFF9EA1A8)

/** How strongly a picked colour covers the silver body (the rest of the silver stays faintly visible). */
private const val CUSTOM_INK_ALPHA = 0.68f

private data class ReliefKey(
    val outline: Path, val w: Int, val h: Int, val sx: Float, val sy: Float, val dx: Float, val dy: Float,
    val liquid: Boolean, val b: Float, val aod: Boolean, val prismal: Boolean = false, val klck: Boolean = false,
    val newClock: Boolean = false, val glass: Boolean = false,
)

private class ClockReliefCache {
    var key: ReliefKey? = null
    var clip: androidx.compose.ui.graphics.Path? = null
    var inverse: androidx.compose.ui.graphics.Path? = null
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
private fun prismalGlyphEffect(mask: Bitmap, amount: Float, dispersion: Float, saturation: Float, blur: Float = 0f): android.graphics.RenderEffect {
    val shader = RuntimeShader(PRISMAL_GLYPH_AGSL)
    shader.setInputShader("mask", BitmapShader(mask, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP))
    shader.setFloatUniform("amount", amount)
    shader.setFloatUniform("dispersion", dispersion)
    val lens = android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content")
    val vibrancy = android.graphics.RenderEffect.createColorFilterEffect(
        ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(saturation) }),
    )
    // Glass look: the wallpaper is blurred first, then bent by the lens (blur -> lens -> vibrancy).
    val source = if (blur > 0.5f) {
        android.graphics.RenderEffect.createChainEffect(
            lens, android.graphics.RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP),
        )
    } else lens
    return android.graphics.RenderEffect.createChainEffect(vibrancy, source)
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
internal fun clockOutline(typeface: android.graphics.Typeface, text: String, weight: Float, newClock: Boolean = false, smooth: Boolean = false): Pair<Path, RectF> {
    if (newClock) return ClockGlassRelief.outline(text, weight)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = typeface
        textSize = 1000f
    }
    var path = Path()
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
    // Smooth AFTER the weight change, so a thicker / thinner digit gets clean edges too (and the cheap path ops run first).
    if (smooth) path = smoothGlyphPath(path)
    val bounds = RectF()
    @Suppress("DEPRECATION")
    path.computeBounds(bounds, true)
    return path to bounds
}

/**
 * false = the default lock clock keeps the old digits from the font file (hoisly_lock_clock.otf) but still gets the new silver glass look.
 * true = the new own glyph paths (ClockGlyph).
 */
private const val CLOCK_OWN_GLYPHS = false

/** Digit height of the new own glyphs in design units (ClockGlyph.DIGIT_HEIGHT). */
private const val CLOCK_DESIGN_HEIGHT = 637f

/** Half stroke (px at 1000 px text size) added / removed at full weight. The digit stems are about 22 px thick. */
private const val CLOCK_BOLD_HALF_STROKE = 13f
private const val CLOCK_THIN_HALF_STROKE = 8f

/** Width and height (px at 1000 px text size) of the ink of [text]; the lock screen sizes the clock box from it. */
@Composable
fun rememberClockInk(text: String, fontRes: Int, weight: Float): Pair<Float, Float> {
    val typeface = rememberClockTypeface(fontRes)
    val ownGlyphs = fontRes == R.font.hoisly_lock_clock && CLOCK_OWN_GLYPHS
    return remember(text, typeface, weight, ownGlyphs, fontRes) {
        val bounds = clockOutline(typeface, text, weight, ownGlyphs, smooth = fontRes == R.font.hoisly_lock_clock).second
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
    val picked = if (lockColor) com.hoisly.launcher.ui.widgets.lockInk(com.hoisly.launcher.ui.widgets.LOCK_DATE_COLOR_ID) else null
    Text(
        text,
        modifier = modifier,
        color = picked ?: Color.White.copy(alpha = 0.74f),
        style = TextStyle(fontFamily = selectedFont, fontSize = 20.sp, textAlign = TextAlign.Center),
        maxLines = 1,
    )
}

/**
 * Cleans the stair-stepped outline of the traced clock font. Every contour is sampled every ~1 px (at the 1000 px text
 * size), real corners are detected and kept, and the stretches between them are smoothed with a small Gaussian window.
 * The shape stays the same (the ink moves by a fraction of a pixel), the staircase on diagonals and curves is gone.
 * Nothing is stroked or added: it only re-draws the same outline with smooth edges.
 */
internal fun smoothGlyphPath(src: Path, step: Float = 1f, sigma: Float = 3.4f, cornerDeg: Float = 42f): Path {
    val out = Path().apply { fillType = src.fillType }
    val pm = android.graphics.PathMeasure(src, false)
    val pos = FloatArray(2)
    do {
        val len = pm.length
        if (len < 6f) continue
        val n = kotlin.math.ceil(len / step).toInt().coerceAtLeast(12)
        val ds = len / n
        val xs = FloatArray(n)
        val ys = FloatArray(n)
        for (i in 0 until n) {
            pm.getPosTan(len * i / n, pos, null)
            xs[i] = pos[0]; ys[i] = pos[1]
        }
        fun at(i: Int) = ((i % n) + n) % n

        // corner = strong direction change between the way in and the way out, local maximum only
        val k = kotlin.math.max(3, kotlin.math.round(6f / ds).toInt())
        val turn = FloatArray(n)
        for (i in 0 until n) {
            val a = at(i - k); val b = at(i + k)
            val v1x = xs[i] - xs[a]; val v1y = ys[i] - ys[a]
            val v2x = xs[b] - xs[i]; val v2y = ys[b] - ys[i]
            val l1 = kotlin.math.hypot(v1x, v1y); val l2 = kotlin.math.hypot(v2x, v2y)
            turn[i] = if (l1 < 1e-3f || l2 < 1e-3f) 0f else {
                val c = ((v1x * v2x + v1y * v2y) / (l1 * l2)).coerceIn(-1f, 1f)
                Math.toDegrees(kotlin.math.acos(c.toDouble())).toFloat()
            }
        }
        val corner = BooleanArray(n)
        for (i in 0 until n) {
            if (turn[i] < cornerDeg) continue
            var isMax = true
            for (d in 1..k) {
                if (turn[at(i - d)] > turn[i] || turn[at(i + d)] >= turn[i]) { isMax = false; break }
            }
            corner[i] = isMax
        }

        val w = kotlin.math.ceil(2.5f * sigma / ds).toInt().coerceAtLeast(1)
        val weights = FloatArray(w + 1) { d -> kotlin.math.exp(-((d * ds) * (d * ds)) / (2f * sigma * sigma)) }
        val nx = FloatArray(n)
        val ny = FloatArray(n)
        for (i in 0 until n) {
            if (corner[i]) { nx[i] = xs[i]; ny[i] = ys[i]; continue }
            var sx = xs[i] * weights[0]; var sy = ys[i] * weights[0]; var sw = weights[0]
            for (dir in intArrayOf(-1, 1)) {
                for (d in 1..w) {
                    val j = at(i + dir * d)
                    sx += xs[j] * weights[d]; sy += ys[j] * weights[d]; sw += weights[d]
                    if (corner[j]) break   // never smooth across a corner
                }
            }
            nx[i] = sx / sw; ny[i] = sy / sw
        }
        out.moveTo(nx[0], ny[0])
        for (i in 1 until n) out.lineTo(nx[i], ny[i])
        out.close()
    } while (pm.nextContour())
    return out
}
