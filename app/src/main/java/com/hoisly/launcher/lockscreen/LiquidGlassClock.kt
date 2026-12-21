package com.hoisly.launcher.lockscreen

import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.annotation.RequiresApi

/**
 * Jam lockscreen "Liquid Glass" (meniru foto referensi KLCK "iOS Glass").
 *
 * Bahan kaca, hasil pengukuran dari foto referensi (profil kecerahan di tiap tepi digit):
 *  - Badan: wallpaper di belakang digit di-blur (frosted) + selubung putih hangat ~40 %. Permukaannya rata.
 *  - Bevel sempit (~1 % lebar jam). Cahaya datang dari KIRI-BAWAH:
 *      sisi menghadap cahaya  -> kilau putih tipis (sekitar 3 px) tepat di garis tepi,
 *      sisi membelakangi      -> gradasi gelap lembut (sekitar 10 px) ke arah dalam,
 *      semua tepi             -> garis terang 1 px yang sangat tipis (rim).
 *  - Pembiasan kecil di dekat tepi.
 *  - Titik dua = dua oval (bukan titik dua font), lebih rapat seperti di foto.
 *
 * Semua konstanta di bawah SAMA dengan port Python yang dipakai untuk gambar preview
 * (preview-liquid-clock/port.py), jadi preview dan kode memakai rumus yang sama.
 */
internal object LiquidClock {
    /** Lebar bevel = 1,05 % lebar kotak jam. */
    const val BEVEL_FRAC = 0.0105f
    /** Sigma blur frosted = 1,1 % lebar kotak jam (ditambahkan di atas blur glass() yang sudah ada). Di foto target isi digit tampak jauh lebih buram dari 0,65 %. */
    const val FROST_FRAC = 0f
    const val REFRACTION_DP = 1.2f
    const val SLOPE_STEP = 2.0f

    /** Selubung default: Transparansi 0,75 -> 0,40. Transparansi 1 -> 0,25, 0 -> 0,85. */
    fun veilFor(clarity: Float): Float = 0.85f - 0.60f * clarity.coerceIn(0f, 1f)
    /** Slider Tepi 0..1 menguatkan kilau tepi 1x..1,8x (0 = persis seperti foto). */
    fun edgeGainFor(rim: Float): Float = 1f + 0.8f * rim.coerceIn(0f, 1f)

    // Titik dua oval, diukur dari foto referensi (pecahan dari kotak tinta digit).
    private const val DOT_W = 0.0698f
    private const val DOT_H = 0.0761f
    private const val DOT_Y1 = 0.2925f
    private const val DOT_Y2 = 0.7075f


    /** (left stem width, top bar height) of the digit 0 in [paint]'s current font instance, at text size 1000. 0 if it cannot be measured. */
    internal fun zeroMetrics(paint: Paint): Pair<Float, Float> = runCatching {
        val z = Path()
        paint.getTextPath("0", 0, 1, 0f, 0f, z)
        val b = RectF()
        @Suppress("DEPRECATION")
        z.computeBounds(b, true)
        val cx = b.centerX(); val cy = b.centerY()
        val stemStrip = Path().apply { addRect(b.left - 1f, cy - 1f, cx, cy + 1f, Path.Direction.CW) }
        val barStrip = Path().apply { addRect(cx - 1f, b.top - 1f, cx + 1f, cy, Path.Direction.CW) }
        val sp = Path(z); val bp = Path(z)
        val sb = RectF(); val bb = RectF()
        var stem = 0f; var bar = 0f
        if (sp.op(stemStrip, Path.Op.INTERSECT)) { @Suppress("DEPRECATION") sp.computeBounds(sb, true); stem = sb.width() }
        if (bp.op(barStrip, Path.Op.INTERSECT)) { @Suppress("DEPRECATION") bp.computeBounds(bb, true); bar = bb.height() }
        stem to bar
    }.getOrDefault(0f to 0f)

    private const val CLOCK_BOLD_HALF_STROKE = 13f
    private const val CLOCK_THIN_HALF_STROKE = 8f

