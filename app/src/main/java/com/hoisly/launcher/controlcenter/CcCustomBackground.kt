package com.hoisly.launcher.controlcenter

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.view.WindowManager
import java.io.File
import kotlin.math.max

/** Latar Control Center pilihan pengguna, dipakai saat "Mode tanpa jeda" mati. */
object CcCustomBackground {
    private fun file(context: Context) = File(context.filesDir, "cc_custom_bg.jpg")

    fun exists(context: Context): Boolean = file(context).exists()

    /** Berubah tiap gambar diganti; 0 = tidak ada atau tidak dipakai. */
    fun version(context: Context): Long = if (CcProjection.zeroDelay(context)) 0L else file(context).lastModified()

    fun load(context: Context): Bitmap? = BitmapFactory.decodeFile(file(context).path)

    /** Simpan gambar, dipotong tengah seukuran layar. Panggil di thread kerja. */
    fun save(context: Context, uri: Uri): Boolean = runCatching {
        val screen = context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
        val w = minOf(screen.width(), screen.height())
        val h = max(screen.width(), screen.height())
        val source = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val k = max(w.toFloat() / info.size.width, h.toFloat() / info.size.height)
            decoder.setTargetSize(
                (info.size.width * k).toInt().coerceAtLeast(w),
                (info.size.height * k).toInt().coerceAtLeast(h),
            )
        }
        val cropped = Bitmap.createBitmap(source, (source.width - w) / 2, (source.height - h) / 2, w, h)
        file(context).outputStream().use { cropped.compress(Bitmap.CompressFormat.JPEG, 92, it) }
    }.getOrDefault(false)

    fun clear(context: Context) {
        file(context).delete()
    }
}
