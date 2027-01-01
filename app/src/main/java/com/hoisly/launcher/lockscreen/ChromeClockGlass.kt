package com.hoisly.launcher.lockscreen

import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import com.hoisly.launcher.ui.glass.GlassSource

/** Kaca mode Sedang: kaca cair terang, warna wallpaper tembus, pantulan halus dan tepi putih tipis. Satu shader dipakai ulang. */
@RequiresApi(33)
internal class ChromeClockGlass {
    private val shader = RuntimeShader(AGSL)
    private val paint = Paint().apply { shader = this@ChromeClockGlass.shader }
    private var bevel = 1f

    fun setHeight(hm: GlassHeight) {
        val s = BitmapShader(hm.bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        s.filterMode = BitmapShader.FILTER_MODE_LINEAR
        s.setLocalMatrix(Matrix().apply { setScale(1f / hm.ds, 1f / hm.ds); preTranslate(-hm.pad.toFloat(), -hm.pad.toFloat()) })
        shader.setInputShader("heightMap", s)
        bevel = hm.bevel
    }

    fun draw(canvas: android.graphics.Canvas, source: GlassSource, origin: Offset, w: Float, h: Float, dp: Float, r: Float, g: Float, b: Float, a: Float) {
        val sharp = source.sharp?.asAndroidBitmap() ?: return
        shader.setInputShader("sharpImage", BitmapShader(sharp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR })
        shader.setFloatUniform("imageScale", 1f / source.sharpDownscale)
        shader.setFloatUniform("origin", origin.x, origin.y)
        shader.setFloatUniform("box", w, h)
        shader.setFloatUniform("bevel", bevel)
        shader.setFloatUniform("dp", dp)
        shader.setFloatUniform("slopeStep", LiquidClock.SLOPE_STEP * 2.5f)
        shader.setFloatUniform("tint", r, g, b, a)
        canvas.drawRect(0f, 0f, w, h, paint)
    }

    private companion object {
        const val AGSL = """
uniform shader sharpImage;
uniform shader heightMap;
uniform float imageScale;
uniform float2 origin;
uniform float2 box;
uniform float bevel;
uniform float dp;
uniform float slopeStep;
uniform float4 tint;

float heightAt(float2 p) { return heightMap.eval(p).a; }
float band(float u, float at, float wide) { float d = (u - at) / wide; return exp(-d * d); }

half4 main(float2 p) {
    float h = heightAt(p);
    if (h < 0.01) { return half4(0.0); }
    float depth = max((h - 0.5) * 2.0 * bevel, 0.0);
    float2 s = float2(
        heightAt(p + float2(slopeStep, 0.0)) - heightAt(p - float2(slopeStep, 0.0)),
        heightAt(p + float2(0.0, slopeStep)) - heightAt(p - float2(0.0, slopeStep)));
    float2 n = length(s) > 0.0005 ? -normalize(s) : float2(0.0);
    float e = 1.0 - clamp(depth / bevel, 0.0, 1.0);
    float2 q = origin + p - n * (bevel * 0.9 * e * e);
    float3 sum = sharpImage.eval(q * imageScale).rgb * 2.0;
    for (int i = 0; i < 8; i++) {
        float a = float(i) * 0.7854;
        sum += sharpImage.eval((q + float2(cos(a), sin(a)) * 2.5 * dp) * imageScale).rgb;
    }
    // Warna wallpaper tetap tembus (tidak abu gelap), hanya sedikit buram dan terang.
    float3 c = mix(sum / 10.0, float3(1.0), 0.24);
    float u = p.x / box.x;
    float v = p.y / box.y;
    float x = u + 0.012 * sin(v * 7.0);
    float shine = 0.30 * band(x, 0.22, 0.08) + 0.68 * band(x, 0.455, 0.055) + 0.86 * band(x, 0.665, 0.06)
        + 0.92 * band(x, 0.775, 0.038) * (1.0 - 0.75 * smoothstep(0.1, 0.75, v));
    shine = clamp(shine * (0.8 + 0.2 * sin(v * 9.0 + u * 5.0)), 0.0, 1.0);
    c = 1.0 - (1.0 - c) * (1.0 - shine * 0.35);
    float inner = (depth - 2.6 * dp) / (1.2 * dp);
    c *= 1.0 - 0.12 * exp(-inner * inner);
    float line = 1.0 - smoothstep(0.7 * dp, 1.6 * dp, depth);
    c = mix(c, float3(1.0), line * (0.30 + 0.55 * abs(n.x)));
    c = mix(c, clamp(c * tint.rgb * 1.7, 0.0, 1.0), tint.a);
    return half4(half3(c), 1.0);
}
"""
    }
}
