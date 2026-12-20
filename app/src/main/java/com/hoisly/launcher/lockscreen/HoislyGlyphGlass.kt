package com.hoisly.launcher.lockscreen

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import com.hoisly.launcher.ui.glass.GlassSource
import com.hoisly.launcher.ui.glass.WallpaperBlur
import com.hoisly.launcher.ui.theme.LiquidGlassTokens
import kotlin.math.cos
import kotlin.math.sin

/**
 * Jam lockscreen yang digambar dengan rumus Liquid Glass Hoisly (ui/glass/LiquidGlassShader.kt), bukan shader jam sendiri.
 *
 * Bedanya dengan shader Hoisly untuk kotak: jarak ke tepi dan arah tepi (normal) tidak dihitung dari persegi
 * bersudut, tapi dari height map digit ([GlassHeight]). Selebihnya SAMA:
 *  - badan = campuran wallpaper tajam dan wallpaper ber-blur, rasionya dari slider blur global (kurva yang sama),
 *  - tepi membiaskan wallpaper ke dalam (bevel + sedikit aberasi kromatik) dan memudar saat blur naik,
 *  - tint nada Hoisly (glassTone), sorot spekular mengikuti arah cahaya (LocalGlassLight).
 */
@RequiresApi(33)
internal class HoislyGlyphGlass(private val hm: GlassHeight) {
    private val shader = RuntimeShader(AGSL)
    private val paint = Paint()
    private var boundSharp: Bitmap? = null
    private var boundBody: Bitmap? = null

    init {
        val heights = BitmapShader(hm.bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        heights.filterMode = BitmapShader.FILTER_MODE_LINEAR
        // Pixel bitmap -> pixel kotak jam: (x - pad) / ds, sama seperti LiquidClock.
        heights.setLocalMatrix(Matrix().apply { setScale(1f / hm.ds, 1f / hm.ds); preTranslate(-hm.pad.toFloat(), -hm.pad.toFloat()) })
        shader.setInputShader("heightMap", heights)
        paint.shader = shader
    }

    /** Isi per gambar. [tint] = RGBA lurus, [rimStrength] = kekuatan sorot tepi (0 = mati). */
    class Params(
        var blur: Float = 0.65f,
        var origin: Offset = Offset.Zero,
        var refractionPx: Float = 0f,
        var tintR: Float = 1f, var tintG: Float = 1f, var tintB: Float = 1f, var tintA: Float = 0f,
        var rimStrength: Float = 1f,
        var lightAngle: Float = 0f,
    )

    /** Menggambar kaca di seluruh kotak; panggil di dalam aaClip supaya hanya digit yang terlihat. false = tidak bisa digambar. */
    fun draw(scope: DrawScope, source: GlassSource, p: Params): Boolean {
        val sharp = source.sharp?.asAndroidBitmap() ?: return false
        val body = source.body?.asAndroidBitmap() ?: return false
        if (sharp !== boundSharp) {
            shader.setInputShader("sharpImage", imageShader(sharp))
            boundSharp = sharp
        }
        if (body !== boundBody) {
            shader.setInputShader("bodyImage", imageShader(body))
            boundBody = body
        }
        shader.setFloatUniform("imageScale", 1f / source.sharpDownscale)
        shader.setFloatUniform("blurStrength", p.blur.coerceIn(0f, 1f))
        shader.setFloatUniform(
            "optics",
            LiquidGlassTokens.Aberration, LiquidGlassTokens.EdgeClarity, WallpaperBlur.SATURATION,
            LiquidGlassTokens.RimGlow / LiquidGlassTokens.HighlightStrength,
        )
        with(scope) {
            shader.setFloatUniform(
                "specular",
                // Clock digits: wider rim, less ambient (not every edge lit), steeper falloff (reflection only where the light hits, spaced).
                LiquidGlassTokens.HighlightWidth.toPx() * 2.2f, 0.45f,
                0.03f, LiquidGlassTokens.SpecularFalloff * 1.6f,
            )
        }
        shader.setFloatUniform("origin", p.origin.x, p.origin.y)
        shader.setFloatUniform("lens", hm.bevel, p.refractionPx)
        shader.setFloatUniform("slopeStep", LiquidClock.SLOPE_STEP)
        shader.setFloatUniform("tint", p.tintR, p.tintG, p.tintB, p.tintA)
        shader.setFloatUniform("rimColor", 1f, 1f, 1f, p.rimStrength)
        val angle = LIGHT_BASE + p.lightAngle
        shader.setFloatUniform("lightDir", sin(angle), -cos(angle))
        scope.drawIntoCanvas { it.nativeCanvas.drawRect(0f, 0f, scope.size.width, scope.size.height, paint) }
        return true
    }

    private fun imageShader(bitmap: Bitmap): BitmapShader =
        BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR }

