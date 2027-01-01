package com.hoisly.launcher.lockscreen

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.vector.PathParser

/**
 * Angka jam vektor: garis tengah (garis lurus + lengkung) yang diberi tebal [s].
 * Satu bentuk untuk semua tinggi, jadi tebal selalu sama dan tepi selalu kurva mulus (tanpa tracing / peleburan titik).
 */
internal object ClockDigits {
    fun widthOf(d: Int, w: Float): Float = if (d == 1) w * 0.66f else w

    private fun data(d: Int, w: Float, h: Float, s: Float): String {
        val a = s / 2f; val b = w - s / 2f; val t = s / 2f; val u = h - s / 2f
        val cx = (a + b) / 2f; val r = (b - a) / 2f; val v = minOf(r, (u - t) / 4f)
        val kx = r * 0.55f; val ky = v * 0.45f // jarak titik kendali busur seperempat
        // Busur atas (kiri -> kanan) dan bawah (kanan -> kiri).
        fun top(l: Float, rt: Float, y: Float) = "C $l ${y + ky} ${cx - kx} $y $cx $y C ${cx + kx} $y $rt ${y + ky} $rt ${y + v} "
        fun bot(y: Float) = "C $b ${y - ky} ${cx + kx} $y $cx $y C ${cx - kx} $y $a ${y - ky} $a ${y - v} "
        fun capsule(l: Float, rt: Float, y0: Float, y1: Float): String {
            val q = (rt - l) / 2f; val c = (l + rt) / 2f; val e = minOf(q, (y1 - y0) / 2f)
            val ex = q * 0.55f; val ey = e * 0.45f
            return "M $l ${y0 + e} C $l ${y0 + ey} ${c - ex} $y0 $c $y0 C ${c + ex} $y0 $rt ${y0 + ey} $rt ${y0 + e} " +
                "L $rt ${y1 - e} C $rt ${y1 - ey} ${c + ex} $y1 $c $y1 C ${c - ex} $y1 $l ${y1 - ey} $l ${y1 - e} Z "
        }
        return when (d) {
            0 -> capsule(a, b, t, u)
            1 -> { val x = w * 0.66f - s / 2f; "M $x ${h + s} L $x $t L 0 ${t + s * 0.9f}" }
            2 -> "M $a ${t + v * 1.25f} L $a ${t + v} ${top(a, b, t)}C $b ${t + v + (u - t) * 0.2f} $a ${u - (u - t) * 0.3f} $a $u L $w $u"
            3 -> { val m = h * 0.47f; val x = cx - r * 0.35f
                "M $a ${t + v * 1.25f} L $a ${t + v} ${top(a, b, t)}L $b ${m - v} C $b ${m - ky} ${cx + kx} $m $x $m " +
                    "M $x $m C ${cx + kx} $m $b ${m + ky} $b ${m + v} L $b ${u - v} ${bot(u)}L $a ${u - v * 1.25f}" }
            4 -> { val x = w - s * 0.8f; val y = h * 0.72f; "M $x ${h + s} L $x 0 M $x ${s * 0.3f} L $a $y L ${w + s} $y" }
            5 -> { val m = maxOf(t + s * 1.3f, h * 0.43f)
                "M ${w - s * 0.1f} $t L $a $t L $a $m L $cx $m " +
                    "C ${cx + kx} $m $b ${m + ky} $b ${m + v} L $b ${u - v} ${bot(u)}L $a ${u - v * 1.25f}" }
            6, 9 -> { val m = h * 0.46f
                "M $b ${t + v * 1.25f} L $b ${t + v} C $b ${t + ky} ${cx + kx} $t $cx $t C ${cx - kx} $t $a ${t + ky} $a ${t + v} " +
                    "L $a ${u - v} C $a ${u - ky} ${cx - kx} $u $cx $u C ${cx + kx} $u $b ${u - ky} $b ${u - v} " +
                    "L $b ${m + v} C $b ${m + ky} ${cx + kx} $m $cx $m C ${cx - kx} $m $a ${m + ky} $a ${m + v}" }
            7 -> "M 0 $t L $b $t L ${w * 0.3f} ${h + s}"
            else -> { val m = h * 0.47f; capsule(a + w * 0.03f, b - w * 0.03f, t, m) + capsule(a, b, m, u) }
        }
    }

    fun digit(d: Int, w: Float, h: Float, s: Float): Path {
        val width = widthOf(d, w)
        val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = s; strokeCap = Paint.Cap.BUTT
            strokeJoin = Paint.Join.MITER; strokeMiter = 2.5f
        }
        val out = Path()
        // Tiap sapuan digabung satu per satu supaya tidak ada garis tumpang tindih di dalam angka.
        for (sub in data(d, w, h, s).split("M ").filter { it.isNotBlank() }) {
            val line = PathParser().parsePathString("M $sub").toPath().asAndroidPath()
            val fill = Path()
            pen.getFillPath(line, fill)
            out.op(fill, Path.Op.UNION)
        }
        out.op(Path().apply { addRect(0f, 0f, width, h, Path.Direction.CW) }, Path.Op.INTERSECT)
        if (d == 9) out.transform(Matrix().apply { setRotate(180f, width / 2f, h / 2f) })
        return out
    }
}
