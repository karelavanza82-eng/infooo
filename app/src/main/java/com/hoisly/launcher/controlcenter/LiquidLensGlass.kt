package com.hoisly.launcher.controlcenter

/*
 * Port Android (AGSL) dari kaca "surface" milik Liquid-Glass (@zakisheriff/liquid-glass, MIT).
 * Semua angka di sini adalah nilai bawaan library (tema gelap). Tidak ada satu pun yang dibaca
 * dari setelan Hoisly. 1 px CSS = 1 dp.
 */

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
private const val LG_BLUR_DP = 10f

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

/** Dibuat sekali per gambar layar, lalu dipakai bersama semua tile. */
@Composable
fun rememberLiquidBackdrop(source: GlassSource?, enabled: Boolean): LiquidBackdrop? {
    val density = LocalDensity.current.density
    val result by produceState<LiquidBackdrop?>(null, source, enabled, density) {
        val sharp = source?.sharp
        value = if (!enabled || source == null || sharp == null) null else withContext(Dispatchers.Default) {
            runCatching {
                val downscale = source.sharpDownscale.toFloat()
                val radius = (LG_BLUR_DP * density / downscale).roundToInt().coerceAtLeast(1)
                LiquidBackdrop(WallpaperBlur.blurCopy(sharp.asAndroidBitmap(), radius), downscale)
            }.getOrNull()
        }
    }
    return result
}

private const val LIQUID_LENS_AGSL = """
uniform shader backdrop;
uniform float2 size;
uniform float radius;
uniform float dp;
uniform float4 fill;

half4 main(float2 p) {
    float2 hsize = size * 0.5;
    float2 c = p - hsize;
    float2 q = abs(c) - (hsize - float2(radius));
    float2 o = max(q, float2(0.0));
    float len = length(o);
    float d = radius - (len + min(max(q.x, q.y), 0.0));

    float2 n;
    if (len > 0.0) {
        n = (o / len) * sign(c);
    } else if (q.x > q.y) {
        n = float2(sign(c.x), 0.0);
    } else {
        n = float2(0.0, sign(c.y));
    }

    float shortSide = min(size.x, size.y) / dp;
    float bezel = clamp(shortSide * 0.2, 5.0, 16.0) * dp;
    float thickness = clamp(shortSide * 0.32, 8.0, 26.0) * dp;

    // Snell (ior 1.5) pada bevel squircle cembung.
    float shift = 0.0;
    if (d >= 0.0 && d < bezel) {
        float t = max(0.002, d / bezel);
        float k = 1.0 - t;
        float base = 1.0 - k * k * k * k;
        float height = pow(base, 0.25);
        float slope = k * k * k / max(0.0001, pow(base, 0.75));
        float incident = atan(slope);
        float refracted = asin(sin(incident) / 1.5);
        shift = tan(incident - refracted) * thickness * (0.35 + 0.65 * height);
    }

    float2 at = p - n * shift;
    float3 col = float3(backdrop.eval(at).rgb);
    // Dispersi tipis, hanya di bevel.
    if (shift > 0.0) {
        col.r = backdrop.eval(at - n * shift * 0.06).r;
        col.b = backdrop.eval(at + n * shift * 0.06).b;
    }
    // saturate(1.6) brightness(0.96)
    float lum = dot(col, float3(0.2126, 0.7152, 0.0722));
    col = clamp(mix(float3(lum), col, 1.6), 0.0, 1.0) * 0.96;
    col = mix(col, fill.rgb, fill.a);
    // Gradien permukaan: cahaya lembut dari atas.
    float v = clamp(p.y / size.y, 0.0, 1.0);
    col += 0.05 * (1.0 - smoothstep(0.0, 0.6, v));

    // Garis tepi tipis (--lg-edge) lalu kilau dua sudut diagonal.
    float edge = 1.0 - smoothstep(0.5 * dp, 0.5 * dp + 1.0, d);
    col = mix(col, float3(1.0), 0.09 * edge);

    float facing = -(n.x + n.y) * 0.70710678;
    float light = 0.22 + 0.78 * pow(abs(facing), 2.2) * (facing > 0.0 ? 1.0 : 0.62);
    float hair = 0.55 * dp;
    float x = (d - hair) / hair;
    float line = exp(-x * x);
    float w = d / (bezel * 0.55);
    float glow = exp(-w * w) * 0.14;
    float rim = clamp((line * 0.7 + glow) * light, 0.0, 1.0) * 0.85;
    // Pantulan tepi membawa warna latar, bukan putih polos.
    col = mix(col, clamp(col * 1.5 + 0.45, 0.0, 1.0), rim);

    return half4(half3(col), 1.0);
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
