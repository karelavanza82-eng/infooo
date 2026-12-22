package com.hoisly.launcher.lockscreen

import android.content.Context
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.LruCache
import com.hoisly.launcher.R
import kotlin.math.pow
import kotlin.math.roundToInt

/** Jam SF Pro variable, rumus sama dengan jam-tarik-sfpro.html (kotak 528 lebar, tinggi 130..480). */
internal object SfVar {
    private const val W = 528f
    private const val H0 = 130f
    private const val H1 = 480f
    private const val CAP = 1443f / 2048f
    private const val PULL = 2f // sama dengan CLOCK_PULL_RANGE

    private const val INK_W = 500f
    private val shapes = LruCache<String, Path>(96)
    private val paints = LruCache<Int, Paint>(96)

    private fun paint(c: Context, wght: Int, halfWdth: Int): Paint {
        val key = wght * 1000 + halfWdth
        return paints.get(key) ?: Paint(Paint.ANTI_ALIAS_FLAG or Paint.LINEAR_TEXT_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = c.resources.getFont(R.font.jam_sfvar)
            textSize = 1000f
            fontVariationSettings = "'wght' $wght, 'wdth' ${halfWdth / 2f}, 'opsz' 28"
        }.also { paints.put(key, it) }
    }

    /** wdth 30..150 yang lebarnya pas. Cukup 3 ukuran per wght (tanpa binary search tiap frame). */
    private fun fitWdth(c: Context, text: String, wght: Int, target: Float): Float {
        val narrow = paint(c, wght, 60).measureText(text)
        val mid = paint(c, wght, 200).measureText(text)
        val wide = paint(c, wght, 300).measureText(text)
        val w = if (target <= mid) 30f + 70f * (target - narrow) / (mid - narrow).coerceAtLeast(1f)
        else 100f + 50f * (target - mid) / (wide - mid).coerceAtLeast(1f)
        return w.coerceIn(30f, 150f)
    }

    fun smallInk(): Pair<Float, Float> = W to H0

    /** Path di kotak (0,0,boxW,boxH). boxW/boxH <= 0 = ukuran kecil alami. Tebal hanya mengikuti tarikan, persis HTML (weight diabaikan). */
    fun outline(c: Context, text: String, weight: Float, boxW: Float, boxH: Float): Pair<Path, RectF> {
        val bw = if (boxW > 0f) boxW else W
        val bh = if (boxH > 0f) boxH else bw * H0 / W
        val unit = bw / W
        val h = (bh / unit).coerceIn(H0, H1)
        val t = (h - H0) / (H1 - H0)
        val wght = (((760f - 480f * t.pow(0.8f)) / 4f).roundToInt() * 4).coerceIn(1, 1000)
        val size = (h - 8f) / CAP
        val target = (W - 8f) * 1000f / size
        val wd = (fitWdth(c, text, wght, target) * 2f).roundToInt()
        val p = paint(c, wght, wd)
        val key = "$text|$wght|$wd"
        // Bentuk yang sudah pernah dibuat dipakai lagi (tarik bolak-balik tidak menghitung ulang).
        val glyphs = shapes.get(key) ?: Path().also { out ->
            val raw = Path()
            p.getTextPath(text, 0, text.length, 0f, 0f, raw)
            if (!out.op(raw, Path(), Path.Op.UNION)) out.set(raw)
            shapes.put(key, out)
        }
        val ink = RectF().also { glyphs.computeBounds(it, true) }
        val sy = bh / h
        // Lebar tinta SELALU sama di semua tinggi dan semua menit, jadi jarak ke bezel tidak berubah.
        val path = Path(glyphs)
        path.transform(Matrix().apply {
            setTranslate(-ink.left, 0f)
            postScale(INK_W * unit / ink.width().coerceAtLeast(1f), size / 1000f * sy)
            postTranslate((W - INK_W) / 2f * unit, (h - 4f) * sy)
        })
        return path to RectF(0f, 0f, bw, bh)
    }

    private fun limits(screenW: Float, maxH: Float): Triple<Float, Float, Float> {
        val w = screenW * W / 604f
        val small = w * H0 / W
        return Triple(w, small, maxOf(small, minOf(maxH, w * H1 / W)))
    }

    fun boxSize(screenW: Float, maxH: Float, stretchY: Float): Pair<Float, Float> {
        val (w, small, tall) = limits(screenW, maxH)
        return w to small + (tall - small) * ((stretchY - 1f) / PULL).coerceIn(0f, 1f)
    }

    fun stretchFor(screenW: Float, maxH: Float, height: Float): Float {
        val (_, small, tall) = limits(screenW, maxH)
        return if (tall <= small) 1f else 1f + PULL * ((height - small) / (tall - small)).coerceIn(0f, 1f)
    }
}
