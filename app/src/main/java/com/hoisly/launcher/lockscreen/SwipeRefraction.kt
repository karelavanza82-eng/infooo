package com.hoisly.launcher.lockscreen

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer

/** Kekuatan bias yang disetujui di simulasi (slider 27%). */
private const val STRENGTH = 0.27f

private const val SRC = """
uniform shader img;
uniform float2 size;
uniform float edge;
uniform float radius;
uniform float time;
uniform float rf;
half4 main(float2 p) {
    float k = size.x / 540.0;
    float sx = min(p.x, size.x - p.x);
    float c = max(radius - sx, 0.0);
    float y = edge - (radius - sqrt(max(radius * radius - c * c, 0.0)));
    float d = y - p.y;
    if (d < 0.0) return img.eval(p);
    float e = pow(1.0 - clamp(d / ((80.0 + 14.0 * sin(p.x / k * 0.022 + time * 2.6)) * k), 0.0, 1.0), 2.2);
    float w = (56.0 + 18.0 * sin(p.y / k * 0.016 - time * 3.0 + step(size.x * 0.5, p.x) * 2.0)) * k;
    float side = pow(1.0 - clamp(sx / w, 0.0, 1.0), 2.2);
    float2 off = float2((p.x < size.x * 0.5 ? 1.0 : -1.0) * side * min(rf * 10.0, 1.0), -e * rf) * 180.0 * k;
    float2 s = clamp(p + off, float2(0.5), size - 0.5);
    float2 a = clamp(s + off * 0.09, float2(0.5), size - 0.5);
    float2 b = clamp(s - off * 0.09, float2(0.5), size - 0.5);
    half4 col = half4(img.eval(a).r, img.eval(s).g, img.eval(b).b, img.eval(s).a);
    col.rgb += half3(1.0, 0.9, 0.8) * half(max(e, side) * 0.04);
    return col;
}
"""

/** Pembiasan tajam di tepi bawah, kiri, dan kanan saat digeser (Android 13+). Hanya untuk wallpaper, bukan tombol. */
internal fun Modifier.swipeRefraction(lift: () -> Float, maxCornerPx: Float): Modifier =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) refract33(lift, maxCornerPx) else this

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun Modifier.refract33(lift: () -> Float, maxCornerPx: Float): Modifier = composed {
    val shader = remember { RuntimeShader(SRC) }
    val time = remember { mutableFloatStateOf(0f) }
    val active by remember { derivedStateOf { lift() > 1f } }
    LaunchedEffect(active) {
        while (active) withFrameNanos { time.floatValue = ((it / 1_000_000L) % 600_000L) / 1000f }
    }
    graphicsLayer {
        val up = lift()
        renderEffect = if (up > 1f) {
            shader.setFloatUniform("size", size.width, size.height)
            shader.setFloatUniform("edge", size.height - up)
            shader.setFloatUniform("radius", (up * 1.4f).coerceIn(0f, maxCornerPx))
            shader.setFloatUniform("time", time.floatValue)
            // Muncul halus di awal geseran supaya tidak meloncat.
            shader.setFloatUniform("rf", STRENGTH * (up / (size.height * 0.05f)).coerceIn(0f, 1f))
            RenderEffect.createRuntimeShaderEffect(shader, "img").asComposeRenderEffect()
        } else null
    }
}
