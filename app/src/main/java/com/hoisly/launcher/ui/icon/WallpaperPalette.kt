package com.hoisly.launcher.ui.icon

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import com.hoisly.launcher.ui.glass.WallpaperBlur
import com.hoisly.launcher.ui.widgets.rememberWallpaperTint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val BASE = listOf(Color.WHITE, Color.BLACK)

/** Semua palet warna: putih, hitam, lalu warna yang diambil dari wallpaper. [picture] = wallpaper lockscreen. */
@Composable
internal fun rememberWallpaperPalette(picture: Bitmap? = null): List<Int> {
    val context = LocalContext.current
    val changed = rememberWallpaperTint()
    val colors by produceState(BASE, picture, changed) { value = wallpaperPalette(context, picture) }
    return colors
}

private suspend fun wallpaperPalette(context: Context, picture: Bitmap?): List<Int> = withContext(Dispatchers.Default) {
    val found = runCatching {
        val source = picture ?: WallpaperBlur.loadPreview(context)?.asAndroidBitmap()
        source?.let { if (it.config == Bitmap.Config.HARDWARE) it.copy(Bitmap.Config.ARGB_8888, false) else it }
            ?.let(::extract)
    }.getOrNull().orEmpty().ifEmpty {
        val system = runCatching { WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM) }.getOrNull()
        listOfNotNull(system?.primaryColor, system?.secondaryColor, system?.tertiaryColor).map { it.toArgb() }
    }
    // Varian muda / tua dari warna yang paling berwarna, supaya pilihannya banyak.
    val hsv = FloatArray(3)
    val accent = found.maxByOrNull { Color.colorToHSV(it, hsv); hsv[1] * hsv[2] }
    val shades: List<Int> = if (accent == null) emptyList() else listOf(
        shadeMix(accent, Color.WHITE, 0.6f), shadeMix(accent, Color.WHITE, 0.3f),
        shadeMix(accent, Color.BLACK, 0.2f), shadeMix(accent, Color.BLACK, 0.4f), shadeMix(accent, Color.BLACK, 0.6f),
    )
    val out = BASE.toMutableList()
    (found + shades).forEach { c -> if (out.all { distance(it, c) > 18 * 18 }) out.add(c) }
    out
}

private fun extract(bitmap: Bitmap): List<Int> {
    val count = HashMap<Int, IntArray>() // kunci 5 bit per kanal -> jumlah, r, g, b
    val step = maxOf(1, minOf(bitmap.width, bitmap.height) / 160)
    var total = 0
    for (y in 0 until bitmap.height step step) for (x in 0 until bitmap.width step step) {
        val p = bitmap.getPixel(x, y)
        val key = (Color.red(p) shr 3 shl 10) or (Color.green(p) shr 3 shl 5) or (Color.blue(p) shr 3)
        val b = count.getOrPut(key) { IntArray(4) }
        b[0]++; b[1] += Color.red(p); b[2] += Color.green(p); b[3] += Color.blue(p)
        total++
    }
    val hsv = FloatArray(3)
    val ranked = count.values.filter { it[0] >= maxOf(2, total / 2000) }
        .map { Color.rgb(it[1] / it[0], it[2] / it[0], it[3] / it[0]) to it[0] }
        .sortedByDescending { (c, n) -> Color.colorToHSV(c, hsv); n * (0.15f + hsv[1] * hsv[1] * 4f) }
    val out = ArrayList<Int>()
    for ((c, _) in ranked) {
        if (out.size == 12) break
        if (out.all { distance(it, c) > 30 * 30 }) out.add(c)
    }
    return out
}

private fun distance(a: Int, b: Int): Int {
    val r = Color.red(a) - Color.red(b); val g = Color.green(a) - Color.green(b); val bl = Color.blue(a) - Color.blue(b)
    return r * r + g * g + bl * bl
}

private fun shadeMix(a: Int, b: Int, t: Float): Int {
    fun ch(x: Int, y: Int) = (x + (y - x) * t).toInt()
    return Color.rgb(ch(Color.red(a), Color.red(b)), ch(Color.green(a), Color.green(b)), ch(Color.blue(a), Color.blue(b)))
}
