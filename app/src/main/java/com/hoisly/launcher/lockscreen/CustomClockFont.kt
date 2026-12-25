package com.hoisly.launcher.lockscreen

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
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

    /** Koleksi font. Font yang sedang dipakai tetap disalin ke [FILE], jadi perender jam tidak berubah. */
    private fun dir(ctx: Context) = File(ctx.filesDir, "lock_fonts").apply { mkdirs() }

    fun list(ctx: Context): List<File> {
        // Font lama (versi 1 slot) dimasukkan ke koleksi supaya tidak hilang.
        val active = file(ctx)
        if (active.isFile && dir(ctx).listFiles().orEmpty().none { sameContent(it, active) }) {
            runCatching { active.copyTo(File(dir(ctx), "Font lama ${System.currentTimeMillis()}")) }
        }
        return dir(ctx).listFiles().orEmpty().sortedBy { it.name.lowercase() }
    }

    fun isActive(ctx: Context, font: File): Boolean = file(ctx).let { it.isFile && sameContent(it, font) }

    private fun sameContent(a: File, b: File) =
        a.length() == b.length() && runCatching { a.readBytes().contentEquals(b.readBytes()) }.getOrDefault(false)

    fun select(ctx: Context, font: File): Boolean = runCatching {
        list(ctx) // amankan font aktif lama sebelum ditimpa
        font.copyTo(file(ctx), overwrite = true)
        version++
    }.isSuccess

    fun delete(ctx: Context, font: File) {
        if (isActive(ctx, font)) file(ctx).delete()
        font.delete()
        version++
    }

    /** Menambah font ke koleksi lalu langsung memakainya. */
    fun import(ctx: Context, uri: Uri): Boolean = runCatching {
        val tmp = File(ctx.cacheDir, "font_import")
        ctx.contentResolver.openInputStream(uri)!!.use { i -> tmp.outputStream().use { i.copyTo(it) } }
        val ok = tmp.length() < 20_000_000L && Typeface.Builder(tmp).build() != null
        val done = ok && run {
            val name = displayName(ctx, uri)
            val target = list(ctx).firstOrNull { sameContent(it, tmp) }
                ?: generateSequence(1) { it + 1 }
                    .map { File(dir(ctx), if (it == 1) name else "$name ($it)") }
                    .first { !it.exists() }
                    .also { tmp.copyTo(it) }
            select(ctx, target)
        }
        tmp.delete()
        done
    }.getOrDefault(false)

    private fun displayName(ctx: Context, uri: Uri): String = runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    }.getOrNull()?.substringBeforeLast('.')?.replace('/', '_')?.trim()?.take(60)?.ifEmpty { null } ?: "Font"
}
