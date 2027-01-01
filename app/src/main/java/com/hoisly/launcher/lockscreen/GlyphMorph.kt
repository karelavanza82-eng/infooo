package com.hoisly.launcher.lockscreen

import android.graphics.Path
import android.graphics.PathMeasure
import kotlin.math.abs

/** Mencampur dua bentuk angka: tiap kontur dicacah sama banyak, dipasangkan, lalu diinterpolasi. */
internal object GlyphMorph {
    private const val N = 480

    private class Ring(val x: FloatArray, val y: FloatArray) {
        val cx = (x.min() + x.max()) / 2f
        val cy = (y.min() + y.max()) / 2f
        val w = (x.max() - x.min()).coerceAtLeast(1f)
        val h = (y.max() - y.min()).coerceAtLeast(1f)
        val area = (0 until N).sumOf { (x[it] * y[(it + 1) % N] - x[(it + 1) % N] * y[it]).toDouble() }
    }

    /** Kontur terluar dulu, lubang diurutkan dari atas. */
    private fun rings(path: Path): List<Ring> {
        val m = PathMeasure(path, true)
        val out = mutableListOf<Ring>()
        val p = FloatArray(2)
        do {
            val len = m.length
            if (len <= 1f) continue
            val x = FloatArray(N)
            val y = FloatArray(N)
            for (i in 0 until N) {
                m.getPosTan(len * i / N, p, null)
                x[i] = p[0]
                y[i] = p[1]
            }
            out += Ring(x, y)
        } while (m.nextContour())
        val outer = out.maxByOrNull { abs(it.area) } ?: return out
        return listOf(outer) + out.filter { it !== outer }.sortedBy { it.cy }
    }

    fun blend(a: Path, b: Path, t: Float): Path {
        val ra = rings(a)
        val rb = rings(b)
        val out = Path().apply { fillType = Path.FillType.EVEN_ODD }
        for (k in 0 until maxOf(ra.size, rb.size)) {
            val p = ra.getOrNull(k)
            val q = rb.getOrNull(k)
            // Lubang tanpa pasangan mengecil ke titik tengahnya.
            val dir = if (p != null && q != null && (p.area > 0) != (q.area > 0)) -1 else 1
            var shift = 0
            if (p != null && q != null) {
                var best = Float.MAX_VALUE
                for (s in 0 until N step 2) {
                    var d = 0f
                    for (i in 0 until N step 4) {
                        val j = Math.floorMod(s + dir * i, N)
                        val dx = (p.x[i] - p.cx) / p.w - (q.x[j] - q.cx) / q.w
                        val dy = (p.y[i] - p.cy) / p.h - (q.y[j] - q.cy) / q.h
                        d += dx * dx + dy * dy
                    }
                    if (d < best) {
                        best = d
                        shift = s
                    }
                }
            }
            for (i in 0 until N) {
                val j = Math.floorMod(shift + dir * i, N)
                val x0 = p?.x?.get(i) ?: q!!.cx
                val y0 = p?.y?.get(i) ?: q!!.cy
                val x1 = q?.x?.get(j) ?: p!!.cx
                val y1 = q?.y?.get(j) ?: p!!.cy
                val x = x0 + (x1 - x0) * t
                val y = y0 + (y1 - y0) * t
                if (i == 0) out.moveTo(x, y) else out.lineTo(x, y)
            }
            out.close()
        }
        return out
    }
}
