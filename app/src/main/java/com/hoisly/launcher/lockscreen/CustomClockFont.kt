package com.hoisly.launcher.lockscreen

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import java.io.File

/** Font jam milik pengguna. "Resource id"-nya negatif dan berubah tiap ganti font, supaya cache gambar jam ikut diperbarui. */
internal object CustomClockFont {
    const val FILE = "lock_custom_font"
    var version by mutableIntStateOf(1)
    val res: Int get() = -version

    fun file(ctx: Context) = File(ctx.filesDir, FILE)

    fun typeface(ctx: Context): Typeface? = file(ctx).takeIf { it.isFile }
        ?.let { runCatching { Typeface.Builder(it).build() }.getOrNull() }

    fun import(ctx: Context, uri: Uri): Boolean = runCatching {
        val tmp = File(ctx.cacheDir, "font_import")
        ctx.contentResolver.openInputStream(uri)!!.use { i -> tmp.outputStream().use { i.copyTo(it) } }
        val ok = tmp.length() < 20_000_000L && Typeface.Builder(tmp).build() != null
        if (ok) {
            tmp.copyTo(file(ctx), overwrite = true)
            version++
        }
        tmp.delete()
        ok
    }.getOrDefault(false)
}
