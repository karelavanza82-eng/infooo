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
import kotlin.math.roundToInt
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
/** Empat takaran jam kaca: radius blur (dp), saturasi, selubung putih. */
internal data class ClockGlassLevel(val amount: Float) {
    val blurDp get() = amount * amount * 26f
    val saturation get() = 1f + 0.5f * amount
    val veil get() = 0.06f + 0.18f * amount
    val ordinal get() = kotlin.math.round(amount * 3f).toInt()
    companion object {
        /** Dibulatkan per 5% supaya cache blur tidak dibuat ulang tiap piksel geser. */
        fun of(v: Float) = ClockGlassLevel(kotlin.math.round(v.coerceIn(0f, 1f) * 20f) / 20f)
        val Default = of(0.45f)
        val entries = List(4) { ClockGlassLevel(it / 3f) }
    }
}

/** Wallpaper buram per tingkat: diperkecil ke 1/4 layar lalu diburamkan SEKALI, dipakai ulang tiap frame. */
private val clockBlurCache = android.util.LruCache<Pair<Bitmap, ClockGlassLevel>, Bitmap>(4)

private fun clockBitmap(sharp: Bitmap, downscale: Int, level: ClockGlassLevel, density: Float): Bitmap {
    if (level.blurDp <= 0f) return sharp
    val key = sharp to level
    clockBlurCache.get(key)?.let { return it }
    // Bitmap hardware tidak bisa dibaca pikselnya.
    val soft = if (sharp.config == Bitmap.Config.HARDWARE) sharp.copy(Bitmap.Config.ARGB_8888, false) else sharp
    val small = Bitmap.createScaledBitmap(
        soft, (sharp.width * downscale / 4).coerceAtLeast(1), (sharp.height * downscale / 4).coerceAtLeast(1), true,
    )
    val radius = (level.blurDp * density / 4f).roundToInt().coerceAtLeast(1)
    return WallpaperBlur.blurCopy(small, radius).also { clockBlurCache.put(key, it) }
}

@RequiresApi(33)
internal class HoislyGlyphGlass(private val hm: GlassHeight) {
    private val shader = RuntimeShader(AGSL)
    private val paint = Paint()
    private var boundSharp: Bitmap? = null
    private var boundBody: Bitmap? = null
    private var boundClock: Bitmap? = null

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
        /** 0 = lama, 1 = jam kaca. */
        var style: Int = 0,
        var level: ClockGlassLevel = ClockGlassLevel.Default,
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
        shader.setFloatUniform("glass", 0f, p.level.saturation, p.level.veil, scope.density)
        val clock = clockBitmap(sharp, source.sharpDownscale, p.level, scope.density)
        if (clock !== boundClock) {
            shader.setInputShader("clockImage", imageShader(clock))
            boundClock = clock
        }
        // Piksel layar -> piksel gambar jam (gambar jam selalu seukuran sharp atau lebih kecil).
        shader.setFloatUniform("clockScale", clock.width.toFloat() / (sharp.width * source.sharpDownscale))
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
        shader.setFloatUniform("lens", hm.bevel, p.refractionPx * 0.3f)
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
uniform shader clockImage;
uniform float clockScale;
uniform shader bodyImage;
uniform shader heightMap;
uniform float imageScale;
uniform float blurStrength;
uniform float iosK;
uniform float style;       // 0 = lama, 1 = jam kaca
uniform float4 glass;        // -, saturation, white veil, density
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
    if (style > 0.5) {
        // Jam kaca: glass = (tidak dipakai, saturasi, selubung putih, px per dp).
        // Blur sudah jadi di clockImage (dihitung sekali), di sini cukup SATU sampel.
        float dp = glass.w;
        float e = 1.0 - clamp(depth / lens.x, 0.0, 1.0);
        float2 q = w - n * (lens.y * (1.0 - sqrt(max(1.0 - e * e, 0.0))));
        float3 c = clockImage.eval(q * clockScale).rgb;
        float lum = dot(c, float3(0.2126, 0.7152, 0.0722));
        c = clamp(mix(float3(lum), c, glass.y), 0.0, 1.0);
        // Ringan..Kuat: diterangkan seperti kaca iOS (screen), warna wallpaper tetap hidup, tidak jadi abu-abu.
        if (glass.z > 0.1) {
            c = 1.0 - (1.0 - c) * (1.0 - glass.z * 1.1);
            c = min(c * 1.10 + 0.04, float3(1.0));
            c = mix(c, float3(1.0), 0.40 * e * e);          // cahaya lembut di dalam tepi
        } else {
            c = mix(c, float3(0.88, 0.90, 0.93), glass.z);
        }
        c = mix(c, tint.rgb, tint.a);
        // Garis tepi tipis tegas hanya di sisi kiri-atas dan kanan-bawah; sisi lain memudar habis.
        float f = abs(dot(n, float2(-0.447, -0.894)));
        float part = smoothstep(0.55, 0.95, f);
        float line = 1.0 - smoothstep(1.0 * dp, 1.6 * dp, depth);
        // Warna pantulan diambil dari sekitar, tepat di luar angka.
        float3 env = sharpImage.eval((w + n * (10.0 * dp)) * imageScale).rgb;
        float grey = dot(env, float3(0.2126, 0.7152, 0.0722));
        env = clamp(mix(float3(grey), env, 1.6) * 1.15, 0.0, 1.0);
        float3 shine = mix(env, float3(1.0), 0.6);
        c = mix(c, shine, clamp(rimColor.a * line * (glass.z > 0.1 ? 0.45 + 0.55 * part : part), 0.0, 1.0));
        return half4(half3(clamp(c, 0.0, 1.0)), 1.0);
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
    // Isi kaca ikut warna wallpaper di belakangnya: lebih pekat dan terang (level Transparan tetap bening).
    float fill = smoothstep(0.06, 0.14, glass.z);
    float3 hue = bodyImage.eval(ic).rgb;
    float lum = dot(hue, float3(0.2126, 0.7152, 0.0722));
    float3 vivid = clamp(mix(float3(lum), hue, 1.8), 0.0, 1.0);
    col = mix(col, mix(vivid, float3(1.0), 0.52), 0.86 * fill);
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
    // Kilau tepi 3D: garis terang tipis di tepi (atas/bawah paling terang) dan bayangan halus di sisi.
    float thin = 1.0 - clamp(depth / max(specular.x * 0.28, 1.0), 0.0, 1.0);
    col *= 1.0 - edge * (1.0 - abs(facing)) * 0.09;
    col += float3(thin * (0.16 + 0.24 * abs(n.y)));
    col = clamp(col, 0.0, 1.0);
    return half4(half3(col), 1.0);
}
"""
    }
}
