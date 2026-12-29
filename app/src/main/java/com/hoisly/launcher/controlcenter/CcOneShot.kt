package com.hoisly.launcher.controlcenter

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.hoisly.launcher.ui.glass.GlassSource
import com.hoisly.launcher.ui.glass.WallpaperBlur
import java.nio.ByteBuffer
import java.nio.ByteOrder
import rikka.shizuku.Shizuku

/**
 * HOISLY-CC-ONE-SHOT: satu screenshot per buka Control Center, diblur sendiri, lalu dikunci sampai ditutup.
 * Selama menunggu ([pending]) panel tidak digambar, jadi CC tidak ikut terfoto dan tidak ada gambar sementara.
 * Gagal atau terlalu lama: sesi itu memakai wallpaper, tanpa ganti di tengah jalan.
 */
object CcOneShot {
    var image by mutableStateOf<ImageBitmap?>(null)
        private set
    var glass by mutableStateOf<GlassSource?>(null)
        private set
    var pending by mutableStateOf(false)
        private set

    /** Frame sudah didapat, gambar buramnya masih diolah. */
    var processing by mutableStateOf(false)
        private set
    private var startedAt = 0L

    private const val MAX_WAIT_MS = 1500L
    private const val FRAME_MS = 16L

    private val main = Handler(Looper.getMainLooper())
    private val worker = java.util.concurrent.Executors.newSingleThreadExecutor()
    private var session = 0
    private var active = false
    private var timeout: Runnable? = null

    /** Dipanggil saat tarikan / ketukan dimulai. */
    fun begin(service: AccessibilityService, strength: Float) {
        // Frame yang baru diambil saat jari menyentuh dipakai lagi saat usapan mulai.
        if (pending || (active && android.os.SystemClock.uptimeMillis() - startedAt < 400L)) return
        startedAt = android.os.SystemClock.uptimeMillis()
        processing = false
        timeout?.let { main.removeCallbacks(it) }
        val my = ++session
        active = true
        image = null
        glass = null
        pending = true
        val stop = Runnable { if (my == session) { pending = false; CcProjection.cancel() } }
        timeout = stop
        main.postDelayed(stop, MAX_WAIT_MS)
        // Tunggu satu dua frame supaya panel benar-benar sudah tidak tergambar.
        main.postDelayed({ shoot(service, my, strength) }, FRAME_MS)
    }

    fun beginIfIdle(service: AccessibilityService, strength: Float) {
        if (!active) begin(service, strength)
    }

    fun end() {
        session++
        active = false
        pending = false
        processing = false
        image = null
        CcProjection.cancel()
        glass = null
        timeout?.let { main.removeCallbacks(it) }
        timeout = null
    }

    // Screenshot lewat Shizuku (screencap mentah): tanpa aksesibilitas dan tanpa sesi rekam layar.
    private fun shoot(service: AccessibilityService, my: Int, strength: Float) {
        if (my != session || !pending) return
        // Cara utama (seperti Mega Glass): satu frame dari sesi MediaProjection yang sudah siap.
        if (CcProjection.ready && CcProjection.capture(service) { deliver(it, my, strength) }) return
        worker.execute { deliver(runCatching { screencap() }.getOrNull(), my, strength) }
    }

    /** Dipanggil di thread kerja. Tombol langsung tampil, blur latar menyusul, kaca tombol paling akhir. */
    private fun deliver(soft: Bitmap?, my: Int, strength: Float) {
        main.post {
            if (my != session || !pending) return@post
            processing = soft != null
            pending = false
        }
        if (soft == null) return
        val blurred = runCatching { blur(soft, strength) }.getOrNull()
        main.post {
            if (my != session) return@post
            image = blurred
            processing = false
        }
        val source = runCatching {
            WallpaperBlur.fromScreenshot(soft, WallpaperBlur.CC_BODY_RADIUS).also {
                prepareLiquid(it, android.content.res.Resources.getSystem().displayMetrics.density)
            }
        }.getOrNull()
        main.post { if (my == session) glass = source }
    }

    private fun screencap(): Bitmap? {
        if (!Shizuku.pingBinder() || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) return null
        val method = Shizuku::class.java.getDeclaredMethod(
            "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java,
        )
        method.isAccessible = true
        val process = method.invoke(null, arrayOf("screencap"), null, null) as java.lang.Process
        val data = try { process.inputStream.readBytes() } finally { process.destroy() }
        if (data.size < 16) return null
        val head = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        val width = head.getInt(0)
        val height = head.getInt(4)
        // Hanya RGBA_8888 (1) / RGBX_8888 (2).
        if (width <= 0 || height <= 0 || head.getInt(8) !in 1..2) return null
        val size = width.toLong() * height * 4
        val offset = data.size - size // header 12 atau 16 byte, tergantung versi Android
        if (offset != 12L && offset != 16L) return null
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            copyPixelsFromBuffer(ByteBuffer.wrap(data, offset.toInt(), size.toInt()))
        }
    }

    private fun blur(soft: Bitmap, strength: Float): ImageBitmap {
        val small = Bitmap.createScaledBitmap(soft, (soft.width / 6).coerceAtLeast(1), (soft.height / 6).coerceAtLeast(1), true)
        val density = android.content.res.Resources.getSystem().displayMetrics.density
        val radius = (72f * strength.coerceIn(0f, 1f) * density / 6).toInt().coerceIn(1, 60)
        val blurred = WallpaperBlur.blurCopy(small, radius)
        val out = Bitmap.createBitmap(blurred.width, blurred.height, Bitmap.Config.ARGB_8888)
        val paint = Paint().apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(1.6f) })
        }
        Canvas(out).drawBitmap(blurred, 0f, 0f, paint)
        return out.asImageBitmap()
    }
}
