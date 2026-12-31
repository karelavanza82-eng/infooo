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
 * HOISLY-CC-ONE-SHOT: satu frame layar per buka Control Center, diblur sendiri, lalu dikunci sampai ditutup.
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

    private fun glassOf(frame: Bitmap): GlassSource? = runCatching {
        WallpaperBlur.fromScreenshot(frame, WallpaperBlur.CC_BODY_RADIUS).also { g ->
            prepareLiquid(g, android.content.res.Resources.getSystem().displayMetrics.density)
        }
    }.getOrNull()

    private const val MAX_WAIT_MS = 900L
    private const val FRAME_MS = 16L

    private val main = Handler(Looper.getMainLooper())
    private var session = 0
    private var active = false
    private var timeout: Runnable? = null

    /** Dipanggil saat tarikan / ketukan dimulai. */
    fun begin(service: AccessibilityService, strength: Float) {
        // Frame yang baru diambil saat jari menyentuh dipakai lagi saat usapan mulai.
        if (pending || (active && android.os.SystemClock.uptimeMillis() - startedAt < 400L)) return
        // Tidak ada tangkapan layar kalau saklar mati, atau blur jendela sistem sudah menanganinya.
        val systemBlur = service.getSystemService(android.view.WindowManager::class.java).isCrossWindowBlurEnabled
        if (systemBlur || !CcProjection.zeroDelay(service)) {
            session++
            active = false
            pending = false
            image = null
            glass = null
            return
        }
        startedAt = android.os.SystemClock.uptimeMillis()
        timeout?.let { main.removeCallbacks(it) }
        val my = ++session
        active = true
        image = null
        glass = null
        pending = true
        val stop = Runnable { if (my == session) { pending = false; CcProjection.stopSession() } }
        timeout = stop
        main.postDelayed(stop, MAX_WAIT_MS)
        // Tunggu satu frame supaya panel benar-benar sudah tidak tergambar.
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
        CcProjection.stopSession()
        timeout?.let { main.removeCallbacks(it) }
        timeout = null
    }

    /** Sumber latar hanya MediaProjection; tanpa itu panel memakai wallpaper. */
    private fun shoot(service: AccessibilityService, my: Int, strength: Float) {
        if (my != session || !pending) return
        if (!CcProjection.oneShot(service) { deliver(it, my, strength) }) pending = false
    }

    /** Dipanggil di thread kerja. Latar buram tampil dulu, kaca tombol menyusul. */
    private fun deliver(soft: Bitmap?, my: Int, strength: Float) {
        // Frame sudah didapat: batas waktu hanya untuk menunggu frame, bukan proses blur.
        main.post { if (my == session && pending) timeout?.let { main.removeCallbacks(it) } }
        val blurred = soft?.let { runCatching { blur(it, strength) }.getOrNull() }
        main.post {
            if (my != session || !pending) return@post
            image = blurred
            pending = false
        }
        val source = soft?.let { glassOf(it) }
        // image == null berarti sesi ini sudah jatuh ke wallpaper.
        main.post { if (my == session && image != null) glass = source }
    }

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
