package com.hoisly.launcher.lockscreen

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.ui.glass.GlassSource
import com.hoisly.launcher.ui.glass.LocalGlassSource
import com.hoisly.launcher.ui.glass.LocalGlassWindowOrigin
import kotlin.math.min

/** Mode jam lockscreen. [glass] false = warna solid. [blur] dan [clarity] 0..1 hanya untuk kaca. */
data class ClockMaterial(val glass: Boolean, val blur: Float, val clarity: Float)

/** null = tampilan jam bawaan tiap layar (Notification Center tidak memakai mode ini). */
internal val LocalClockMaterial = compositionLocalOf<ClockMaterial?> { null }

/** Jam dengan mode Solid atau Hoisly Liquid Glass baru. Tidak memakai shader / relief kaca jam yang lama. */
@Composable
internal fun HoislyMaterialClock(
    text: String,
    material: ClockMaterial,
    color: Color,
    modifier: Modifier,
    fontRes: Int,
    weight: Float,
    stretch: Boolean,
    lite: Boolean,
    squash: () -> Float,
) {
    val context = LocalContext.current
    val typeface = rememberClockTypeface(fontRes)
    val variable = isVariableClockFont(fontRes)
    val source = LocalGlassSource.current
    val windowOrigin = LocalGlassWindowOrigin.current
    var position by remember { mutableStateOf(Offset.Zero) }
    val latestSquash by rememberUpdatedState(squash)
    val squashStep = remember { derivedStateOf { Math.round(latestSquash() * 100f) / 100f } }
    val base = remember(text, typeface, weight) {
        if (variable) SfVar.outline(context, text, weight, 0f, 0f) else clockOutline(typeface, text, weight, false)
    }
    val barUnits = remember(typeface) { barThickness(typeface) }

    Spacer(
        modifier
            .onGloballyPositioned { position = it.positionInWindow() + windowOrigin }
            .drawWithCache {
                val q = if (variable && stretch) squashStep.value.coerceIn(0f, 1f) else 0f
                val minH = minOf(size.height, size.width * SfVar.H_MIN / 528f)
                val outline = if (variable && stretch && size.width > 0f && size.height > 0f) {
                    SfVar.outline(context, text, weight, size.width, size.height - (size.height - minH) * q)
                } else base
                val bounds = outline.second
                if (bounds.width() <= 0f || bounds.height() <= 0f || size.width <= 0f || size.height <= 0f) {
                    return@drawWithCache onDrawBehind {}
                }
                var sx = size.width / bounds.width()
                var sy = size.height / bounds.height()
                val free = stretch && !variable
                if (!free) { sx = min(sx, sy); sy = sx }
                val dx = if (free) -bounds.left * sx else (size.width - bounds.width() * sx) / 2f - bounds.left * sx
                val dy = -bounds.top * sy
                var glyph = Path(outline.first).apply {
                    transform(Matrix().apply { setScale(sx, sy); postTranslate(dx, dy) })
                }
                if (stretch && isUniformStrokeFont(fontRes)) glyph = keepBarThickness(glyph, barUnits, sx, sy, weight)

                val solidPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                // Saat jam ditarik (lite) kaca tidak dibangun ulang tiap frame.
                val glass = if (material.glass && !lite && Build.VERSION.SDK_INT >= 33 && source?.sharp != null) {
                    runCatching {
                        FreshGlass(glyph, size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1), 9.dp.toPx())
                    }.onFailure { android.util.Log.e("HoislyFreshGlass", "shader failed", it) }.getOrNull()
                } else null
                // Cadangan (Android < 13 atau wallpaper belum siap): warna tembus pandang tanpa blur.
                solidPaint.color = if (material.glass) {
                    color.copy(alpha = 0.85f - 0.60f * material.clarity).toArgb()
                } else color.toArgb()

                onDrawBehind {
                    drawIntoCanvas { c ->
                        val canvas = c.nativeCanvas
                        if (glass != null && source != null && canvas.isHardwareAccelerated && Build.VERSION.SDK_INT >= 33) {
                            canvas.drawPath(glyph, glass.paint(source, position, material, color, 1.dp.toPx()))
                        } else {
                            canvas.drawPath(glyph, solidPaint)
                        }
                    }
                }
            },
    )
}