    companion object {
        private val LIGHT_BASE: Float = Math.toRadians(LiquidGlassTokens.LightBaseDegrees.toDouble()).toFloat()

        /** Lebar bevel digit (dp): setara tepi tombol Hoisly. Dipangkas otomatis bila goresan digit lebih tipis. */
        const val BEVEL_DP = 10f

        private const val AGSL = """
uniform shader sharpImage;
uniform shader bodyImage;
uniform shader heightMap;
uniform float imageScale;
uniform float blurStrength;
uniform float4 optics;       // aberration, edge clarity, saturation, bevel glow ratio
uniform float4 specular;     // rim width px, reflex ratio, ambient share, falloff
uniform float2 origin;       // top-left of the clock box in the window
uniform float2 lens;         // bevel width px, inward refraction px
uniform float slopeStep;
uniform float4 tint;
uniform float4 rimColor;
uniform float2 lightDir;

float heightAt(float2 p) { return heightMap.eval(p).a; }

half4 main(float2 fragCoord) {
    float h = heightAt(fragCoord);
    if (h < 0.01) { return half4(0.0, 0.0, 0.0, 0.0); }
    // Same slider curve as the Hoisly glass shader.
    float bs = clamp(blurStrength, 0.0, 1.0);
    float s = 1.0 - (1.0 - bs) * (1.0 - bs);

    float depth = max((h - 0.5) * 2.0 * lens.x, 0.0);
    float2 slope = float2(
        heightAt(fragCoord + float2(slopeStep, 0.0)) - heightAt(fragCoord - float2(slopeStep, 0.0)),
        heightAt(fragCoord + float2(0.0, slopeStep)) - heightAt(fragCoord - float2(0.0, slopeStep)));
    float len = length(slope);
    float2 n = float2(0.0, 0.0);
    if (len > 0.0005) { n = -slope / len; }          // outward normal of the digit edge

    float2 w = origin + fragCoord;
    float inv = 1.0 - clamp(depth / lens.x, 0.0, 1.0);
    float bend = 1.0 - sqrt(max(1.0 - inv * inv, 0.0));
    w -= n * (bend * lens.y);
    float2 ic = w * imageScale;
    float3 col = mix(sharpImage.eval(ic).rgb, bodyImage.eval(ic).rgb, s);
    if (bend > 0.0) {
        float2 spread = n * (bend * lens.y * optics.x * imageScale);
        float3 sharp = float3(sharpImage.eval(ic - spread).r, sharpImage.eval(ic).g, sharpImage.eval(ic + spread).b);
        float l = dot(sharp, float3(0.2126, 0.7152, 0.0722));
        sharp = clamp(mix(float3(l), sharp, optics.z), 0.0, 1.0);
        col = mix(col, sharp, optics.y * (1.0 - s) * smoothstep(0.0, 1.0, inv));
    }
    col = mix(col, tint.rgb, tint.a);

    float facing = dot(n, lightDir);
    float lit = pow(max(facing, 0.0), specular.w) + specular.y * pow(max(-facing, 0.0), specular.w);
    float edge = 1.0 - clamp(depth / specular.x, 0.0, 1.0);
    float rim = edge * edge * (specular.z + lit) + optics.w * bend * lit;
    col += rimColor.rgb * (rimColor.a * rim);
    col = clamp(col, 0.0, 1.0);
    return half4(half3(col), 1.0);
}
"""
    }
}
