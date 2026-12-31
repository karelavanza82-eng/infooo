package com.hoisly.launcher.ui.icon

import android.content.Context
import androidx.compose.ui.graphics.asAndroidBitmap
import com.hoisly.launcher.ui.glass.WallpaperBlur
import com.hoisly.launcher.ui.widgets.readWallpaperTint
import androidx.compose.ui.graphics.toArgb

/** Warna yang paling banyak di gambar wallpaper; piksel berwarna diberi bobot lebih daripada abu-abu. */
internal suspend fun dominantWallpaperColor(context: Context, picture: android.graphics.Bitmap? = null): Int {
    // [picture] = wallpaper lockscreen; tanpa itu dipakai wallpaper Home. Bitmap hardware disalin dulu agar bisa dibaca.
    val src = runCatching {
        (picture ?: WallpaperBlur.loadPreview(context)?.asAndroidBitmap())
            ?.let { if (it.config == android.graphics.Bitmap.Config.HARDWARE) it.copy(android.graphics.Bitmap.Config.ARGB_8888, false) else it }
    }.getOrNull()
        ?: run {
            android.widget.Toast.makeText(context, "Gambar wallpaper tidak terbaca, pakai warna sistem", android.widget.Toast.LENGTH_SHORT).show()
            return systemColor(context)
        }
    return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { dominantOf(context, src) }
}

/** Cadangan: dari warna sistem, pilih yang paling berwarna (bukan sekadar yang utama). */
private fun systemColor(context: Context): Int {
    val colors = runCatching { android.app.WallpaperManager.getInstance(context).getWallpaperColors(android.app.WallpaperManager.FLAG_SYSTEM) }.getOrNull()
    val hsv = FloatArray(3)
    return listOfNotNull(colors?.primaryColor, colors?.secondaryColor, colors?.tertiaryColor).map { it.toArgb() }
        .maxByOrNull { android.graphics.Color.colorToHSV(it, hsv); hsv[1] * hsv[2] }
        ?: readWallpaperTint(context).toArgb()
}

private fun dominantOf(context: Context, src: android.graphics.Bitmap): Int {
    val weight = FloatArray(24); val r = FloatArray(24); val g = FloatArray(24); val b = FloatArray(24)
    val hsv = FloatArray(3)
    for (y in 0 until src.height step 3) for (x in 0 until src.width step 3) {
        val c = src.getPixel(x, y)
        android.graphics.Color.colorToHSV(c, hsv)
        val w = hsv[1] * hsv[2]
        val i = (hsv[0] / 15f).toInt().coerceIn(0, 23)
        weight[i] += w
        r[i] += w * android.graphics.Color.red(c); g[i] += w * android.graphics.Color.green(c); b[i] += w * android.graphics.Color.blue(c)
    }
    val i = weight.indices.maxByOrNull { weight[it] } ?: 0
    if (weight[i] < 1f) return systemColor(context)
    return android.graphics.Color.rgb((r[i] / weight[i]).toInt(), (g[i] / weight[i]).toInt(), (b[i] / weight[i]).toInt())
}

/** level 0.5 = warna asli, di bawahnya makin gelap, di atasnya makin cerah. Hue tidak berubah. */
internal fun shadeColor(color: Int, level: Float): Int {
    val t = (level.coerceIn(0f, 1f) - 0.5f) * 2f
    fun ch(shift: Int): Int {
        val v = (color shr shift) and 0xFF
        return (if (t >= 0f) v + (255 - v) * t * 0.45f else v * (1f + t * 0.55f)).toInt().coerceIn(0, 255)
    }
    return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
}

/** Terang logo (40 = asli). Hanya piksel yang lebih terang dari kotak yang diubah; alpha tetap. */
internal fun lightGlyph(bitmap: android.graphics.Bitmap, tile: Int, light: Int) {
    if (light == 40 || !bitmap.isMutable) return
    val w = bitmap.width; val h = bitmap.height
    val px = IntArray(w * h).also { bitmap.getPixels(it, 0, w, 0, 0, w, h) }
    fun luma(r: Int, g: Int, b: Int) = 0.299f * r + 0.587f * g + 0.114f * b
    val k = if (light > 40) (light - 40) / 60f else (light - 40) / 40f * 0.55f
    for (i in px.indices) {
        val p = px[i]
        val f = 1.12f - 0.26f * (i / w) / h
        val bg = IntArray(3) { (((tile shr (16 - 8 * it)) and 0xFF) * f).toInt().coerceAtMost(255) }
        val c = IntArray(3) { (p shr (16 - 8 * it)) and 0xFF }
        val base = luma(bg[0], bg[1], bg[2])
        val glyph = ((luma(c[0], c[1], c[2]) - base - 12f) / (255f - base - 12f).coerceAtLeast(1f) * 2f).coerceIn(0f, 1f)
        if (glyph == 0f) continue
        val out = IntArray(3) { (if (k > 0f) c[it] + (255 - c[it]) * k * glyph else c[it] + (c[it] - bg[it]) * k * glyph).toInt().coerceIn(0, 255) }
        px[i] = (p and 0xFF000000.toInt()) or (out[0] shl 16) or (out[1] shl 8) or out[2]
    }
    bitmap.setPixels(px, 0, w, 0, 0, w, h)
}