@RequiresApi(33)
private class FreshGlass(glyph: Path, width: Int, height: Int, private val bevel: Float) {
    private val shader = RuntimeShader(FRESH_AGSL)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var bound: Bitmap? = null

    init {
        // Peta tepi: digit yang dikaburkan (setengah resolusi). Alpha 0.5 = tepi, 1 = bagian dalam.
        val map = Bitmap.createBitmap((width / 2).coerceAtLeast(1), (height / 2).coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        Canvas(map).apply {
            scale(0.5f, 0.5f)
            drawPath(glyph, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = android.graphics.Color.WHITE
                maskFilter = BlurMaskFilter(bevel, BlurMaskFilter.Blur.NORMAL)
            })
        }
        shader.setInputShader("edgeMap", BitmapShader(map, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            filterMode = BitmapShader.FILTER_MODE_LINEAR
            setLocalMatrix(Matrix().apply { setScale(2f, 2f) })
        })
        paint.shader = shader
    }

    fun paint(source: GlassSource, origin: Offset, material: ClockMaterial, color: Color, density: Float): Paint {
        val sharp = source.sharp!!.asAndroidBitmap()
        if (sharp !== bound) {
            shader.setInputShader("wallpaper", BitmapShader(sharp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                filterMode = BitmapShader.FILTER_MODE_LINEAR
            })
            bound = sharp
        }
        shader.setFloatUniform("imageScale", 1f / source.sharpDownscale)
        shader.setFloatUniform("origin", origin.x, origin.y)
        shader.setFloatUniform("radius", material.blur.coerceIn(0f, 1f) * 30f * density)
        shader.setFloatUniform("veil", 0.82f - 0.78f * material.clarity.coerceIn(0f, 1f))
        shader.setFloatUniform("bevel", bevel)
        shader.setFloatUniform("tint", color.red, color.green, color.blue)
        return paint
    }
}

private const val FRESH_AGSL = """
uniform shader wallpaper;
uniform shader edgeMap;
uniform float imageScale;
uniform float2 origin;
uniform float radius;
uniform float veil;
uniform float bevel;
uniform float3 tint;

float inside(float2 p) { return edgeMap.eval(p).a; }

half4 main(float2 p) {
    float depth = clamp((inside(p) - 0.5) * 2.0, 0.0, 1.0);
    float2 slope = float2(
        inside(p + float2(3.0, 0.0)) - inside(p - float2(3.0, 0.0)),
        inside(p + float2(0.0, 3.0)) - inside(p - float2(0.0, 3.0)));
    float len = length(slope);
    float2 n = len > 0.001 ? -slope / len : float2(0.0, 0.0);
    float edge = 1.0 - smoothstep(0.0, 0.85, depth);

    // Lensa: tepi digit menarik gambar dari dalam.
    float2 at = (origin + p - n * edge * edge * bevel * 1.6) * imageScale;

    // Blur spiral 32 titik; radius 0 = wallpaper tajam.
    float3 sum = wallpaper.eval(at).rgb;
    float total = 1.0;
    float jitter = fract(sin(dot(p, float2(12.9898, 78.233))) * 43758.5453) * 6.2832;
    for (int i = 1; i < 32; i++) {
        float t = float(i) / 32.0;
        float a = float(i) * 2.39996 + jitter * 0.15;
        float w = 1.0 - 0.6 * t;
        sum += wallpaper.eval(at + float2(cos(a), sin(a)) * sqrt(t) * radius * imageScale).rgb * w;
        total += w;
    }
    float3 col = sum / total;
    col = mix(col, tint, veil);

    float2 light = float2(-0.6, -0.8);
    float facing = dot(n, light);
    float shine = pow(max(facing, 0.0), 2.0) + 0.55 * pow(max(-facing, 0.0), 2.0);
    float rim = 1.0 - smoothstep(0.0, 0.35, depth);
    col = mix(col, float3(1.0), clamp(rim * (0.18 + 0.72 * shine) + edge * 0.06, 0.0, 1.0));
    return half4(half3(clamp(col, 0.0, 1.0)), 1.0);
}
"""
