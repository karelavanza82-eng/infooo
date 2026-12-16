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
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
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
) {
    val typeface = rememberClockTypeface(fontRes)
    val outline = remember(text, typeface, weight) { clockOutline(typeface, text, weight) }
    val b = brightness.coerceIn(0f, 1f)
    // The same decision the rest of Hoisly uses: Liquid only when asked for AND supported, else Frosted.
    val style = LocalGlassStyle.current
    val liquid = resolveGlassMode(style.mode, Build.VERSION.SDK_INT, isLiquidGlassReady()) == GlassMode.Liquid
    // Plain white = the default look: polished SILVER. Any other tint is a colour the user picked: it dominates
    // the body, the silver stays faintly visible underneath, and the relief (blur, bevel, shadow) is untouched.
    val custom = tint.takeIf { it.isSpecified && it != Color.White }
    val cache = remember { ClockReliefCache() }
    val silverLook = silver
    // The default look is the iOS 26 lock-screen clock: flat white glass that fades from solid white at the top of
    // the digits to almost see-through at the bottom, with only a hairline rim (no silver, no heavy bevel).
    val flatIos = silver && !aod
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
                    val key = ReliefKey(outline.first, w, h, scaleX, scaleY, dx, dy, liquid, b, aod, flatIos)
                    if (cache.key != key) {
                        val glyph = Path(outline.first).apply {
                            transform(Matrix().apply { setScale(scaleX, scaleY); postTranslate(dx, dy) })
                        }
                        cache.clip = glyph.asComposePath()
                        cache.relief = bevelOverlay(glyph, w, h, pad, bevelWidth, liquid, b, flatIos).asImageBitmap()
                        cache.key = key
                    }
                    val clip = cache.clip!!
                    val relief = cache.relief!!
                    val silverBrush = Brush.verticalGradient(
                        0f to SilverTop, 0.5f to SilverMid, 1f to SilverBottom,
                        startY = 0f, endY = size.height,
                    )
                    val silverAlpha = lerp(0.74f, 0.86f, b)
                    // iOS 26 glass body: translucent silver (the wallpaper shows through, darker in the middle),
                    // clearly lighter along the top. A picked colour only re-colours this body and the rim; the
                    // relief (rim, bevel, sheen, shadow) is the same bitmap, so blur and light reflections stay.
                    val bodyBase = if (custom != null) androidx.compose.ui.graphics.lerp(SilverTop, custom, 0.80f) else SilverTop
                    val iosBrush = Brush.verticalGradient(
                        0f to bodyBase.copy(alpha = lerp(0.66f, 0.80f, b)),
                        0.38f to bodyBase.copy(alpha = lerp(0.30f, 0.42f, b)),
                        0.75f to bodyBase.copy(alpha = lerp(0.16f, 0.26f, b)),
                        1f to bodyBase.copy(alpha = lerp(0.24f, 0.34f, b)),
                        startY = 0f, endY = size.height,
                    )
                    val reliefTint = if (custom != null) androidx.compose.ui.graphics.ColorFilter.tint(
                        androidx.compose.ui.graphics.lerp(Color.White, custom, 0.55f), androidx.compose.ui.graphics.BlendMode.Modulate,
                    ) else null
                    onDrawWithContent {
                        // AOD uses a solid white digit fill; the original relief bitmap remains on top,
                        // preserving the clock typeface's crisp raised outline without sampling wallpaper.
                        if (aod) {
                            clipPath(clip) { drawRect(Color.White) }
                        } else {
                            clipPath(clip) {
                                this@onDrawWithContent.drawContent()
                                // Silver: almost opaque polished silver. Glass: only a faint white veil, the wallpaper shows through.
                                if (flatIos) drawRect(iosBrush) else if (silverLook) drawRect(silverBrush, alpha = silverAlpha) else drawRect(Color.White, alpha = 0.10f)
                                // ... and a picked colour on top of it: it dominates, the silver only shows through faintly.
                                if (custom != null && !flatIos) drawRect(custom.copy(alpha = CUSTOM_INK_ALPHA))
                            }
                        }
                        drawImage(relief, topLeft = Offset(-pad.toFloat(), -pad.toFloat()), colorFilter = reliefTint)
                    }
                }
                // The numerals themselves are the glass: no rectangular plate is drawn around them. Only a thin
                // silver tint here (the colour is painted above, so it never depends on the glass renderer).
                .then(
                    if (aod) Modifier
                    else if (flatIos) Modifier
                    else Modifier.glass(RoundedCornerShape(1.dp), tint = if (silver) SilverMid.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.24f)),
                ),
        )
    }
}

private val SilverTop = Color(0xFFF3F4F6)
private val SilverMid = Color(0xFFCDCFD4)
private val SilverBottom = Color(0xFF9EA1A8)

/** How strongly a picked colour covers the silver body (the rest of the silver stays faintly visible). */
private const val CUSTOM_INK_ALPHA = 0.68f

private data class ReliefKey(
    val outline: Path, val w: Int, val h: Int, val sx: Float, val sy: Float, val dx: Float, val dy: Float,
    val liquid: Boolean, val b: Float, val aod: Boolean, val flat: Boolean,
)

