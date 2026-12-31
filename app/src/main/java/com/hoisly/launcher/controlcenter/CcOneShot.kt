package com.hoisly.launcher.controlcenter

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.hoisly.launcher.ui.glass.WallpaperBlur

/** Buram untuk latar wallpaper Control Center. Control Center tidak pernah menangkap layar. */
object CcOneShot {
    internal fun blur(soft: Bitmap, strength: Float): ImageBitmap {
        val small = Bitmap.createScaledBitmap(soft, (soft.width / 6).coerceAtLeast(1), (soft.height / 6).coerceAtLeast(1), true)
        val density = android.content.res.Resources.getSystem().displayMetrics.density
        val radius = (36f * strength.coerceIn(0f, 1f) * density / 6).toInt().coerceIn(1, 60)
        val blurred = WallpaperBlur.blurCopy(small, radius)
        val out = Bitmap.createBitmap(blurred.width, blurred.height, Bitmap.Config.ARGB_8888)
        val paint = Paint().apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(1.6f) })
        }
        Canvas(out).drawBitmap(blurred, 0f, 0f, paint)
        return out.asImageBitmap()
    }
}
