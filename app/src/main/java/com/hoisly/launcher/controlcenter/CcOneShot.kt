package com.hoisly.launcher.controlcenter

import android.accessibilityservice.AccessibilityService
import android.content.Context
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

    private var startedAt = 0L

    private const val MAX_WAIT_MS = 150L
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
        image = null
        glass = null
        CcProjection.cancel()
        timeout?.let { main.removeCallbacks(it) }
        timeout = null
    }

    // Satu frame dari sesi MediaProjection; tanpa sesi itu latar memakai wallpaper.
    private fun shoot(service: AccessibilityService, my: Int, strength: Float) {
        if (my != session || !pending) return
        // Sesi siap (izin diam-diam lewat Shizuku): satu frame hampir seketika. screencap hanya cadangan.
        if (CcProjection.ready && CcProjection.capture(service) { deliver(it, my, strength) }) return
        // screencap lewat Shizuku butuh ratusan ms dan CC tersembunyi selama itu: langsung pakai wallpaper.
        pending = false
    }

    /** Dipanggil di thread kerja. Latar buram dan kaca tombol tampil bersamaan, jadi warnanya tidak berganti. */
    private fun deliver(soft: Bitmap?, my: Int, strength: Float) {
        val blurred = soft?.let { runCatching { blur(it, strength) }.getOrNull() }
        val source = soft?.let {
            runCatching {
                WallpaperBlur.fromScreenshot(it, WallpaperBlur.CC_BODY_RADIUS).also { g ->
                    prepareLiquid(g, android.content.res.Resources.getSystem().displayMetrics.density)
                }
            }.getOrNull()
        }
        main.post {
            if (my != session || !pending) return@post
            image = blurred
            glass = source
            pending = false
        }
    }

    private fun blur(soft: Bitmap, strength: Float): ImageBitmap {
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
