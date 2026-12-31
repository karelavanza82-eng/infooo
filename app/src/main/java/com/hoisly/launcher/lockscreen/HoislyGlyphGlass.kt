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
        var ios: Boolean = false,
        /** 0 = lama, 1 = kaca bening tebal ala iOS, 2 = kaca buram pastel. */
        var style: Int = 0,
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
        shader.setFloatUniform("style", p.style.toFloat())
        shader.setFloatUniform("iosK", if (p.ios) 1f else 0f)
        shader.setFloatUniform("frost", 9f * scope.density)
        shader.setFloatUniform("blurStrength", p.blur.coerceIn(0f, 1f))
        shader.setFloatUniform(
            "optics",
            LiquidGlassTokens.Aberration, LiquidGlassTokens.EdgeClarity, WallpaperBlur.SATURATION,
            LiquidGlassTokens.RimGlow / LiquidGlassTokens.HighlightStrength,
        )
        with(scope) {
            shader.setFloatUniform(
                "specular",
                // Sama dengan LiquidGlassShader.setConstants (kartu notifikasi).
                LiquidGlassTokens.HighlightWidth.toPx(), LiquidGlassTokens.ReflexRatio,
                LiquidGlassTokens.HighlightAmbient, LiquidGlassTokens.SpecularFalloff,
            )
        }
        shader.setFloatUniform("origin", p.origin.x, p.origin.y)
        shader.setFloatUniform("lens", hm.bevel, p.refractionPx)
        // Jarak sampel lebih lebar: arah tepi halus, garis bias tidak bergerigi.
        shader.setFloatUniform("slopeStep", LiquidClock.SLOPE_STEP * 2.5f)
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
uniform float iosK;
uniform float style;       // 0 = lama, 1 = Transparan (iOS), 2 = Blur
uniform float frost;          // extra frost radius, screen px
uniform float4 optics;       // aberration, edge clarity, saturation, bevel glow ratio
uniform float4 specular;     // rim width px, reflex ratio, ambient share, falloff
uniform float2 origin;       // top-left of the clock box in the window
uniform float2 lens;         // bevel width px, inward refraction px
uniform float slopeStep;
uniform float4 tint;
uniform float4 rimColor;
uniform float2 lightDir;

float sq(float x) { return x * x; }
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
    if (style > 0.5 && style < 1.5) {
        // Kaca bening ala iOS: tanpa blur, bias kuat di tepi (lensa tebal), garis cahaya tipis.
        float e = 1.0 - clamp(depth / lens.x, 0.0, 1.0);
        float k = lens.x / 32.0;
        // Arah tepi diambil dengan jarak lebih lebar supaya bias tidak bergerigi.
        float st = slopeStep * 2.5;
        float2 g = float2(
            heightAt(fragCoord + float2(st, 0.0)) - heightAt(fragCoord - float2(st, 0.0)),
            heightAt(fragCoord + float2(0.0, st)) - heightAt(fragCoord - float2(0.0, st)));
        float gl = length(g);
        float2 m = gl > 0.0005 ? -g / gl : float2(0.0, 0.0);
        float sure = smoothstep(0.0, 0.8 * st / lens.x, gl);
        float bend = 1.0 - sqrt(max(1.0 - e * e, 0.0));
        float2 d = m * (lens.y * (0.75 * bend + 0.25 * e * e) * sure);
        float2 q = w - d;
        // Satu sampel per kanal (tajam), dengan sedikit pecahan warna di tepi.
        float3 c = float3(
            sharpImage.eval((q - d * 0.02) * imageScale).r,
            sharpImage.eval(q * imageScale).g,
            sharpImage.eval((q + d * 0.02) * imageScale).b);
        c = mix(c * 1.02, float3(1.0), 0.12);
        c = mix(c, tint.rgb, tint.a);
        // Pantulan tepi tebal-tipis seperti referensi: tebal di sisi atas/bawah, sehalus rambut di sisi samping.
        float f = dot(m, float2(-0.35, -0.94));
        float p = sq(f * f);
        float wd = k * (1.8 + 5.2 * p);
        float band = 1.0 - smoothstep(wd * 0.55, wd, depth);
        float shadow = exp(-sq((depth - wd - 2.2 * k) / (2.0 * k)));
        c *= 1.0 - 0.14 * shadow * (0.25 + 0.75 * abs(f));
        float shine = band * (0.09 + 0.34 * f * f) + e * e * 0.02;
        c = mix(c, float3(0.74, 0.74, 0.76), clamp(rimColor.a * shine, 0.0, 1.0));
        return half4(half3(clamp(c, 0.0, 1.0)), 1.0);
    }
    if (style > 1.5) {
        float k = lens.x / 16.0;                 // skala terhadap rancangan (bevel 16 px)
        float e = 1.0 - clamp(depth / lens.x, 0.0, 1.0);
        float d = depth / k;
        float facing0 = dot(n, lightDir);
        float3 c3;
        float2 q = w - n * (16.0 * e * e * k);
        float3 sum = bodyImage.eval(q * imageScale).rgb;
        for (int i = 0; i < 16; i++) {
            float a = float(i) * 2.39996;
            float r = sqrt((float(i) + 0.5) / 16.0) * 26.0 * k;
            sum += bodyImage.eval((q + float2(cos(a), sin(a)) * r) * imageScale).rgb;
        }
        c3 = mix(sum / 17.0, tint.rgb, tint.a);
        float shine = exp(-sq((d - 1.2) / 1.4)) * (0.15 + 0.5 * pow(max(facing0, 0.0), 2.0));
        c3 += shine * (1.0 - c3);
        return half4(half3(clamp(c3, 0.0, 1.0)), 1.0);
    }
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
    if (iosK > 0.5) {
        // Thick frost: average the blurred picture around the pixel, then keep its colours alive and a bit brighter.
        float r = frost * imageScale;
        float3 sum = col;
        for (int i = 0; i < 8; i++) {
            float a = float(i) * 0.7854;
            float k = (i == 0 || i == 2 || i == 4 || i == 6) ? 1.0 : 1.8;
            sum += bodyImage.eval(ic + float2(cos(a), sin(a)) * r * k).rgb;
        }
        col = sum / 9.0;
        float grey = dot(col, float3(0.2126, 0.7152, 0.0722));
        col = clamp(mix(float3(grey), col, 1.3) * 1.08 + 0.03, 0.0, 1.0);
    }
    col = mix(col, tint.rgb, tint.a);

    float facing = dot(n, lightDir);
    float lit = pow(max(facing, 0.0), specular.w) + specular.y * pow(max(-facing, 0.0), specular.w);
    float edge = 1.0 - clamp(depth / specular.x, 0.0, 1.0);
    float rim = edge * edge * (specular.z + lit) + optics.w * bend * lit;
    if (iosK > 0.5) {
        // Soft rim that takes the background colour, strong only where the light hits, plus a faint inner glow.
        float3 bright = mix(col, float3(1.0), 0.75);
        float soft = edge * edge * (0.06 + lit) + inv * inv * (0.10 + 0.15 * lit);
        col = mix(col, bright, clamp(rimColor.a * soft, 0.0, 1.0));
    } else {
        col += rimColor.rgb * (rimColor.a * rim);
    }
    col = clamp(col, 0.0, 1.0);
    return half4(half3(col), 1.0);
}
"""
    }
}
