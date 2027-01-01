package com.hoisly.launcher.controlcenter

/* Kaca Control Center: blur, bias di tepi, dispersi tipis, dan garis cahaya. */

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import com.hoisly.launcher.ui.glass.GlassSource
import com.hoisly.launcher.ui.glass.LocalGlassWindowOrigin
import com.hoisly.launcher.ui.glass.WallpaperBlur
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** --lg-blur tema gelap. */
private const val LG_BLUR_DP = 24f

/** --lg-fill dan --lg-fill-pressed tema gelap; putih pekat untuk tile aktif. */
internal val LgFill = Color(red = 44, green = 44, blue = 48, alpha = 128)
internal val LgFillPressed = Color(red = 90, green = 90, blue = 96, alpha = 140)
internal val LgFillActive = Color.White.copy(alpha = 0.92f)

/** Gambar layar di belakang panel, sudah diburamkan sebesar blur bawaan library. */
class LiquidBackdrop(val bitmap: Bitmap, val downscale: Float)

/** True bila pengguna memilih kaca Liquid Glass. */
val LocalCcLiquid = staticCompositionLocalOf { false }

/** Null sampai gambar layar tersedia. */
val LocalCcLiquidBackdrop = compositionLocalOf<LiquidBackdrop?> { null }

/** Siapkan latar kaca cair di thread kerja, sebelum panel ditampilkan. */
internal fun prepareLiquid(source: GlassSource?, density: Float) {
    val sharp = source?.sharp ?: return
    val downscale = source.sharpDownscale.toFloat()
    val radius = (LG_BLUR_DP * density / downscale).roundToInt().coerceAtLeast(1)
    CcWallpaperCache.liquid = source to LiquidBackdrop(WallpaperBlur.blurCopy(sharp.asAndroidBitmap(), radius), downscale)
}

/** Dibuat sekali per gambar layar, lalu dipakai bersama semua tile. */
@Composable
fun rememberLiquidBackdrop(source: GlassSource?, enabled: Boolean): LiquidBackdrop? {
    val density = LocalDensity.current.density
    val cached = CcWallpaperCache.liquid?.takeIf { enabled && it.first === source }?.second
    val result by produceState<LiquidBackdrop?>(cached, source, enabled, density) {
        if (cached != null) { value = cached; return@produceState }
        val sharp = source?.sharp
        value = if (!enabled || source == null || sharp == null) null else withContext(Dispatchers.Default) {
            runCatching {
                val downscale = source.sharpDownscale.toFloat()
                val radius = (LG_BLUR_DP * density / downscale).roundToInt().coerceAtLeast(1)
                LiquidBackdrop(WallpaperBlur.blurCopy(sharp.asAndroidBitmap(), radius), downscale)
            }.getOrNull()
        }
        val made = value
        if (source != null && made != null) CcWallpaperCache.liquid = source to made
    }
    // Pakai yang sudah disiapkan, supaya gambar lama tidak tampil satu frame pun.
    return cached ?: result
}