private class ClockReliefCache {
    var key: ReliefKey? = null
    var clip: androidx.compose.ui.graphics.Path? = null
    var relief: ImageBitmap? = null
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
private fun bevelOverlay(glyph: Path, w: Int, h: Int, pad: Int, bw: Float, liquid: Boolean, b: Float, flat: Boolean = false): Bitmap {
    val bmp = Bitmap.createBitmap(w + 2 * pad, h + 2 * pad, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.translate(pad.toFloat(), pad.toFloat())
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    if (flat) {
        // iOS 26 liquid-glass digits: a soft inner glow along every edge, a crisp specular rim (brightest top-left),
        // a cool reflected light on the bottom-right edge, one diagonal sheen across the digits and a faint contact
        // shadow outside. Only the glyph interior is lit, so the body stays see-through.
        fun a(al: Int, v: Int = 255) = android.graphics.Color.argb(al.coerceIn(0, 255), v, v, v)
        val bevelF = bw * (if (liquid) 1.0f else 1.15f)
        // 1) contact shadow outside the digits.
        c.save(); c.clipOutPath(glyph)
        p.style = Paint.Style.FILL
        p.maskFilter = BlurMaskFilter(bevelF * 1.6f, BlurMaskFilter.Blur.NORMAL)
        p.color = a(58, 0)
        c.translate(0f, bevelF * 0.5f); c.drawPath(glyph, p)
        c.restore(); p.maskFilter = null
        c.save(); c.clipPath(glyph)
        // 2) diagonal sheen (top-left to bottom-right), soft band like the reflection in the reference.
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat() * 0.85f,
            intArrayOf(a(0), a(70), a(0), a(0), a(34), a(0)), floatArrayOf(0f, 0.16f, 0.34f, 0.62f, 0.78f, 1f), Shader.TileMode.CLAMP)
        c.drawPath(glyph, p); p.shader = null
        // 3) soft inner glow: a wide blurred stroke on the outline, clipped to the inside of the digit.
        p.style = Paint.Style.STROKE
        p.strokeWidth = bevelF * 3.4f
        p.maskFilter = BlurMaskFilter(bevelF * 1.5f, BlurMaskFilter.Blur.NORMAL)
        p.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), a(190), a(110), Shader.TileMode.CLAMP)
        c.drawPath(glyph, p); p.shader = null; p.maskFilter = null
        // 4) crisp rim.
        p.strokeWidth = bevelF * 0.9f
        p.shader = LinearGradient(0f, 0f, w.toFloat() * 0.4f, h.toFloat(), a(235), a(120), Shader.TileMode.CLAMP)
        c.drawPath(glyph, p); p.shader = null
        // 5) bright top-left edge and cool light bottom-right edge (opposite offsets of the glyph).
        p.style = Paint.Style.FILL
        val d = bevelF * 1.1f
        val lit = Path().apply { op(glyph, Path(glyph).apply { offset(d, d) }, Path.Op.DIFFERENCE) }
        val back = Path().apply { op(glyph, Path(glyph).apply { offset(-d, -d) }, Path.Op.DIFFERENCE) }
        p.maskFilter = BlurMaskFilter(bevelF * 0.25f, BlurMaskFilter.Blur.NORMAL)
        p.color = a(215); c.drawPath(lit, p)
        p.color = android.graphics.Color.argb(95, 205, 225, 255); c.drawPath(back, p)
        p.maskFilter = null
        c.restore()
        return bmp
    }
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


/** "Rab 16" in Indonesian, like the iOS lock-screen date. */
fun lockShortDate(now: Long = System.currentTimeMillis()): String {
    val id = java.util.Locale("id", "ID")
    return java.text.SimpleDateFormat("EEE d", id).format(java.util.Date(now)).replaceFirstChar { it.titlecase(id) }
}

/**
 * iOS lock-screen date row: "Rab 16" + the weather glyph + the temperature, all live from the weather repository
 * (refreshed when stale and every 10 minutes while shown). Without a forecast only the date shows.
 */
@Composable
fun LockDateWeather(
    modifier: Modifier = Modifier,
    fontRes: Int = R.font.hoisly_lock_date,
    color: Color = Color.White.copy(alpha = 0.78f),
    fontSize: androidx.compose.ui.unit.TextUnit = 20.sp,
) {
    val weather = rememberLockWeather()
    val now by androidx.compose.runtime.produceState(System.currentTimeMillis()) {
        while (true) { value = System.currentTimeMillis(); kotlinx.coroutines.delay(30_000) }
    }
    val repo = com.hoisly.launcher.data.WeatherRepository.get(LocalContext.current)
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) { kotlinx.coroutines.delay(10 * 60_000L); runCatching { repo.refreshIfStale() } }
    }
    val family = remember(fontRes) { FontFamily(Font(fontRes)) }
    val forecast = weather.forecast
    androidx.compose.foundation.layout.Row(modifier, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(lockShortDate(now), color = color, maxLines = 1, style = TextStyle(fontFamily = family, fontSize = fontSize, textAlign = TextAlign.Center))
        if (forecast != null) {
            Spacer(Modifier.width(8.dp))
            androidx.compose.material3.Icon(conditionIcon(forecast.condition), null, tint = color, modifier = Modifier.size(fontSize.value.dp * 0.95f))
            Spacer(Modifier.width(4.dp))
            Text(tempText(weather), color = color, maxLines = 1, style = TextStyle(fontFamily = family, fontSize = fontSize))
        }
    }
}
private fun Modifier.width(w: androidx.compose.ui.unit.Dp) = this.then(androidx.compose.ui.Modifier.width(w))
private fun Modifier.size(w: androidx.compose.ui.unit.Dp) = this.then(androidx.compose.ui.Modifier.size(w))
