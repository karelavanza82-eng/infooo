package com.hoisly.launcher.lockscreen

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import com.hoisly.launcher.ui.glass.LocalGlassStyle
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
 * given box (as large as fits, centred horizontally, hanging from the top). The actual digit
 * outlines clip Hiosly's shared Liquid/Frosted glass renderer, so the numerals refract the wallpaper
 * themselves without a rectangular plate. [brightness] adjusts the glass tint strength.
 *
 * The digits are drawn from their real outlines (Paint.getTextPath) so the ink — not the font's
 * line box — fills the box: no empty font padding above or below the numbers.
 */
@Composable
fun GlassClock(
    text: String,
    brightness: Float,
    modifier: Modifier = Modifier,
    fontRes: Int = R.font.hoisly_lock_clock,
    tint: Color = Color.White,
) {
    val context = LocalContext.current
    val typeface = remember(fontRes) {
        runCatching { ResourcesCompat.getFont(context, fontRes) }.getOrNull()
            ?: android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
    }
    val outline = remember(text, typeface) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = 1000f
        }
        val path = Path()
        paint.getTextPath(text, 0, text.length, 0f, 0f, path)
        val bounds = RectF()
        @Suppress("DEPRECATION")
        path.computeBounds(bounds, true)
        path to bounds
    }
    val b = brightness.coerceIn(0f, 1f)
    // The glass renderer's rim/lens belongs to the BOX around the digits. Where the ink touches the box it would
    // show up as a hard line on the numerals, so inside the clock the rim and refraction are switched off.
    val style = LocalGlassStyle.current
    CompositionLocalProvider(LocalGlassStyle provides style.copy(edge = false, refraction = 0f)) {
        Spacer(
            modifier
                // Clip the shared renderer from the outside, so its glass pixels (not just its
                // child content) are restricted to the actual digit outlines.
                .drawWithCache {
                    val bounds = outline.second
                    if (bounds.width() <= 0f || bounds.height() <= 0f || size.width <= 0f || size.height <= 0f) {
                        return@drawWithCache onDrawWithContent { drawContent() }
                    }
                    val scale = min(size.width / bounds.width(), size.height / bounds.height())
                    val dx = (size.width - bounds.width() * scale) / 2f - bounds.left * scale
                    val dy = -bounds.top * scale
                    val path = Path(outline.first).apply {
                        transform(Matrix().apply { setScale(scale, scale); postTranslate(dx, dy) })
                    }.asComposePath()
                    onDrawWithContent {
                        clipPath(path) {
                            this@onDrawWithContent.drawContent()
                            // 1) Glass body: the whole numeral is a solid, slightly milky glass slab that
                            //    is brighter at the top and clearer at the bottom. No line anywhere.
                            drawPath(
                                path,
                                Brush.verticalGradient(
                                    0f to Color.White.copy(alpha = lerp(0.26f, 0.42f, b)),
                                    0.5f to Color.White.copy(alpha = lerp(0.14f, 0.24f, b)),
                                    1f to Color.White.copy(alpha = lerp(0.08f, 0.16f, b)),
                                ),
                            )
                            // 2) Thickness: a SOFT light that fades inwards from the edge (stacked strokes of
                            //    growing width and falling alpha; the clip keeps only the inner half). It reads as
                            //    glass depth, not as an outline.
                            val glow = floatArrayOf(2f, 4f, 7f, 11f, 16f)
                            for (w in glow) {
                                drawPath(
                                    path,
                                    Brush.verticalGradient(
                                        0f to Color.White.copy(alpha = 0.075f),
                                        0.6f to Color.White.copy(alpha = 0.035f),
                                        1f to Color.White.copy(alpha = 0.06f),
                                    ),
                                    style = Stroke(width = w.dp.toPx()),
                                )
                            }
                            // 3) A broad diagonal sheen across the digits, like light running over a glass pane.
                            drawRect(
                                Brush.linearGradient(
                                    0f to Color.Transparent,
                                    0.38f to Color.White.copy(alpha = 0.10f),
                                    0.5f to Color.White.copy(alpha = 0.16f),
                                    0.62f to Color.White.copy(alpha = 0.05f),
                                    1f to Color.Transparent,
                                    start = androidx.compose.ui.geometry.Offset(0f, 0f),
                                    end = androidx.compose.ui.geometry.Offset(size.width, size.height),
                                ),
                            )
                        }
                        // Intentionally NO outer hairline and NO hard inner stroke: the numerals are glass, not outlined.
                    }
                }
                // The numerals themselves are transparent liquid lenses: no rectangular glass
                // plate and no font-only gradient is drawn around them.
                .glass(RoundedCornerShape(1.dp), tint = tint.copy(alpha = lerp(0.06f, 0.20f, b))),
        )
    }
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
