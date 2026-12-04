package com.hoisly.launcher.lockscreen

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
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
 * given box (as large as fits, centred horizontally, hanging from the top), drawn as frosted glass:
 * a see-through white fill fading downward plus a bright rim, exactly like the preset's layered
 * "JAM IOS GLASS" komponent. [brightness] 0 = almost invisible glass, 1 = bright solid white.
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
    Spacer(
        modifier.drawWithCache {
            val (source, bounds) = outline
            if (bounds.width() <= 0f || bounds.height() <= 0f || size.width <= 0f || size.height <= 0f) {
                return@drawWithCache onDrawBehind { }
            }
            val scale = min(size.width / bounds.width(), size.height / bounds.height())
            val dx = (size.width - bounds.width() * scale) / 2f - bounds.left * scale
            val dy = -bounds.top * scale
            val path = Path(source).apply { transform(Matrix().apply { setScale(scale, scale); postTranslate(dx, dy) }) }.asComposePath()
            val top = 0f
            val bottom = bounds.height() * scale

            val fillTop = lerp(0.08f, 0.96f, b)
            val fillBottom = lerp(0.02f, 0.90f, b * b)
            val rim = lerp(0.50f, 1f, b)
            val fill = Brush.verticalGradient(
                0f to tint.copy(alpha = fillTop),
                0.55f to tint.copy(alpha = (fillTop + fillBottom) / 2f),
                1f to tint.copy(alpha = fillBottom),
                startY = top, endY = bottom,
            )
            val rimBrush = Brush.verticalGradient(
                0f to tint.copy(alpha = rim),
                0.5f to tint.copy(alpha = rim * 0.45f),
                1f to tint.copy(alpha = rim * 0.85f),
                startY = top, endY = bottom,
            )
            val rimWidth = 1.6.dp.toPx()
            val bevel = 1.2.dp.toPx()
            val shade = Color.Black.copy(alpha = 0.10f * (1f - b))
            onDrawBehind {
                // Faint shadow edge below, so the glass still reads on very bright wallpapers.
                translate(top = bevel) { drawPath(path, shade, style = Stroke(rimWidth)) }
                drawPath(path, fill)
                // Bevel highlight (the preset's offset layers): a thin bright sliver along the top edges.
                translate(top = -bevel) {
                    drawPath(path, tint.copy(alpha = rim * 0.35f), style = Stroke(rimWidth * 0.8f, join = StrokeJoin.Round))
                }
                drawPath(path, rimBrush, style = Stroke(rimWidth, join = StrokeJoin.Round))
            }
        },
    )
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
