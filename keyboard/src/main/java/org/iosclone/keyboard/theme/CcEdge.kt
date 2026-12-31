package org.iosclone.keyboard.theme

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas

/** Garis tepi Control Center: 0,9dp, putih di atas-bawah, hitam di kiri-kanan. */
object CcEdge {
    /** Diisi dari setelan Kaca & Buram; default = persis Control Center. */
    @Volatile var white = 0.85f
    @Volatile var black = 0.38f

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val bounds = RectF()

    fun draw(canvas: Canvas, path: Path, density: Float) {
        path.computeBounds(bounds, true)
        if (bounds.isEmpty || (white <= 0f && black <= 0f)) return
        val w = android.graphics.Color.argb((white * 255).toInt().coerceIn(0, 255), 255, 255, 255)
        val b = android.graphics.Color.argb((black * 255).toInt().coerceIn(0, 255), 0, 0, 0)
        val save = canvas.save()
        canvas.clipPath(path)
        // Setengah garis terpotong clip, jadi yang terlihat 0,9dp.
        paint.strokeWidth = 1.8f * density
        paint.shader = LinearGradient(0f, bounds.top, 0f, bounds.bottom, intArrayOf(w, w, 0x00FFFFFF, 0x00FFFFFF, w, w),
            floatArrayOf(0f, 0.2f, 0.4f, 0.6f, 0.8f, 1f), Shader.TileMode.CLAMP)
        canvas.drawPath(path, paint)
        paint.shader = LinearGradient(bounds.left, 0f, bounds.right, 0f, intArrayOf(b, 0, 0, b),
            floatArrayOf(0f, 0.12f, 0.88f, 1f), Shader.TileMode.CLAMP)
        canvas.drawPath(path, paint)
        canvas.restoreToCount(save)
    }

    fun draw(canvas: Canvas, rect: RectF, radius: Float, density: Float) {
        draw(canvas, Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }, density)
    }
}

/** Pengganti GradientDrawable bergaris: isi sama, tepinya memakai [CcEdge]. */
class CcGradientDrawable : GradientDrawable() {
    override fun draw(canvas: Canvas) {
        super.draw(canvas)
        val r = RectF(bounds)
        val d = android.content.res.Resources.getSystem().displayMetrics.density
        val path = Path()
        if (shape == OVAL) path.addOval(r, Path.Direction.CW)
        else path.addRoundRect(r, cornerRadius, cornerRadius, Path.Direction.CW)
        CcEdge.draw(canvas, path, d)
    }
}

fun Modifier.ccEdge(shape: Shape): Modifier = drawWithContent {
    drawContent()
    val path = androidx.compose.ui.graphics.Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithContent)) }
    drawIntoCanvas { CcEdge.draw(it.nativeCanvas, path.asAndroidPath(), density) }
}
