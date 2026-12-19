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
import android.content.Context
import android.graphics.Typeface
import java.util.Locale
import kotlin.math.roundToInt
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.nio.ByteBuffer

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
    /** Hoisly 3: flat, solid fill in this colour (no glass, no relief). Unspecified = the normal glass clock. */
    solid: Color = Color.Unspecified,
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
    val solidOn = solid.isSpecified
    val prismalOn = (prismal || klck) && !aod && !solidOn && Build.VERSION.SDK_INT >= 33
    val glassLayer = rememberGraphicsLayer()
    val typeface = rememberClockTypeface(fontRes)
    // The default lock-screen font is replaced by the newest clock (own glyph paths + silver glass relief);
    // the other fonts the user can pick keep their own digits.
    // Every font gets the SAME silver glass renderer as the default Hoisly clock (before, other fonts only got a faint
    // see-through outline). The digit shapes still come from each font; only the look is shared.
    val newClock = true
    // Digit shapes: the old font digits (hoisly_lock_clock.otf) or the new own glyph paths. The new glass style stays either way.
    val ownGlyphs = newClock && CLOCK_OWN_GLYPHS
    val outline = remember(text, typeface, weight, ownGlyphs) { clockOutline(typeface, text, weight, ownGlyphs) }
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
    // Antonio / Bebas Neue: pulling the clock taller must not thicken the horizontal strokes (see [keepBarThickness]).
    val flex = fontRes == FLEX_CLOCK_FONT
    val flexContext = LocalContext.current
    // Flex: the width axis only goes down to wdth 25. Beyond that the remaining height is scaleY, which fattens the
    // horizontal strokes (video test: bars ~2x the stems), so the same bar-thickness correction is applied to the rest.
    val strokeFix = stretch && (flex || isUniformStrokeFont(fontRes))
    val barUnits = remember(typeface, flex) { if (flex) FlexClock.BAR_UNITS else barThickness(typeface) }
    val silverLook = silver
    // New clear-glass look (SDF bevel + refraction + lighting in one AGSL pass). Only the Kaca look of the KLCK clock, API 33+.
    val glassV2 = klck && !silver && !aod && !solidOn && Build.VERSION.SDK_INT >= 33
    LaunchedEffect(Unit) { ClockGlassParams.load(flexContext) }
    // The glass renderer's rim/lens belongs to the BOX around the digits. Where the ink touches the box it would
    // show up as a hard line on the numerals, so inside the clock the rim and refraction are switched off;
    // the bevel below is drawn along the real digit outline instead.
    CompositionLocalProvider(LocalGlassStyle provides style.copy(edge = false, refraction = 0f, blurStrength = if (klck) (if (glassV2) (1f - ClockGlassParams.clarity) * 0.5f else KLCK_BLUR) else style.blurStrength)) {
        Spacer(
            modifier
                .drawWithCache {
                    // Variable-font clock: the box aspect picks the font's own width, then the glyphs are scaled uniformly.
                    val flexFit = if (flex && stretch && size.width > 0f && size.height > 0f) FlexClock.fitStem(flexContext, text, size.width, size.height, weight) else null
                    val live = flexFit?.let { it.path to it.bounds } ?: outline
                    // Flex: the bar thickness already follows the weight slider (wght is derived from the constant stem thickness).
                    val liveBars = flexFit?.barUnits ?: barUnits
                    val liveWeight = if (flexFit != null) 0f else weight
                    val bounds = live.second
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
                    val key = ReliefKey(live.first, w, h, scaleX, scaleY, dx, dy, liquid, b, aod || solidOn, prismalOn, klck, newClock, strokeFix, glassV2)
                    if (cache.key != key) {
                        val glyphScaled = Path(live.first).apply {
                            transform(Matrix().apply { setScale(scaleX, scaleY); postTranslate(dx, dy) })
                        }
                        val glyph = if (strokeFix) keepBarThickness(glyphScaled, liveBars, scaleX, scaleY, liveWeight) else glyphScaled
                        cache.clip = glyph.asComposePath()
                        // Everything outside the digits: a big rectangle with the digits cut out (even-odd fill).
                        cache.inverse = androidx.compose.ui.graphics.Path().apply {
                            fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
                            addRect(androidx.compose.ui.geometry.Rect(-pad.toFloat(), -pad.toFloat(), size.width + pad, size.height + pad))
                            addPath(cache.clip!!)
                        }
                        cache.relief = (when {
                            glassV2 -> klckEdgeOverlay(glyph, w, h, pad, 1.4.dp.toPx())
                            klck && !aod && !solidOn && newClock -> {
                                // The relief (rim, shadow, glints) is sized in the new glyphs' design units (digit height 637).
                                // The font digits are shorter (~450), so rescale to keep the glass look exactly the same.
                                val unit = if (ownGlyphs) 1f else bounds.height() / CLOCK_DESIGN_HEIGHT
                                ClockGlassRelief.render(glyph, w, h, pad, (scaleX + scaleY) / 2f * unit)
                            }
                            klck && !aod && !solidOn -> klckEdgeOverlay(glyph, w, h, pad, 1.4.dp.toPx())
                            else -> bevelOverlay(glyph, w, h, pad, bevelWidth, liquid, b)
                        }).asImageBitmap()
                        cache.height = if (glassV2) buildGlassHeight(glyph, w, h) else null
                        cache.v2Key = null
                        cache.effect = if (prismalOn && !glassV2) {
                            runCatching {
                                prismalGlyphEffect(
                                    lensMask(glyph, w, h, 6.dp.toPx()),
                                    amount = (if (klck) 18 else 11).dp.toPx(), dispersion = 0.14f, saturation = if (klck) 1.15f else 1.45f,
                                )
                            }.getOrNull()
                        } else null
                        cache.key = key
                    }
                    if (glassV2) {
                        val hm = cache.height
                        if (hm != null) {
                            val refrPx = if (ClockGlassParams.refraction) 11.dp.toPx() else 0f
                            if (cache.v2Key != refrPx || cache.effect == null) {
                                cache.effect = runCatching { clockGlassEffect(hm, refrPx) }.getOrNull()
                                cache.v2Key = refrPx
                            }
                        }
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
                        if (solidOn) {
                            // Hoisly 3: solid digit fill (silver gradient or the picked colour). Nothing else is drawn (no relief bitmap).
                            // Default Hoisly 3 colour = the polished Hoisly silver; a colour picked in the editor is drawn flat.
                            if (solid == Hoisly3Layout.SILVER) drawPath(clip, silverBrush) else drawPath(clip, solid)
                            return@onDrawWithContent
                        }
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
                        if (glassV2) {
                            // Clear glass: the AGSL pass above already bent and lit the wallpaper. Here only the veil
                            // (Transparansi slider) and, if asked for, the extra rim (Tepi slider).
                            val clarity = ClockGlassParams.clarity
                            val ink = custom ?: Color.White
                            drawPath(clip, ink.copy(alpha = if (custom != null) lerp(0.55f, 0.12f, clarity) else lerp(0.26f, 0.05f, clarity)))
                            if (ClockGlassParams.rim > 0.01f) drawImage(relief, topLeft = Offset(-pad.toFloat(), -pad.toFloat()), alpha = ClockGlassParams.rim)
                        } else drawImage(relief, topLeft = Offset(-pad.toFloat(), -pad.toFloat()))
                        // New clock: a picked colour tints the silver glass (cheap overlay, so the colour slider never rebuilds the relief).
                        if (newClock && klck && !aod && !glassV2 && custom != null) drawPath(clip, custom.copy(alpha = 0.5f))
                    }
                }
                // The numerals themselves are the glass: no rectangular plate is drawn around them. Only a thin
                // silver tint here (the colour is painted above, so it never depends on the glass renderer).
                .then(
                    // The KLCK clock now blurs the backdrop seen through the digits (frosted glass), like the other glass.
                    if (aod || solidOn) Modifier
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
    val newClock: Boolean = false, val strokeFix: Boolean = false, val glassV2: Boolean = false,
)

private class ClockReliefCache {
    var key: ReliefKey? = null
    var clip: androidx.compose.ui.graphics.Path? = null
    var inverse: androidx.compose.ui.graphics.Path? = null
    var relief: ImageBitmap? = null
    var effect: android.graphics.RenderEffect? = null
    var blur: android.graphics.RenderEffect? = null
    var height: GlassHeight? = null
    var v2Key: Float? = null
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
        if (fontRes == FLEX_CLOCK_FONT) return@remember android.graphics.Typeface.DEFAULT_BOLD
        runCatching { ResourcesCompat.getFont(context, fontRes) }.getOrNull()
            ?: android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
    }
}

/**
 * Outline of [text] in [typeface] at 1000 px, with its ink bounds. [weight] only changes the thickness of the strokes:
 * above 0 the outline is grown by a stroked copy of itself (union), below 0 it is eroded (difference), so the SAME
 * font is used and nothing but the boldness changes.
 */
internal fun clockOutline(typeface: android.graphics.Typeface, text: String, weight: Float, newClock: Boolean = false): Pair<Path, RectF> {
    if (newClock) return ClockGlassRelief.outline(text, weight)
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

/** Fonts whose strokes keep the same thickness when the clock is stretched (the two condensed "tall" fonts). */
internal fun isUniformStrokeFont(fontRes: Int): Boolean =
    fontRes == R.font.lock_antonio || fontRes == R.font.lock_bebas ||
    // SF UI Display Bold / iOS SF Bold: static fonts without a height axis, so bars are kept at the font's own thickness when stretched.
    fontRes == R.font.lock_sf_ui || fontRes == R.font.ios_sf_bold

/** Thickness of the horizontal strokes (px at 1000 px text size) of [typeface], measured on its hyphen. */
private fun barThickness(typeface: android.graphics.Typeface): Float {
    val paint = Paint().apply { this.typeface = typeface; textSize = 1000f }
    val r = android.graphics.Rect()
    paint.getTextBounds("-", 0, 1, r)
    return r.height().toFloat().coerceIn(40f, 260f)
}

/**
 * The digits were scaled by ([scaleX], [scaleY]) px per font unit. Scaling taller than wide makes the horizontal strokes
 * (bars of 2, 5, 7, the arcs of 0 and 8) thicker than the vertical stems, which is what makes a stretched font look "molor".
 * This takes that extra thickness away again, only in the vertical direction: the outline is eroded by a vertical segment
 * (intersection of two copies shifted up and down), or grown by it (union) when the clock is squashed. Stems stay as they
 * are, bars end up as thick as they are at the font's own proportions, and the result is scaled back to the same box.
 */
internal fun keepBarThickness(scaled: Path, thickness: Float, scaleX: Float, scaleY: Float, weight: Float): Path {
    val w = weight.coerceIn(-1f, 1f)
    val bars = (thickness + if (w >= 0f) w * 2f * CLOCK_BOLD_HALF_STROKE else w * 2f * CLOCK_THIN_HALF_STROKE).coerceAtLeast(20f)
    val delta = bars * (scaleY - scaleX)
    if (kotlin.math.abs(delta) < 1f) return scaled
    val e = kotlin.math.abs(delta) / 2f
    return runCatching {
        val before = RectF()
        @Suppress("DEPRECATION")
        scaled.computeBounds(before, true)
        val out = Path(scaled).apply { offset(0f, -e) }
        val other = Path(scaled).apply { offset(0f, e) }
        if (!out.op(other, if (delta > 0f) Path.Op.INTERSECT else Path.Op.UNION)) return@runCatching scaled
        val after = RectF()
        @Suppress("DEPRECATION")
        out.computeBounds(after, true)
        if (after.width() <= 1f || after.height() <= 1f) return@runCatching scaled
        out.transform(Matrix().apply { setRectToRect(after, before, Matrix.ScaleToFit.FILL) })
        out
    }.getOrDefault(scaled)
}

/** Width and height (px at 1000 px text size) of the ink of [text]; the lock screen sizes the clock box from it. */
@Composable
fun rememberClockInk(text: String, fontRes: Int, weight: Float): Pair<Float, Float> {
    val flexCtx = LocalContext.current
    if (fontRes == FLEX_CLOCK_FONT) return remember(text, weight) { FlexClock.referenceInk(flexCtx, text, weight) }
    val typeface = rememberClockTypeface(fontRes)
    val ownGlyphs = fontRes == R.font.hoisly_lock_clock && CLOCK_OWN_GLYPHS
    return remember(text, typeface, weight, ownGlyphs) {
        val bounds = clockOutline(typeface, text, weight, ownGlyphs).second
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
fun LockDate(
    text: String,
    modifier: Modifier = Modifier,
    fontRes: Int = R.font.hoisly_lock_date,
    lockColor: Boolean = true,
    /** Which stored colour the edit mode of the lock screen changes (Hoisly 3 has its own). */
    colorId: String = com.hoisly.launcher.ui.widgets.LOCK_DATE_COLOR_ID,
    defaultColor: Color = Color.White.copy(alpha = 0.74f),
    fontWeight: androidx.compose.ui.text.font.FontWeight? = null,
    fontSize: androidx.compose.ui.unit.TextUnit = 20.sp,
) {
    val selectedFont = remember(fontRes, fontWeight) { FontFamily(Font(fontRes, fontWeight ?: androidx.compose.ui.text.font.FontWeight.Normal)) }
    // The colour picked in the lock-screen edit mode (shared by the lock screen and the Notification Center).
    val picked = if (lockColor) com.hoisly.launcher.ui.widgets.lockInk(colorId) else null
    Text(
        text,
        modifier = modifier,
        color = picked ?: defaultColor,
        style = TextStyle(fontFamily = selectedFont, fontSize = fontSize, fontWeight = fontWeight, textAlign = TextAlign.Center),
        maxLines = 1,
    )
}

// ---------------------------------------------------------------------------------------------
// Roboto Flex clock (was FlexClock.kt, merged here: delete FlexClock.kt)
// ---------------------------------------------------------------------------------------------

/** Sentinel "font resource" for the variable Roboto Flex clock (assets/fonts/RobotoFlex.ttf). */
internal const val FLEX_CLOCK_FONT = -7001

/** Result of [FlexClock.fitStem]: digit outline (at 1000 px text size), its ink bounds and the bar thickness actually used. */
internal class FlexFit(val path: Path, val bounds: RectF, val barUnits: Float)

/**
 * Lock-screen clock from a VARIABLE font (Roboto Flex: wdth 25..151, wght 100..1000).
 *
 * Pulling the clock taller used to make the vertical stems fatter: the narrower `wdth` made the glyphs smaller, so the
 * uniform scale to the box went UP and scaled the stems with it (wght was fixed). Now the stem thickness on screen is a
 * constant (a fraction of the box WIDTH, set by the weight slider) and `wght` is derived from it every frame:
 *   stem on screen = stemUnits(wght, wdth) * scale   ->   wght = inverse(stemPx / scale)
 * so the digits get taller and narrower while the stems keep exactly the same thickness, like the reference clock.
 * `wdth` is solved for the box aspect, both are continuous (no quantised steps, so nothing jumps while dragging).
 */
internal object FlexClock {
    const val WDTH_MIN = 25f
    const val WDTH_MAX = 151f
    const val WGHT_MIN = 100f
    const val WGHT_MAX = 1000f
    /** Bar thickness at wght 700 (px at 1000 px text size); only the initial value before [fitStem] measures the real one. */
    const val BAR_UNITS = 138f
    private const val OPSZ = 144f
    /** Default stem thickness as a fraction of the box width (weight slider 0), +-STEM_RANGE at the slider ends. */
    private const val STEM_FRACTION = 0.050f
    private const val STEM_RANGE = 0.025f

    // Measured with fontTools on RobotoFlex.ttf (opsz 144): thickness in px at 1000 px text size.
    // Rows = wdth 25 / 60 / 100 / 151, columns = WGHTS. STEM = vertical stem (glyph "l"), BAR = horizontal bar (glyph "-").
    private val WDTHS = floatArrayOf(25f, 60f, 100f, 151f)
    private val WGHTS = floatArrayOf(100f, 150f, 200f, 250f, 300f, 400f, 500f, 600f, 700f, 800f, 900f, 1000f)
    private val STEM = arrayOf(
        floatArrayOf(2.9f, 9.8f, 16.8f, 23.7f, 30.6f, 44.4f, 77.2f, 110.0f, 142.8f, 175.6f, 208.4f, 241.2f),
        floatArrayOf(3.8f, 11.2f, 18.6f, 26.0f, 33.3f, 48.1f, 83.8f, 119.5f, 155.2f, 191.0f, 226.7f, 262.4f),
        floatArrayOf(4.9f, 12.8f, 20.7f, 28.6f, 36.5f, 52.2f, 91.3f, 130.4f, 169.4f, 208.5f, 247.6f, 286.6f),
        floatArrayOf(4.4f, 12.3f, 20.2f, 28.1f, 36.0f, 51.8f, 90.8f, 129.9f, 168.9f, 208.0f, 247.1f, 286.1f),
    )
    private val BAR = arrayOf(
        floatArrayOf(2.9f, 11.0f, 19.0f, 27.1f, 35.2f, 51.3f, 81.4f, 111.5f, 141.6f, 171.7f, 201.8f, 231.9f),
        floatArrayOf(3.8f, 11.3f, 18.7f, 26.1f, 33.5f, 48.3f, 78.0f, 107.8f, 137.5f, 167.2f, 197.0f, 226.7f),
        floatArrayOf(4.9f, 11.6f, 18.2f, 24.9f, 31.6f, 44.9f, 74.2f, 103.5f, 132.8f, 162.1f, 191.4f, 220.7f),
        floatArrayOf(4.9f, 12.9f, 20.8f, 28.8f, 36.8f, 52.7f, 82.8f, 113.0f, 143.1f, 173.2f, 203.3f, 233.4f),
    )

    private var base: Typeface? = null
    private val outlines = HashMap<String, Pair<Path, RectF>>()

    @Synchronized
    private fun baseFace(c: Context): Typeface =
        base ?: (runCatching { Typeface.createFromAsset(c.applicationContext.assets, "fonts/RobotoFlex.ttf") }.getOrNull()
            ?: Typeface.create("sans-serif-condensed", Typeface.BOLD)).also { base = it }

    private fun fmt(v: Float) = String.format(Locale.US, "%.1f", v)

    /** Outline of [text] at 1000 px for continuous [wdth] / [wght] (cache key steps are 0.5 / 1, far below what the eye sees). */
    @Synchronized
    fun outlineAt(c: Context, text: String, wdth: Float, wght: Float): Pair<Path, RectF> {
        val wd = (wdth.coerceIn(WDTH_MIN, WDTH_MAX) * 2f).roundToInt() / 2f
        val wg = wght.coerceIn(WGHT_MIN, WGHT_MAX).roundToInt().toFloat()
        if (outlines.size > 600) outlines.clear() // the time text changes every minute: keep the cache bounded
        return outlines.getOrPut("$text|$wd|$wg") {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = baseFace(c)
                textSize = 1000f
                // Java setter returns Boolean, so Kotlin property syntax is not available here.
                setFontVariationSettings("'wdth' ${fmt(wd)}, 'wght' ${fmt(wg)}, 'opsz' ${fmt(OPSZ)}, 'GRAD' 0, 'slnt' 0")
            }
            val path = Path()
            paint.getTextPath(text, 0, text.length, 0f, 0f, path)
            val b = RectF()
            @Suppress("DEPRECATION") path.computeBounds(b, true)
            path to b
        }
    }

    /** -1..1 (editor slider) -> wght. Only used for the default box size ([referenceInk]). */
    fun wght(weight: Float): Float = 700f + weight.coerceIn(-1f, 1f) * 250f

    /** Bilinear lookup in a (wdth x wght) table. */
    private fun lookup(t: Array<FloatArray>, wdth: Float, wght: Float): Float {
        val wd = wdth.coerceIn(WDTH_MIN, WDTH_MAX)
        var r = 0
        while (r < WDTHS.size - 2 && wd > WDTHS[r + 1]) r++
        val fr = ((wd - WDTHS[r]) / (WDTHS[r + 1] - WDTHS[r])).coerceIn(0f, 1f)
        val wg = wght.coerceIn(WGHT_MIN, WGHT_MAX)
        var k = 0
        while (k < WGHTS.size - 2 && wg > WGHTS[k + 1]) k++
        val fk = ((wg - WGHTS[k]) / (WGHTS[k + 1] - WGHTS[k])).coerceIn(0f, 1f)
        fun row(i: Int) = t[i][k] + (t[i][k + 1] - t[i][k]) * fk
        return row(r) + (row(r + 1) - row(r)) * fr
    }

    /** wght whose vertical stem is [stem1000] px at 1000 px text size (table is monotonic in wght: bisection). */
    private fun wghtForStem(stem1000: Float, wdth: Float): Float {
        var lo = WGHT_MIN; var hi = WGHT_MAX
        repeat(18) {
            val mid = (lo + hi) / 2f
            if (lookup(STEM, wdth, mid) < stem1000) lo = mid else hi = mid
        }
        return (lo + hi) / 2f
    }

    /** wdth whose ink aspect (w/h) at [wght] is closest to [boxAspect]; ink aspect falls monotonically with wdth. */
    private fun wdthForAspect(c: Context, text: String, boxAspect: Float, wght: Float): Float {
        var lo = WDTH_MIN; var hi = WDTH_MAX
        repeat(12) {
            val mid = (lo + hi) / 2f
            val b = outlineAt(c, text, mid, wght).second
            if (b.width() / b.height() > boxAspect) hi = mid else lo = mid
        }
        return (lo + hi) / 2f
    }

    /**
     * Digits for a [boxW] x [boxH] px box whose vertical stems are the SAME thickness on screen at every height.
     * [weight] (-1..1, editor slider) only sets that constant thickness (as a fraction of the box width).
     */
    fun fitStem(c: Context, text: String, boxW: Float, boxH: Float, weight: Float): FlexFit {
        val stemPx = boxW * (STEM_FRACTION + weight.coerceIn(-1f, 1f) * STEM_RANGE)
        val aspect = boxW / boxH
        var wdth = 60f
        var wght = 500f
        // wght depends on the scale, the scale on wdth, wdth on wght: three passes settle it far below one pixel.
        repeat(3) {
            val inkH = outlineAt(c, text, wdth, wght).second.height()
            val scale = boxH / inkH
            wght = wghtForStem(stemPx / scale, wdth)
            wdth = wdthForAspect(c, text, aspect, wght)
        }
        val o = outlineAt(c, text, wdth, wght)
        return FlexFit(o.first, o.second, lookup(BAR, wdth, wght))
    }

    /** Reference ink for sizing the default box (the width the clock has when it is not stretched). */
    fun referenceInk(c: Context, text: String, weight: Float): Pair<Float, Float> {
        val b = outlineAt(c, text, 60f, wght(weight)).second
        return b.width() to b.height()
    }
}


// ---------------------------------------------------------------------------------------------
// Clear-glass clock (Kaca): signed-distance bevel + refraction + lighting in ONE AGSL pass (API 33+).
// Own implementation of a common technique: the digit outline becomes a height map (0 outside, 0.5 on the outline,
// 1 deep inside); its slope is the inward direction, the bevel normal comes from a circular profile, the wallpaper
// seen through the digit is pulled from further inside near the rim (refraction) and lit from the top-left.
// ---------------------------------------------------------------------------------------------

/** Settings of the Kaca clock (editor sliders "Transparansi" and "Tepi", switch "Refraksi"). Persisted, shared by every clock. */
internal object ClockGlassParams {
    private const val FILE = "hoisly_clock_glass_v2"
    /** 1 = fully clear glass, 0 = milky / strongly tinted. */
    var clarity by mutableFloatStateOf(0.70f)
    /** Extra crisp rim line round the digits (0 = none, the look of the reference). */
    var rim by mutableFloatStateOf(0f)
    var refraction by mutableStateOf(true)
    private var loaded = false

    fun load(c: Context) {
        if (loaded) return
        loaded = true
        val sp = c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        clarity = sp.getFloat("clarity", 0.70f)
        rim = sp.getFloat("rim", 0f)
        refraction = sp.getBoolean("refraction", true)
    }

    fun save(c: Context) {
        c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putFloat("clarity", clarity).putFloat("rim", rim).putBoolean("refraction", refraction).apply()
    }
}

/** Height map of the digits as an ALPHA_8 bitmap at [ds] scale with [pad] px of empty border (bitmap px -> box px: (x - pad) / ds). */
internal class GlassHeight(val bitmap: Bitmap, val ds: Float, val pad: Int)

/** Felzenszwalb 1D squared euclidean distance transform of [f] (n values) into [d]. */
private fun edt1d(f: FloatArray, n: Int, d: FloatArray, v: IntArray, z: FloatArray) {
    val big = 1e9f
    fun inter(q: Int, p: Int): Float = ((f[q] + q.toFloat() * q) - (f[p] + p.toFloat() * p)) / (2f * q - 2f * p)
    var k = 0
    v[0] = 0; z[0] = -big; z[1] = big
    for (q in 1 until n) {
        var s = inter(q, v[k])
        while (s <= z[k]) { k--; s = inter(q, v[k]) }
        k++; v[k] = q; z[k] = s; z[k + 1] = big
    }
    k = 0
    for (q in 0 until n) {
        while (z[k + 1] < q) k++
        val dq = (q - v[k]).toFloat()
        d[q] = dq * dq + f[v[k]]
    }
}

/** Builds the height map of [glyph] (box pixel coordinates, [w] x [h]). Bevel width = 70 % of the thickest half-stroke. */
internal fun buildGlassHeight(glyph: Path, w: Int, h: Int): GlassHeight {
    val ds = 0.5f
    val pad = 3
    val bw = (w * ds).roundToInt().coerceAtLeast(2) + 2 * pad
    val bh = (h * ds).roundToInt().coerceAtLeast(2) + 2 * pad
    val maskBmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ALPHA_8)
    Canvas(maskBmp).apply {
        translate(pad.toFloat(), pad.toFloat())
        scale(ds, ds)
        drawPath(glyph, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE })
    }
    val rb = maskBmp.rowBytes
    val raw = ByteBuffer.allocate(rb * bh).also { maskBmp.copyPixelsToBuffer(it) }.array()
    val inf = 1e6f
    val g = FloatArray(bw * bh) { i -> if ((raw[(i / bw) * rb + i % bw].toInt() and 0xFF) >= 128) inf else 0f }
    val n = maxOf(bw, bh)
    val f = FloatArray(n); val d = FloatArray(n); val v = IntArray(n); val z = FloatArray(n + 1)
    for (x in 0 until bw) {
        for (y in 0 until bh) f[y] = g[y * bw + x]
        edt1d(f, bh, d, v, z)
        for (y in 0 until bh) g[y * bw + x] = d[y]
    }
    for (y in 0 until bh) {
        for (x in 0 until bw) f[x] = g[y * bw + x]
        edt1d(f, bw, d, v, z)
        for (x in 0 until bw) g[y * bw + x] = d[x]
    }
    var dmax2 = 0f
    for (i in g.indices) if (g[i] < inf * 0.5f && g[i] > dmax2) dmax2 = g[i]
    val bevel = (((kotlin.math.sqrt(dmax2) - 0.5f) / ds) * 0.7f).coerceAtLeast(2f)
    val hb = Bitmap.createBitmap(bw, bh, Bitmap.Config.ALPHA_8)
    val hrb = hb.rowBytes
    val out = ByteArray(hrb * bh)
    for (y in 0 until bh) for (x in 0 until bw) {
        val d2 = g[y * bw + x]
        if (d2 > 0f) {
            val dBox = (kotlin.math.sqrt(d2) - 0.5f) / ds
            out[y * hrb + x] = ((0.5f + 0.5f * min(dBox, bevel) / bevel) * 255f).roundToInt().coerceIn(0, 255).toByte()
        }
    }
    hb.copyPixelsFromBuffer(ByteBuffer.wrap(out))
    maskBmp.recycle()
    return GlassHeight(hb, ds, pad)
}

private const val CLOCK_GLASS_AGSL = """
uniform shader content;
uniform shader heightMap;
uniform float refraction;
uniform float lightGain;
uniform float slopeStep;

half4 main(float2 coord) {
    half4 here = content.eval(coord);
    float c = heightMap.eval(coord).a;
    if (c < 0.02) { return here; }
    // 0 deep inside .. 1 on the outline
    float edge = clamp(2.0 * (1.0 - c), 0.0, 1.0);
    float s = slopeStep;
    float2 g = float2(
        heightMap.eval(coord + float2(s, 0.0)).a - heightMap.eval(coord - float2(s, 0.0)).a,
        heightMap.eval(coord + float2(0.0, s)).a - heightMap.eval(coord - float2(0.0, s)).a);
    float gl = length(g);
    float3 n = float3(0.0, 0.0, 1.0);
    float2 inward = float2(0.0, 0.0);
    if (gl > 0.0004) {
        inward = g / gl;
        float rise = sqrt(max(1.0 - edge * edge, 0.0)) + 0.02;
        n = normalize(float3(-inward * edge, rise));
    }
    // refraction: near the rim the wallpaper is taken from further inside, with a hint of colour dispersion
    float bend = (1.0 - n.z) * refraction;
    float2 p = coord + inward * bend;
    half4 col = content.eval(p);
    float2 sp = inward * bend * 0.12;
    col.r = content.eval(p + sp).r;
    col.b = content.eval(p - sp).b;
    // light from the top-left
    float3 L = float3(-0.5514, -0.7017, 0.4511);
    float3 H = float3(-0.3237, -0.4119, 0.8518);
    float facing = dot(n, L) - L.z;
    float3 rgb = float3(col.rgb) * (1.0 + 0.10 * lightGain * facing);
    float spec = pow(max(dot(n, H), 0.0), 18.0) * 0.5;
    float fres = edge * edge * edge * 0.30;
    rgb += (spec + fres) * lightGain * float(col.a);
    return half4(half3(clamp(rgb, 0.0, 1.0)), col.a);
}
"""

@androidx.annotation.RequiresApi(33)
internal fun clockGlassEffect(hm: GlassHeight, refractionPx: Float): android.graphics.RenderEffect {
    val shader = RuntimeShader(CLOCK_GLASS_AGSL)
    val bs = BitmapShader(hm.bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    bs.filterMode = BitmapShader.FILTER_MODE_LINEAR
    bs.setLocalMatrix(Matrix().apply { setScale(1f / hm.ds, 1f / hm.ds); preTranslate(-hm.pad.toFloat(), -hm.pad.toFloat()) })
    shader.setInputShader("heightMap", bs)
    shader.setFloatUniform("refraction", refractionPx)
    shader.setFloatUniform("lightGain", 1f)
    shader.setFloatUniform("slopeStep", 2.5f)
    return android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content")
}