    /**
     * Bentuk jam: digit dari font (textSize 1000) + ':' diganti dua oval. Tanpa ':' hasilnya sama dengan jalur lama.
     * Ketebalan ([weight]) hanya mengubah digit.
     */
    fun outline(typeface: android.graphics.Typeface, text: String, weight: Float, variation: String? = null, boxW: Float = 0f, boxH: Float = 0f): Pair<Path, RectF> {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.typeface = typeface; textSize = 1000f; if (variation != null) fontVariationSettings = variation }
        // HOISLY-CLOCK-STABLE: every digit sits in a cell of the SAME width (the widest digit), and the ink box used for scaling
        // is always the one of the reference text "00:00". So "15:13" and "11:11" are drawn in exactly the same box: the
        // margins to the screen edge and the digit positions never change when the minute changes.
        var cell = 0f
        for (d in '0'..'9') cell = maxOf(cell, paint.measureText(d.toString()))
        val tabular = text.contains(':') && cell > 0f
        fun build(src: String, colons: ArrayList<Float>?): Path {
            val path = Path()
            var px = 0f
            for (ch in src) {
                val s = ch.toString()
                val adv = paint.measureText(s)
                if (ch == ':') { colons?.add(px + adv / 2f); px += adv }
                else {
                    val off = if (tabular && ch.isDigit()) (cell - adv) / 2f else 0f
                    Path().also { paint.getTextPath(s, 0, 1, px + off, 0f, it); path.addPath(it) }
                    px += if (tabular && ch.isDigit()) cell else adv
                }
            }
            return path
        }
        val colonX = ArrayList<Float>()
        val digits = build(text, colonX)
        val refDigits = if (tabular) build(stableClockText(text), null) else digits
        val w = weight.coerceIn(-1f, 1f)
        if (kotlin.math.abs(w) > 0.01f) {
            val half = if (w > 0f) w * CLOCK_BOLD_HALF_STROKE else -w * CLOCK_THIN_HALF_STROKE
            val stroker = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = half * 2f
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
            }
            for (pth in if (tabular) listOf(digits, refDigits) else listOf(digits)) {
                val ring = Path()
                stroker.getFillPath(pth, ring)
                pth.op(ring, if (w > 0f) Path.Op.UNION else Path.Op.DIFFERENCE)
            }
        }
        val db = RectF()
        @Suppress("DEPRECATION")
        refDigits.computeBounds(db, true)
        // Stem (left side of the 0) and top bar of the same font instance, in font units.
        val (stem, bar) = zeroMetrics(paint)
        var out = Path(digits)
        var sx = 1f; var sy = 1f
        var stemOut = stem
        if (boxW > 0f && boxH > 0f && db.width() > 0f && db.height() > 0f) { sx = boxW / db.width(); sy = boxH / db.height() }
        // v134c: when the clock is pulled to the limit even wdth 30 is wider than the box, so the digits are squeezed sideways and the vertical
        // stems get thinner than the top/bottom bars. Fix: make the STEMS thicker by adding copies of the digits shifted left / right (one path,
        // nonzero fill = union, NO boolean path ops, which are unreliable on these glyphs). Stem and bar then keep their font proportion on screen.
        if (variation != null && stem > 0f && sx < sy * 0.98f) {
            val extra = (stem * (sy / sx - 1f)).coerceIn(0f, stem * 0.8f)
            val e = extra / 2f
            if (e > 0.5f) {
                val thick = Path(digits)
                thick.addPath(digits, -e, 0f)
                thick.addPath(digits, e, 0f)
                if (e > stem * 0.25f) { thick.addPath(digits, -e / 2f, 0f); thick.addPath(digits, e / 2f, 0f) }
                out = thick
                if (boxW > 0f) sx = boxW / (db.width() + extra)
                stemOut = stem + extra
            }
        }
        if (colonX.isNotEmpty() && db.width() > 0f && db.height() > 0f) {
            // v134: the dots are ROUND on screen (diameter = stem thickness), whatever the box shape. They used to be a fraction of the ink
            // width and height, which made them flat ovals in a wide box. The font-space radius is divided by the box scale to cancel the stretch.
            val d = (if (stemOut > 0f) stemOut else DOT_H * db.height()) * 0.92f * (if (boxW > 0f) sx else 1f)
            val rx = d / 2f / sx
            val ry = d / 2f / sy
            for (cx in colonX) for (fy in floatArrayOf(DOT_Y1, DOT_Y2)) {
                val cy = db.top + fy * db.height()
                out.addOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry), Path.Direction.CW)
            }
        }
        val bounds = RectF()
        @Suppress("DEPRECATION")
        out.computeBounds(bounds, true)
        if (tabular) bounds.set(db.left, db.top, db.right, db.bottom)
        return out to bounds
    }

    private const val AGSL = """
uniform shader content;
uniform shader heightMap;
uniform float refraction;   // px, pulls the backdrop from further inside near the rim
uniform float slopeStep;    // px
uniform float bevel;        // bevel width in box px (length of the height ramp)
uniform float veil;         // 0..1 warm white veil of the frosted body
uniform float3 veilColor;
uniform float edgeGain;     // 1 = reference look; the "Tepi" slider raises it

// Screen space, y grows downward. The light comes from the lower left.
const float2 LIT = float2(-0.5000, 0.8660);
const float2 DARK = float2(0.4803, -0.8771);
const float SHADE = 0.38;          // soft dark gradient on the side facing away from the light
const float SPIKE = 0.85;          // bright line on the lit side
const float SPIKE_SIGMA = 1.45;    // px
const float RIM = 0.14;            // thin bright line on every edge
const float RIM_SIGMA = 0.60;      // px
const float3 SPIKE_COLOR = float3(1.00, 0.95, 0.92);

float heightAt(float2 p) { return heightMap.eval(p).a; }

half4 main(float2 coord) {
    float c = heightAt(coord);
    if (c < 0.01) { return content.eval(coord); }
    float s = slopeStep;
    float2 slope = float2(
        heightAt(coord + float2(s, 0.0)) - heightAt(coord - float2(s, 0.0)),
        heightAt(coord + float2(0.0, s)) - heightAt(coord - float2(0.0, s)));
    float len = length(slope);
    half4 base = content.eval(coord);
    if (len < 0.0005) {
        float3 plain = mix(float3(base.rgb), veilColor, veil);
        return half4(half3(clamp(plain, 0.0, 1.0)) * base.a, base.a);
    }
    float2 inward = slope / len;
    float d = max(0.0, (c - 0.5) * 2.0 * bevel);          // px inside the outline
    float edge = clamp(1.0 - d / bevel, 0.0, 1.0);        // 1 on the outline .. 0 at the end of the bevel
    float2 p = coord + inward * (edge * edge * refraction);
    float3 col = mix(float3(content.eval(p).rgb), veilColor, veil);
    float2 n = -inward;                                   // outward normal of the edge
    float facing = max(dot(n, LIT), 0.0);
    float dark = max(dot(n, DARK), 0.0);
    col *= 1.0 - SHADE * dark * pow(edge, 1.6);
    float spike = SPIKE * facing * exp(-(d * d) / (2.0 * SPIKE_SIGMA * SPIKE_SIGMA));
    float rim = RIM * exp(-(d * d) / (2.0 * RIM_SIGMA * RIM_SIGMA));
    float a = clamp((spike + rim) * edgeGain, 0.0, 1.0);
    col = mix(col, SPIKE_COLOR, a);
    return half4(half3(clamp(col, 0.0, 1.0)) * base.a, base.a);
}
"""

    /** Blur frosted (inner) lalu shader kaca (outer). [veilRgb] = warna selubung (putih hangat, atau warna pilihan pengguna). */
    @RequiresApi(33)
    fun effect(
        hm: GlassHeight,
        refractionPx: Float,
        frostPx: Float,
        veil: Float,
        veilRgb: FloatArray,
        edgeGain: Float,
    ): RenderEffect {
        val shader = RuntimeShader(AGSL)
        val bs = BitmapShader(hm.bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        bs.filterMode = BitmapShader.FILTER_MODE_LINEAR
        bs.setLocalMatrix(Matrix().apply { setScale(1f / hm.ds, 1f / hm.ds); preTranslate(-hm.pad.toFloat(), -hm.pad.toFloat()) })
        shader.setInputShader("heightMap", bs)
        shader.setFloatUniform("refraction", refractionPx)
        shader.setFloatUniform("slopeStep", SLOPE_STEP)
        shader.setFloatUniform("bevel", hm.bevel)
        shader.setFloatUniform("veil", veil)
        shader.setFloatUniform("veilColor", veilRgb[0], veilRgb[1], veilRgb[2])
        shader.setFloatUniform("edgeGain", edgeGain)
        val glass = RenderEffect.createRuntimeShaderEffect(shader, "content")
        // Extra frost only when asked for; the default is 0 so the blur is the global Hoisly glass blur and nothing else.
        if (frostPx <= 0f) return glass
        val blur = RenderEffect.createBlurEffect(frostPx, frostPx, Shader.TileMode.CLAMP)
        return RenderEffect.createChainEffect(glass, blur)
    }
}
