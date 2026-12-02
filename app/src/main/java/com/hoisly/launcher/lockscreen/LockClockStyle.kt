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

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
//  CLOCK FONT MODELS
//  Tiap ClockFontModel mewakili satu gaya font jam yang bisa dipilih user.
//  fontRes = R.font.xxx yang sudah ada di /res/font/ atau tambahan baru.
//  Jika fontRes null, fallback ke typeface bawaan Android yang terdekat.
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

enum class ClockFontModel(
    val id: String,
    val label: String,
    val category: String,
    /** R.font.xxx — null = pakai systemFallback */
    val fontRes: Int?,
    /** android.graphics.Typeface string untuk fallback jika fontRes null */
    val systemFallback: String = "sans-serif-condensed",
) {
    // ── MODEL BAWAAN (font sudah ada di project) ─────────────────────────────
    IOS_GLASS(
        "ios_glass", "iOS Glass", "iOS",
        R.font.hoisly_lock_clock,
    ),
    ROTHEFIGHT(
        "rothefight", "Rothe Fight", "Grafiti / Street",
        R.font.lock_rothefight,
    ),
    DISCLAIMER(
        "disclaimer", "Disclaimer", "Tebal / Rounded",
        R.font.lock_disclaimer,
    ),
    HYWENHEI(
        "hywenhei", "HY Wen Hei", "Han / Bold",
        R.font.lock_hywenhei,
    ),
    SF_UI(
        "sf_ui", "SF Pro", "iOS Classic",
        R.font.lock_sf_ui,
    ),

    // ── MODEL BARU — font file harus ditambahkan ke res/font/ ───────────────
    // Instruksi: download font gratis OFL, letakkan di
    //   app/src/main/res/font/<nama>.ttf  lalu uncomment fontRes di bawah.

    /** Permanent Marker — style marker/grafiti spontan */
    MARKER(
        "marker", "Marker", "Grafiti / Hand",
        null, // R.font.lock_marker   ← uncomment setelah tambah font
        systemFallback = "casual",
    ),
    /** Boogaloo — bulat, fun, retro poster */
    BOOGALOO(
        "boogaloo", "Boogaloo", "Retro Poster",
        null, // R.font.lock_boogaloo
        systemFallback = "sans-serif-condensed",
    ),
    /** Bebas Neue — kapital condense, street/banner */
    BEBAS(
        "bebas", "Bebas Neue", "Street / Kapital",
        null, // R.font.lock_bebas
        systemFallback = "sans-serif-condensed",
    ),
    /** Righteous — retro geometric */
    RIGHTEOUS(
        "righteous", "Righteous", "Retro Geo",
        null, // R.font.lock_righteous
        systemFallback = "sans-serif",
    ),
    /** VT323 — pixel/retro game */
    PIXEL(
        "pixel", "Pixel", "Game / Retro",
        null, // R.font.lock_pixel
        systemFallback = "monospace",
    ),
    /** Lobster — script dekoratif */
    LOBSTER(
        "lobster", "Lobster", "Script",
        null, // R.font.lock_lobster
        systemFallback = "serif",
    ),
    /** Teko — ramping tebal, sport */
    TEKO(
        "teko", "Teko", "Sport",
        null, // R.font.lock_teko
        systemFallback = "sans-serif-condensed",
    );

    companion object {
        fun from(id: String): ClockFontModel =
            values().firstOrNull { it.id == id } ?: IOS_GLASS
    }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
//  CLOCK RENDER STYLE
//  Menentukan cara jam digambar di atas wallpaper.
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

enum class ClockRenderStyle(val id: String, val label: String, val hint: String) {
    GLASS(
        "glass", "Glass / Frosted",
        "Transparan berkilau (default iOS)",
    ),
    SOLID(
        "solid", "Solid",
        "Warna penuh, opaque",
    ),
    OUTLINE(
        "outline", "Outline",
        "Hanya tepi, tengah transparan",
    ),
    GRADIENT(
        "gradient", "Gradient",
        "Warna atas–bawah bisa diatur",
    ),
    NEON(
        "neon", "Neon Glow",
        "Warna neon dengan cahaya menyebar",
    ),
    SHADOW(
        "shadow", "Drop Shadow",
        "Solid + bayangan tebal di bawah",
    ),
    BEVEL(
        "bevel", "Bevel 3D",
        "Efek timbul dengan highlight dan bayangan",
    );

    companion object {
        fun from(id: String): ClockRenderStyle =
            values().firstOrNull { it.id == id } ?: GLASS
    }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
//  CLOCK COLOR PRESET
//  Warna siap pakai; user bisa juga pilih warna custom lewat ColorPicker.
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

enum class ClockColorPreset(
    val id: String,
    val label: String,
    val primary: Color,
    val secondary: Color = primary,
) {
    WHITE("white", "Putih", Color.White),
    ICE("ice", "Ice Blue", Color(0xFFBFD9FF)),
    LAVENDER("lavender", "Lavender", Color(0xFFC9D2FF)),
    GOLD("gold", "Gold", Color(0xFFF9C942), Color(0xFFC79A33)),
    ROSE("rose", "Rose Gold", Color(0xFFFFB3C6), Color(0xFFE07090)),
    CYAN("cyan", "Cyan Neon", Color(0xFF00FFF5)),
    GREEN("green", "Matrix Green", Color(0xFF39FF14)),
    ORANGE("orange", "Orange Flame", Color(0xFFFF6B00), Color(0xFFFFCB00)),
    PURPLE("purple", "Purple Neon", Color(0xFFBF00FF), Color(0xFF7000FF)),
    RED("red", "Blood Red", Color(0xFFFF2D55)),
    CUSTOM("custom", "Custom…", Color.White);   // warna custom diambil dari prefs

    companion object {
        fun from(id: String): ClockColorPreset =
            values().firstOrNull { it.id == id } ?: WHITE
    }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
//  STYLED CLOCK COMPOSABLE
//  Menggantikan GlassClock lama; mendukung semua kombinasi model/render/warna.
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

@Composable
fun StyledClock(
    text: String,
    fontModel: ClockFontModel,
    renderStyle: ClockRenderStyle,
    primaryColor: Color,
    secondaryColor: Color,
    /** 0–1; dipakai untuk Glass dan efek berbasis opacity */
    brightness: Float,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    val typeface = remember(fontModel) {
        fontModel.fontRes?.let { res ->
            runCatching { ResourcesCompat.getFont(context, res) }.getOrNull()
        } ?: android.graphics.Typeface.create(
            fontModel.systemFallback,
            android.graphics.Typeface.BOLD,
        )
    }

    val (sourcePath, bounds) = remember(text, typeface) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = 1000f
        }
        val path = Path()
        paint.getTextPath(text, 0, text.length, 0f, 0f, path)
        val b = RectF()
        @Suppress("DEPRECATION")
        path.computeBounds(b, true)
        path to b
    }

    val b = brightness.coerceIn(0f, 1f)

    Spacer(
        modifier.drawWithCache {
            if (bounds.width() <= 0f || bounds.height() <= 0f ||
                size.width <= 0f || size.height <= 0f
            ) {
                return@drawWithCache onDrawBehind { }
            }
            val scale = min(size.width / bounds.width(), size.height / bounds.height())
            val dx = (size.width - bounds.width() * scale) / 2f - bounds.left * scale
            val dy = -bounds.top * scale
            val path = Path(sourcePath).apply {
                transform(Matrix().apply {
                    setScale(scale, scale)
                    postTranslate(dx, dy)
                })
            }.asComposePath()

            val top = 0f
            val bottom = bounds.height() * scale
            val rimW = 1.6.dp.toPx()
            val bevelOff = 1.2.dp.toPx()

            onDrawBehind {
                when (renderStyle) {

                    ClockRenderStyle.GLASS -> {
                        // Sama persis dengan GlassClock lama
                        val fillTop = lerpF(0.08f, 0.96f, b)
                        val fillBottom = lerpF(0.02f, 0.90f, b * b)
                        val rim = lerpF(0.50f, 1f, b)
                        val fill = Brush.verticalGradient(
                            0f to primaryColor.copy(alpha = fillTop),
                            0.55f to primaryColor.copy(alpha = (fillTop + fillBottom) / 2f),
                            1f to primaryColor.copy(alpha = fillBottom),
                            startY = top, endY = bottom,
                        )
                        val rimBrush = Brush.verticalGradient(
                            0f to primaryColor.copy(alpha = rim),
                            0.5f to primaryColor.copy(alpha = rim * 0.45f),
                            1f to primaryColor.copy(alpha = rim * 0.85f),
                            startY = top, endY = bottom,
                        )
                        val shade = Color.Black.copy(alpha = 0.10f * (1f - b))
                        translate(top = bevelOff) { drawPath(path, shade, style = Stroke(rimW)) }
                        drawPath(path, fill)
                        translate(top = -bevelOff) {
                            drawPath(path, primaryColor.copy(alpha = rim * 0.35f), style = Stroke(rimW * 0.8f, join = StrokeJoin.Round))
                        }
                        drawPath(path, rimBrush, style = Stroke(rimW, join = StrokeJoin.Round))
                    }

                    ClockRenderStyle.SOLID -> {
                        val alpha = lerpF(0.60f, 1f, b)
                        drawPath(path, primaryColor.copy(alpha = alpha))
                    }

                    ClockRenderStyle.OUTLINE -> {
                        val strokeW = lerpF(2.dp.toPx(), 4.dp.toPx(), b)
                        drawPath(path, primaryColor.copy(alpha = lerpF(0.6f, 1f, b)),
                            style = Stroke(strokeW, join = StrokeJoin.Round))
                    }

                    ClockRenderStyle.GRADIENT -> {
                        val alpha = lerpF(0.75f, 1f, b)
                        val grad = Brush.verticalGradient(
                            listOf(primaryColor.copy(alpha = alpha), secondaryColor.copy(alpha = alpha)),
                            startY = top, endY = bottom,
                        )
                        drawPath(path, grad)
                    }

                    ClockRenderStyle.NEON -> {
                        // Glow layers: beberapa stroke semakin lebar semakin buram
                        val glowAlpha = lerpF(0.35f, 0.80f, b)
                        for (i in 4 downTo 1) {
                            val w = rimW * (2f + i * 2.5f)
                            val a = glowAlpha / (i * 1.4f)
                            drawPath(path, primaryColor.copy(alpha = a), style = Stroke(w, join = StrokeJoin.Round))
                        }
                        // Core bright fill
                        drawPath(path, primaryColor.copy(alpha = lerpF(0.85f, 1f, b)))
                        // Inner white sparkle
                        val sparkle = Brush.verticalGradient(
                            0f to Color.White.copy(alpha = 0.6f * b),
                            0.4f to Color.White.copy(alpha = 0.0f),
                            startY = top, endY = bottom,
                        )
                        drawPath(path, sparkle)
                    }

                    ClockRenderStyle.SHADOW -> {
                        // Shadow (versetzt nach unten/rechts)
                        val shadowColor = Color.Black.copy(alpha = 0.55f * b)
                        translate(left = 3.dp.toPx(), top = 4.dp.toPx()) {
                            drawPath(path, shadowColor)
                        }
                        // Fill
                        drawPath(path, primaryColor.copy(alpha = lerpF(0.80f, 1f, b)))
                    }

                    ClockRenderStyle.BEVEL -> {
                        // Bevel: dark bottom-right, light top-left edges
                        val alpha = lerpF(0.75f, 1f, b)
                        // Dark bevel
                        translate(left = 1.5.dp.toPx(), top = 2.dp.toPx()) {
                            drawPath(path, Color.Black.copy(alpha = 0.4f * b), style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
                        }
                        // Fill gradient (lit from top-left)
                        val fillGrad = Brush.linearGradient(
                            0f to primaryColor.copy(alpha = alpha),
                            1f to secondaryColor.copy(alpha = alpha * 0.7f),
                        )
                        drawPath(path, fillGrad)
                        // Light bevel top-left
                        translate(left = -1.dp.toPx(), top = -1.dp.toPx()) {
                            drawPath(path, Color.White.copy(alpha = 0.35f * b), style = Stroke(rimW * 0.9f, join = StrokeJoin.Round))
                        }
                    }
                }
            }
        },
    )
}

private fun lerpF(a: Float, b: Float, t: Float) = a + (b - a) * t

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
//  Backward-compat: GlassClock lama tetap ada tapi delegasi ke StyledClock
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

/** Legacy wrapper – dipakai oleh preset lama dan BoldClockWidget yang belum dimigrasikan. */
@Composable
fun GlassClock(
    text: String,
    brightness: Float,
    modifier: Modifier = Modifier,
    fontRes: Int = R.font.hoisly_lock_clock,
    tint: Color = Color.White,
) {
    val model = ClockFontModel.values().firstOrNull { it.fontRes == fontRes }
        ?: ClockFontModel.IOS_GLASS
    StyledClock(
        text = text,
        fontModel = model,
        renderStyle = ClockRenderStyle.GLASS,
        primaryColor = tint,
        secondaryColor = tint,
        brightness = brightness,
        modifier = modifier,
    )
}

/** SF Pro Rounded – tanggal di atas jam */
val LockRoundedFont = FontFamily(Font(R.font.hoisly_lock_date))

/** Tanggal di lock screen */
@Composable
fun LockDate(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier,
        color = Color.White.copy(alpha = 0.74f),
        style = TextStyle(
            fontFamily = LockRoundedFont,
            fontSize = 20.sp,
            textAlign = TextAlign.Center,
        ),
        maxLines = 1,
    )
}
