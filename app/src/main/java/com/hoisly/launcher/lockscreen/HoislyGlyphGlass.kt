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
internal enum class ClockGlassLevel(val label: String, val blurDp: Float, val saturation: Float, val veil: Float) {
    Clear("Transparan", 0f, 1f, 0.08f),
    Light("Ringan", 1.2f, 1.1f, 0.18f),
    Medium("Sedang", 2.5f, 1.1f, 0.24f),
    Strong("Kuat", 22f, 1.5f, 0.50f),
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
    private val vendor by lazy { android.graphics.RuntimeShader(VENDOR_DIGIT_AGSL) }
    private val vendorPaint by lazy { android.graphics.Paint().apply { shader = vendor } }
    private val heightInput = BitmapShader(hm.bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
        filterMode = BitmapShader.FILTER_MODE_LINEAR
        setLocalMatrix(Matrix().apply { setScale(1f / hm.ds, 1f / hm.ds); preTranslate(-hm.pad.toFloat(), -hm.pad.toFloat()) })
    }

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
        var level: ClockGlassLevel = ClockGlassLevel.Clear,
        /** Jam (style 2): 0 = bening, 1 = blur tebal timbul. */
        var amount: Float = 0f,
        /** true = hanya menggambar tebal di belakang angka. */
        var backPass: Boolean = false,
        /** Jam (style 2): kekuatan pembiasan, kilau tepi putih, garis tepi hitam, dan tebal garis (dp). */
        var bias: Float = 0f,
        var edgeWhite: Float = 1f,
        var edgeBlack: Float = 0f,
        var lineIn: Float = 1f,
        var lineOut: Float = 1.6f,
        /** Tebal garis hitam (dp), terpisah dari garis putih. */
        var darkIn: Float = 1f,
        var darkOut: Float = 1.6f,
        /** Jam (style 2): 0 = warna kaca asli, 1 = putih. Hanya mengubah kecerahan isi angka. */
        var lift: Float = 0f,
        /** Jam (style 2): 1 = gradasi hangat champagne ke putih mutiara (warna bawaan). */
        var warm: Float = 0f,
        /** Jam (style 2): 1 = cahaya wallpaper masuk ke dalam batang angka. */
        var wallLight: Float = 0f,
        /** Jam lock screen / NC: 1 = tampilan liquid glass (warna rata, sinar sebagian, tebal menyatu). */
        var liquid: Float = 0f,
        /** 0..1 kaca putih perak (hanya warna putih / bawaan, mulai dari Ringan). */
        var silver: Float = 0f,
    )

    /** Menggambar kaca di seluruh kotak; panggil di dalam aaClip supaya hanya digit yang terlihat. false = tidak bisa digambar. */
    fun draw(scope: DrawScope, source: GlassSource, p: Params): Boolean =
        // Kesalahan uniform/bitmap tidak boleh mematikan launcher; cukup tidak digambar.
        runCatching { drawGlass(scope, source, p) }
            .onFailure { com.hoisly.launcher.CrashLog.note(it) }
            .getOrDefault(false)

    private fun drawGlass(scope: DrawScope, source: GlassSource, p: Params): Boolean {
        val sharp = source.sharp?.asAndroidBitmap() ?: return false
        val body = source.body?.asAndroidBitmap() ?: return false
        // Jam lock screen / NC dengan warna bawaan atau pilihan tipis memakai shader acuan.
        if (p.style == 2 && p.liquid > 0.5f && p.tintA < 0.99f) {
            if (p.backPass) return true
            val plate = blurAt(sharp, source.sharpDownscale, 4f + 22f * p.amount.coerceIn(0f, 1f), scope.density)
            val k = plate.width.toFloat() / (sharp.width * source.sharpDownscale)
            val w = scope.size.width
            val h = scope.size.height
            vendor.setInputShader("plate", imageShader(plate))
            vendor.setInputShader("heightMap", heightInput)
            // Pemotongan bentuk angka dilakukan lapisan mask di ClearGlassClock.
            vendor.setInputShader("glyphMask", android.graphics.LinearGradient(0f, 0f, 1f, 0f, -1, -1, Shader.TileMode.CLAMP))
            vendor.setFloatUniform("plateMap", p.origin.x * k, p.origin.y * k, k, k)
            vendor.setFloatUniform("offset", 0f, 0f)
            vendor.setFloatUniform("refraction", hm.bevel * (0.8f + p.bias))
            vendor.setFloatUniform("slopeStep", LiquidClock.SLOPE_STEP * 2.5f)
            vendor.setFloatUniform("chroma", 0.08f)
            vendor.setFloatUniform("vibrancy", 1.4f)
            vendor.setColorUniform("surface", android.graphics.Color.argb(0.22f, p.tintR, p.tintG, p.tintB))
            vendor.setFloatUniform("sheen", 0f, h * 0.45f, 0.20f)
            scope.drawIntoCanvas { it.nativeCanvas.drawRect(0f, 0f, w, h, vendorPaint) }
            return true
        }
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
        if (p.style == 2) {
            // Blur bertingkat, masing-masing dibuat sekali; slider hanya mencampur dua tingkat bersebelahan.
            val t = p.amount.coerceIn(0f, 1f) * (BLUR_DP.size - 1)
            val i = t.toInt().coerceAtMost(BLUR_DP.size - 2)
            fun bind(name: String, dp: Float): Float {
                val bm = blurAt(sharp, source.sharpDownscale, dp, scope.density)
                shader.setInputShader(name, imageShader(bm))
                return bm.width.toFloat() / (sharp.width * source.sharpDownscale)
            }
            shader.setFloatUniform("scaleA", bind("blurA", BLUR_DP[i]))
            shader.setFloatUniform("scaleB", bind("blurB", BLUR_DP[i + 1]))
            shader.setFloatUniform("blurMix", t - i)
        } else {
            shader.setInputShader("blurA", imageShader(clock)); shader.setInputShader("blurB", imageShader(clock))
            shader.setFloatUniform("scaleA", 1f); shader.setFloatUniform("scaleB", 1f); shader.setFloatUniform("blurMix", 0f)
        }
        // Warna pantulan diambil dari wallpaper yang sedang terpasang (dibuat ulang otomatis saat wallpaper berganti).
        if (p.style == 2) {
            val glow = blurAt(sharp, source.sharpDownscale, GLOW_DP, scope.density)
            shader.setInputShader("glowImage", imageShader(glow))
            shader.setFloatUniform("scaleG", glow.width.toFloat() / (sharp.width * source.sharpDownscale))
        } else {
            shader.setInputShader("glowImage", imageShader(clock))
            shader.setFloatUniform("scaleG", 1f)
        }
        shader.setFloatUniform("wallLight", p.wallLight)
        shader.setFloatUniform("amount", p.amount.coerceIn(0f, 1f))
        shader.setFloatUniform("edge", p.bias, p.edgeWhite, p.edgeBlack)
        shader.setFloatUniform("lineW", p.lineIn, p.lineOut)
        shader.setFloatUniform("darkW", p.darkIn, p.darkOut)
        shader.setFloatUniform("lift", p.lift)
        shader.setFloatUniform("backPass", if (p.backPass) 1f else 0f)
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
        shader.setFloatUniform("lens", hm.bevel, p.refractionPx)
        // Jarak sampel lebih lebar: arah tepi halus, garis bias tidak bergerigi.
        shader.setFloatUniform("slopeStep", LiquidClock.SLOPE_STEP * 2.5f)
        shader.setFloatUniform("tint", p.tintR, p.tintG, p.tintB, p.tintA)
        shader.setFloatUniform("warm", p.warm)
        shader.setFloatUniform("liquidOn", p.liquid)
        shader.setFloatUniform("silver", p.silver)
        shader.setFloatUniform("spanW", scope.size.width.coerceAtLeast(1f))
        shader.setFloatUniform("spanH", scope.size.height.coerceAtLeast(1f))
        shader.setFloatUniform("rimColor", 1f, 1f, 1f, p.rimStrength)
        val angle = LIGHT_BASE + p.lightAngle
        shader.setFloatUniform("lightDir", sin(angle), -cos(angle))
        scope.drawIntoCanvas { it.nativeCanvas.drawRect(0f, 0f, scope.size.width, scope.size.height, paint) }
        return true
    }

    private fun blurAt(sharp: Bitmap, downscale: Int, dp: Float, density: Float): Bitmap {
        if (dp <= 0f) return sharp
        val key = sharp to dp
        amountCache.get(key)?.let { return it }
        val soft = if (sharp.config == Bitmap.Config.HARDWARE) sharp.copy(Bitmap.Config.ARGB_8888, false) else sharp
        val small = Bitmap.createScaledBitmap(soft, (sharp.width * downscale / 4).coerceAtLeast(1), (sharp.height * downscale / 4).coerceAtLeast(1), true)
        val radius = (dp * density / 4f).roundToInt().coerceAtLeast(1)
        return WallpaperBlur.blurCopy(small, radius).also { amountCache.put(key, it) }
    }

    private fun imageShader(bitmap: Bitmap): BitmapShader =
        BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR }

    companion object {
        private const val GLOW_DP = 48f
        private val BLUR_DP = floatArrayOf(0f, 4f, 11f, 26f)
        private val amountCache = android.util.LruCache<Pair<Bitmap, Float>, Bitmap>(8)

        private val LIGHT_BASE: Float = Math.toRadians(LiquidGlassTokens.LightBaseDegrees.toDouble()).toFloat()

        /** Lebar bevel digit (dp): setara tepi tombol Hoisly. Dipangkas otomatis bila goresan digit lebih tipis. */
        const val BEVEL_DP = 10f

        private const val AGSL = """
uniform shader sharpImage;
uniform shader clockImage;
uniform float clockScale;
uniform shader bodyImage;
uniform shader heightMap;
uniform shader blurA;
uniform shader blurB;
uniform float scaleA;
uniform float scaleB;
uniform float blurMix;
uniform float amount;      // 0 = bening, 1 = blur tebal
uniform float backPass;
uniform float3 edge;         // pembiasan, tepi putih, tepi hitam
uniform float2 lineW;        // tebal garis tepi putih (dp)
uniform float2 darkW;        // tebal garis tepi hitam (dp)
uniform float lift;          // pencerahan isi angka
uniform float warm;          // gradasi hangat warna bawaan
uniform shader glowImage;     // wallpaper sangat buram: sumber warna pantulan
uniform float scaleG;
uniform float wallLight;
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
uniform float liquidOn;
uniform float silver;
uniform float spanW;
uniform float spanH;         // tinggi kotak jam
uniform float4 rimColor;
uniform float2 lightDir;

float sq(float x) { return x * x; }
float heightAt(float2 p) { return heightMap.eval(p).a; }

// Warna cahaya wallpaper di titik q (koordinat layar): rona diperkuat, dibuat terang.
float3 wallHue(float2 q) {
    float3 g = glowImage.eval(q * scaleG).rgb;
    g /= max(max(g.r, g.g), max(g.b, 0.08));
    float l = dot(g, float3(0.2126, 0.7152, 0.0722));
    return clamp(mix(float3(l), g, 1.9), 0.0, 1.0);
}

float3 wallTint(float2 q) {
    return mix(float3(1.0), mix(float3(1.0), wallHue(q), 0.75), warm);
}

float3 frosted(float2 q) {
    float3 c = mix(blurA.eval(q * scaleA).rgb, blurB.eval(q * scaleB).rgb, blurMix);
    float l = dot(c, float3(0.2126, 0.7152, 0.0722));
    c = clamp(mix(float3(l), c, 1.0 + 0.35 * amount), 0.0, 1.0);
    // Screen tipis: lebih terang tapi tetap berwarna wallpaper.
    float veil = 0.34 * amount;
    return 1.0 - (1.0 - c) * (1.0 - veil);
}

// Terang perak: silver = slider terang. 0 = kaca apa adanya; latar buram tetap terlihat.
float3 pearl(float3 c, float y) {
    float lum = dot(c, float3(0.2126, 0.7152, 0.0722));
    float k = clamp(silver * mix(1.1, 0.9, smoothstep(0.1, 1.0, y)), 0.0, 0.9);
    // Warna pilihan: diterangkan dengan rona warnanya sendiri, tanpa dibuat abu-abu.
    float colored = step(0.01, tint.a);
    float3 g = mix(c, float3(lum), 0.35 * min(silver * 3.0, 1.0) * (1.0 - colored));
    float3 light = mix(float3(1.0), mix(tint.rgb, float3(1.0), 0.4), colored);
    return 1.0 - (1.0 - g) * (1.0 - k * light);
}

float2 outward(float2 p) {
    float2 g = float2(
        heightAt(p + float2(slopeStep, 0.0)) - heightAt(p - float2(slopeStep, 0.0)),
        heightAt(p + float2(0.0, slopeStep)) - heightAt(p - float2(0.0, slopeStep)));
    float l = length(g);
    if (l < 0.0005) { return float2(0.0, 0.0); }
    return -g / l;
}

// Sinar putih di satu area (posisi relatif kotak jam).
float spot(float2 uv, float2 at, float2 size) {
    float2 d = (uv - at) / size;
    return exp(-pow(max(dot(d, d), 0.0001), 1.3));
}

// Isi kaca tanpa garis tepi; dipakai muka angka DAN tebal belakang supaya keduanya menyatu.
float3 liquidBody(float2 p, float2 q) {
    if (tint.a > 0.99) { return tint.rgb; }   // warna pilihan: penuh, tanpa sinar / gradasi
    float3 clearC = sharpImage.eval(q * imageScale).rgb;
    float3 c = mix(clearC, frosted(q), smoothstep(0.0, 0.6, max(amount, 0.33)));
    // Vibrancy: warna wallpaper di dalam kaca dibuat lebih hidup.
    float grey = dot(c, float3(0.2126, 0.7152, 0.0722));
    c = clamp(mix(float3(grey), c, 1.4), 0.0, 1.0);
    float chroma = max(max(tint.r, tint.g), tint.b) - min(min(tint.r, tint.g), tint.b);
    float veil = 0.24;
    float3 tone = float3(1.0);
    if (tint.a > 0.5) {
        tone = tint.rgb;
        veil = chroma > 0.12 ? 0.45 : 0.24;
    }
    return mix(c, tone, veil);
}

// Bevel bulat: pembiasan di tepi, cahaya dari kiri atas, muka datar tetap bening.
half4 liquidGlass(float2 p) {
    float h = heightAt(p);
    if (backPass > 0.5 || h < 0.01) { return half4(0.0); }
    float e = clamp(2.0 * (1.0 - h), 0.0, 1.0);
    float2 inward = -outward(p);
    float rise = sqrt(max(0.0, 1.0 - e * e));
    float3 nrm = normalize(float3(-inward * e, rise));
    float bend = (1.0 - rise) * lens.x * (0.8 + edge.x);
    float2 q = origin + p + inward * bend;
    float3 c = liquidBody(p, q);
    float2 split = inward * bend * 0.08;
    if (tint.a < 0.5 && amount < 0.01) {
        c.r = sharpImage.eval((q + split) * imageScale).r;
        c.b = sharpImage.eval((q - split) * imageScale).b;
    }
    float3 L = float3(-0.4467, -0.7444, 0.4963);
    float3 H = float3(-0.2582, -0.4303, 0.8650);
    c *= 1.0 + 0.06 * (dot(nrm, L) - L.z);
    float k = clamp(0.5 + edge.y, 0.0, 1.2);
    float spec = pow(max(dot(nrm, H), 0.0), 16.0) * 0.45;
    float fres = e * e * e * 0.40;
    c += (spec + fres) * k * (1.0 - step(0.99, tint.a));
    // Garis cahaya tipis di tepi, seperti preset "Klasik" aplikasi acuan.
    float depth = max((h - 0.5) * 2.0 * lens.x, 0.0);
    float rim = (1.0 - smoothstep(0.6 * glass.w, 1.4 * glass.w, depth)) * (1.0 - step(0.99, tint.a));
    c = mix(c, float3(1.0), clamp(rim * (0.15 + 0.5 * edge.y), 0.0, 0.6));
    float fade = 1.0 - clamp(p.y / max(spanH * 0.45, 1.0), 0.0, 1.0);
    c = mix(c, float3(1.0), 0.20 * fade * (1.0 - step(0.99, tint.a)));
    return half4(half3(clamp(c, 0.0, 1.0)), 1.0);
}

half4 main(float2 fragCoord) {
    if (liquidOn > 0.5 && style > 1.5) { return liquidGlass(fragCoord); }
    float h = heightAt(fragCoord);
    if (backPass > 0.5) {
        // Tebal ke BELAKANG (kanan bawah), hanya di sudut/lengkungan; sisi lurus dibiarkan bersih.
        float2 off = float2(0.707, 0.707) * (4.0 * glass.w * amount);
        float2 s0 = fragCoord - off;
        float hb = heightAt(s0);
        if (h >= 0.5 || hb < 0.42) { return half4(0.0); }
        float2 g = float2(
            heightAt(s0 + float2(slopeStep, 0.0)) - heightAt(s0 - float2(slopeStep, 0.0)),
            heightAt(s0 + float2(0.0, slopeStep)) - heightAt(s0 - float2(0.0, slopeStep)));
        float gl = length(g);
        if (gl < 0.0005) { return half4(0.0); }
        float corner = smoothstep(0.74, 0.97, dot(-g / gl, float2(0.707, 0.707)));
        float al = corner * smoothstep(0.42, 0.52, hb) * min(amount * 1.6, 1.0) * 0.9;
        float3 c = mix(frosted(origin + s0) * 0.80, tint.rgb, tint.a);
        c = 1.0 - (1.0 - c) * (1.0 - lift * 0.8);
        c = pearl(c, s0.y / spanH);
        c *= wallTint(origin + s0);
        return half4(half3(c * al), al);
    }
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
    if (style > 1.5) {
        float dp = glass.w;
        float e = 1.0 - clamp(depth / lens.x, 0.0, 1.0);
        // Bias hanya ikut naik bersama blur; di 0% tidak ada pembiasan sama sekali.
        float2 q;
        // K = 1 setara 100% versi lama (sekarang posisi 20%); 100% = 5x.
        float K = edge.x * 5.0;
        float extra = clamp((K - 1.0) / 4.0, 0.0, 1.0);
        float bend = mix(1.0 - sqrt(max(1.0 - e * e, 0.0)), e, extra);
        q = w - n * (lens.y * 2.0 * K * bend);
        float3 seen = frosted(q);
        // Di atas 20% pantulan dibuat lebih tajam supaya pembiasannya kelihatan.
        seen = mix(seen, sharpImage.eval(q * imageScale).rgb, extra * smoothstep(0.0, 0.5, e));
        float3 c = mix(seen, float3(0.88, 0.90, 0.93), 0.08 * (1.0 - amount));
        // Timbul halus tanpa garis: kiri atas sedikit terang, kanan bawah sedikit teduh.
        float side = dot(n, float2(0.707, 0.707));
        c += amount * e * e * (0.10 * max(-side, 0.0) - 0.09 * max(side, 0.0));
        float chroma = max(max(tint.r, tint.g), tint.b) - min(min(tint.r, tint.g), tint.b);
        float3 paintColor = tint.rgb;
        if (tint.a > 0.7 && chroma > 0.12) {
            // Gradasi: terang di atas, warna penuh di bawah.
            float grey0 = dot(tint.rgb, float3(0.2126, 0.7152, 0.0722));
            float3 full = clamp(mix(float3(grey0), tint.rgb, 1.35), 0.0, 1.0);
            paintColor = mix(mix(full, float3(1.0), 0.45), full, smoothstep(0.05, 0.85, fragCoord.y / spanH));
        }
        c = mix(c, paintColor, tint.a);
        c = pearl(c, fragCoord.y / spanH);
        // Cerah seperti kaca iOS (screen): blur dan warna wallpaper tetap, hanya lebih terang.
        c = 1.0 - (1.0 - c) * (1.0 - lift);
        // Warna mengikuti wallpaper di belakang tiap bagian angka.
        c *= wallTint(w);
        // Cahaya wallpaper dari sekitar masuk ke dalam batang: kuat di tepi, tetap terasa di tengah.
        float3 inLight = glowImage.eval((w + n * (28.0 * dp)) * scaleG).rgb;
        float3 below = glowImage.eval((w + float2(0.0, 56.0 * dp)) * scaleG).rgb;
        float3 beam = clamp(mix(inLight, below, 0.35) * 1.25, 0.0, 1.0) * mix(float3(1.0), wallHue(w + n * (28.0 * dp)), 0.5);
        c = 1.0 - (1.0 - c) * (1.0 - beam * wallLight * (0.22 + 0.48 * e));
        c = mix(c, mix(wallHue(w), float3(1.0), 0.75), warm * 0.30 * e * e);
        // Kilau tepi: letak dan rumusnya sama persis dengan mode Transparan lama.
        float part = smoothstep(0.55, 0.95, abs(dot(n, float2(-0.447, -0.894))));
        float line = 1.0 - smoothstep(lineW.x * dp, lineW.y * dp, depth);
        float3 env = sharpImage.eval((w + n * (10.0 * dp)) * imageScale).rgb;
        float grey = dot(env, float3(0.2126, 0.7152, 0.0722));
        env = clamp(mix(float3(grey), env, 1.6) * 1.15, 0.0, 1.0);
        c = mix(c, mix(env, float3(1.0), 0.6), clamp(edge.y * line * part, 0.0, 1.0));
        // Garis hitam tipis ala Control Center, hanya di lekukan yang tidak kena pantulan putih.
        float dark = smoothstep(0.70, 0.98, abs(dot(n, float2(0.894, -0.447))));
        float lineK = 1.0 - smoothstep(darkW.x * dp, darkW.y * dp, depth);
        c = mix(c, float3(0.0), clamp(edge.z * lineK * dark, 0.0, 1.0));
        return half4(half3(clamp(c, 0.0, 1.0)), 1.0);
    }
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