private const val LIQUID_LENS_AGSL = """
uniform shader backdrop;
uniform float2 size;
uniform float radius;
uniform float dp;
uniform float4 fill;

half4 main(float2 p) {
    float2 halfSize = size * 0.5;
    float2 c = p - halfSize;
    // Kapsul gendut di tengah (sama dengan bulgedPill di IosShape).
    if (radius >= min(halfSize.x, halfSize.y) * 0.98 && abs(halfSize.x - halfSize.y) > 1.0) {
        if (halfSize.y > halfSize.x) { float t = c.y / halfSize.y; c.x /= 1.0 - 0.08 * t * t; }
        else { float t = c.x / halfSize.x; c.y /= 1.0 - 0.08 * t * t; }
    }
    float2 q = abs(c) - halfSize + radius;
    float2 outer = max(q, float2(0.0));
    float inside = radius - length(outer) - min(max(q.x, q.y), 0.0);
    float2 n = (q.x > 0.0 && q.y > 0.0) ? normalize(outer + 0.001) : (q.x > q.y ? float2(1.0, 0.0) : float2(0.0, 1.0));
    n *= sign(c);

    // Seperti referensi: isi buram rata, hanya pinggir sempit yang sedikit membias.
    float band = min(8.0 * dp, min(halfSize.x, halfSize.y) * 0.3);
    float t = 1.0 - clamp(inside / band, 0.0, 1.0);
    float bend = t * t * t;
    float3 col = float3(backdrop.eval(p - n * bend * band * 0.6).rgb);

    float gray = dot(col, float3(0.213, 0.715, 0.072));
    col = mix(float3(gray), col, 1.35);
    col = mix(col, fill.rgb, fill.a * 0.75);


    // Garis tepi tajam tanpa pendar: putih di atas dan bawah, hitam di sisi kiri dan kanan.
    float lit = smoothstep(0.35, 0.9, abs(n.y));
    float side = smoothstep(0.7, 0.98, abs(n.x));
    float line = 1.0 - smoothstep(0.5 * dp, 0.9 * dp, inside);
    col = mix(col, float3(1.0), line * lit * 0.85);
    col = mix(col, float3(0.0), line * side * 0.38);

    return half4(half3(clamp(col, 0.0, 1.0)), 1.0);
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class LensPainter {
    private val shader = RuntimeShader(LIQUID_LENS_AGSL)
    private val matrix = Matrix()
    private var bitmap: Bitmap? = null
    private var input: BitmapShader? = null
    val brush = ShaderBrush(shader)

    fun update(backdrop: LiquidBackdrop, origin: Offset, width: Float, height: Float, radius: Float, dp: Float, fill: Color) {
        if (bitmap !== backdrop.bitmap) {
            bitmap = backdrop.bitmap
            input = BitmapShader(backdrop.bitmap, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP)
                .apply { filterMode = BitmapShader.FILTER_MODE_LINEAR }
        }
        val source = input ?: return
        matrix.setScale(backdrop.downscale, backdrop.downscale)
        matrix.postTranslate(-origin.x, -origin.y)
        source.setLocalMatrix(matrix)
        shader.setInputShader("backdrop", source)
        shader.setFloatUniform("size", width, height)
        shader.setFloatUniform("radius", radius)
        shader.setFloatUniform("dp", dp)
        shader.setFloatUniform("fill", fill.red, fill.green, fill.blue, fill.alpha)
    }
}

/**
 * Kaca Liquid Glass. Android 12 atau sebelum gambar layar tersedia: isi gelap polos, karena
 * tidak ada piksel yang bisa dibiaskan.
 */
fun Modifier.liquidLensGlass(shape: Shape, fill: Color): Modifier = composed {
    val backdrop = LocalCcLiquidBackdrop.current
    val windowOrigin = LocalGlassWindowOrigin.current
    var position by remember { mutableStateOf(Offset.Zero) }
    val painter = remember { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) LensPainter() else null }
    Modifier
        .onGloballyPositioned { position = it.positionInWindow() }
        .clip(shape)
        .drawWithCache {
            val corner = when (shape) {
                is com.hoisly.launcher.ui.shape.ContinuousRoundedShape -> shape.toCornerBased()
                else -> shape
            }
            val radius = if (corner is androidx.compose.foundation.shape.CornerBasedShape) {
                corner.topStart.toPx(size, this).coerceAtMost(size.minDimension / 2f)
            } else when (val outline = corner.createOutline(size, layoutDirection, this)) {
                is Outline.Rounded -> outline.roundRect.topLeftCornerRadius.x
                is Outline.Rectangle -> 0f
                else -> 22f * density
            }.coerceAtMost(size.minDimension / 2f)
            onDrawBehind {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && painter != null && backdrop != null) {
                    painter.update(backdrop, windowOrigin + position, size.width, size.height, radius, density, fill)
                    drawRect(painter.brush)
                } else {
                    drawRect(fill.copy(alpha = fill.alpha.coerceAtLeast(0.62f)))
                }
            }
        }
}

private const val CC_RIM_AGSL = """
uniform float2 size;
uniform float radius;
uniform float dp;
uniform float whiteAlpha;
uniform float blackAlpha;

half4 main(float2 p) {
    float2 halfSize = size * 0.5;
    float2 c = p - halfSize;
    float2 q = abs(c) - halfSize + radius;
    float2 outer = max(q, float2(0.0));
    float inside = radius - length(outer) - min(max(q.x, q.y), 0.0);
    float2 n = (q.x > 0.0 && q.y > 0.0) ? normalize(outer + 0.001) : (q.x > q.y ? float2(1.0, 0.0) : float2(0.0, 1.0));
    float line = (1.0 - smoothstep(0.5 * dp, 0.9 * dp, inside)) * clamp(inside + 0.5, 0.0, 1.0);
    float white = line * smoothstep(0.35, 0.9, abs(n.y)) * whiteAlpha;
    float black = line * smoothstep(0.7, 0.98, abs(n.x)) * blackAlpha;
    return half4(half3(white), white + black);
}
"""

/** Garis tepi yang sama dengan tombol utama, untuk permukaan tanpa potret layar (popup, daftar preset). */
fun Modifier.ccRim(shape: Shape, white: Float = 0.85f, black: Float = 0.38f): Modifier = drawWithCache {
    val corner = if (shape is com.hoisly.launcher.ui.shape.ContinuousRoundedShape) shape.toCornerBased() else shape
    val radius = if (corner is androidx.compose.foundation.shape.CornerBasedShape) {
        corner.topStart.toPx(size, this).coerceAtMost(size.minDimension / 2f)
    } else 22f * density
    val brush = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shader = RuntimeShader(CC_RIM_AGSL)
        shader.setFloatUniform("size", size.width, size.height)
        shader.setFloatUniform("radius", radius)
        shader.setFloatUniform("dp", density)
        shader.setFloatUniform("whiteAlpha", white)
        shader.setFloatUniform("blackAlpha", black)
        ShaderBrush(shader)
    } else null
    onDrawWithContent {
        drawContent()
        if (brush != null) drawRect(brush)
    }
}
