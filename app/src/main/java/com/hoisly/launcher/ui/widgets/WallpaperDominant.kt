package com.hoisly.launcher.ui.widgets

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import com.hoisly.launcher.ui.glass.WallpaperBlur
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Warna yang paling banyak menutupi wallpaper Home. Wallpaper bergerak atau yang tidak terbaca
 * memakai warna utama dari sistem.
 */
internal suspend fun dominantWallpaperColor(context: Context): Color = withContext(Dispatchers.Default) {
    runCatching {
        if (WallpaperManager.getInstance(context).wallpaperInfo != null) return@runCatching null
        val full = WallpaperBlur.loadFull(context)?.asAndroidBitmap() ?: return@runCatching null
        val soft = if (full.config == Bitmap.Config.HARDWARE) full.copy(Bitmap.Config.ARGB_8888, false) else full
        val small = Bitmap.createScaledBitmap(soft, 72, 156, true)
        val px = IntArray(72 * 156).also { small.getPixels(it, 0, 72, 0, 0, 72, 156) }
        Color(dominantArgb(px))
    }.getOrNull() ?: readWallpaperTint(context)
}

/** Kelompok warna terbesar (beserta tetangganya, supaya gradasi tidak terpecah), lalu dirata-rata. */
internal fun dominantArgb(px: IntArray): Int {
    val count = IntArray(4096)
    fun bin(p: Int) = (((p shr 20) and 15) shl 8) or (((p shr 12) and 15) shl 4) or ((p shr 4) and 15)
    for (p in px) count[bin(p)]++
    fun near(a: Int, b: Int) = (0..8 step 4).all { kotlin.math.abs(((a shr it) and 15) - ((b shr it) and 15)) <= 1 }
    val used = count.indices.filter { count[it] > 0 }
    val best = used.maxByOrNull { c -> used.sumOf { if (near(c, it)) count[it] else 0 } } ?: return 0xFF3A3A44.toInt()
    var r = 0L
    var g = 0L
    var b = 0L
    var n = 0
    for (p in px) if (near(best, bin(p))) {
        r += (p shr 16) and 0xFF
        g += (p shr 8) and 0xFF
        b += p and 0xFF
        n++
    }
    return (0xFF shl 24) or ((r / n).toInt() shl 16) or ((g / n).toInt() shl 8) or (b / n).toInt()
}
