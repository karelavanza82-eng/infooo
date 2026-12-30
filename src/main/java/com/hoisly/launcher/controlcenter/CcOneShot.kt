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

    private class Ready(
        val image: ImageBitmap, val glass: GlassSource?, val strength: Float,
        val seq: Long, val width: Int, val at: Long,
    )

    @Volatile private var cache: Ready? = null
    @Volatile private var generation = 0
    @Volatile var busy = false
        private set
    private val resume = Runnable { if (!active) CcProjection.resume() }

    fun clearCache() {
        generation++
        cache = null
    }

    /** Lanjutkan aliran setelah animasi tutup selesai, supaya CC tidak ikut terekam. */
    fun resumeSoon() {
        main.removeCallbacks(resume)
        main.postDelayed(resume, 350L)
    }

    /** Buramkan frame di belakang layar selagi CC masih tertutup. */
    fun prepare(context: Context, frame: Bitmap, seq: Long) {
        val strength = ControlCenterPreferences.state.value.blurIntensity
        val at = android.os.SystemClock.uptimeMillis()
        val gen = generation
        busy = true
        worker.execute {
            try {
                if (active) return@execute
                val blurred = runCatching { blur(frame, strength) }.getOrNull() ?: return@execute
                val source = glassOf(frame)
                if (!active && gen == generation) cache = Ready(blurred, source, strength, seq, frame.width, at)
            } finally {
                busy = false
            }
        }
    }

    private fun glassOf(frame: Bitmap): GlassSource? = runCatching {
        WallpaperBlur.fromScreenshot(frame, WallpaperBlur.CC_BODY_RADIUS).also { g ->
            prepareLiquid(g, android.content.res.Resources.getSystem().displayMetrics.density)
        }
    }.getOrNull()

    private const val MAX_WAIT_MS = 500L
    private const val FRAME_MS = 16L

    private val main = Handler(Looper.getMainLooper())
    private val worker = java.util.concurrent.Executors.newSingleThreadExecutor()
    private var session = 0
    @Volatile private var active = false
    private var timeout: Runnable? = null

    /** Dipanggil saat tarikan / ketukan dimulai. */
    fun begin(service: AccessibilityService, strength: Float) {
        // Frame yang baru diambil saat jari menyentuh dipakai lagi saat usapan mulai.
        if (pending || (active && android.os.SystemClock.uptimeMillis() - startedAt < 400L)) return
        // Saklar mati: layar tidak difoto sama sekali, latar selalu wallpaper.
        if (!CcProjection.zeroDelay(service)) {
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
        main.removeCallbacks(resume)
        val ready = cache
        if (ready != null && CcProjection.streaming && ready.strength == strength &&
            ready.width == service.getSystemService(android.view.WindowManager::class.java).maximumWindowMetrics.bounds.width() &&
            (ready.seq == CcProjection.frameSeq || startedAt - ready.at < 1000L)
        ) {
            // Tanpa jeda: blur sudah jadi sebelum diusap.
            image = ready.image
            glass = ready.glass
            pending = false
            CcProjection.pause()
            return
        }
        image = null
        glass = null
        pending = true
        val stop = Runnable { if (my == session) { pending = false; CcProjection.cancel() } }
        timeout = stop
        main.postDelayed(stop, MAX_WAIT_MS)
        // Frame yang sudah ditahan bisa dipakai langsung.
        if (CcProjection.grab(service) { deliver(it, my, strength) }) return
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
        resumeSoon()
    }

    // Satu frame dari sesi MediaProjection; tanpa sesi itu latar memakai wallpaper.
    private fun shoot(service: AccessibilityService, my: Int, strength: Float, retry: Boolean = true) {
        if (my != session || !pending) return
        // Sesi siap (izin diam-diam lewat Shizuku): satu frame hampir seketika. screencap hanya cadangan.
        if (CcProjection.ready && CcProjection.capture(service) { deliver(it, my, strength) }) return
        // screencap lewat Shizuku butuh ratusan ms dan CC tersembunyi selama itu: langsung pakai wallpaper.
        // Sesi diambil perekam layar: foto layar lewat aksesibilitas, rekaman tidak terganggu.
        if (android.os.Build.VERSION.SDK_INT >= 30 && runCatching {
                service.takeScreenshot(android.view.Display.DEFAULT_DISPLAY, worker,
                    object : AccessibilityService.TakeScreenshotCallback {
                        override fun onSuccess(result: AccessibilityService.ScreenshotResult) {
                            val buffer = result.hardwareBuffer
                            val soft = runCatching {
                                Bitmap.wrapHardwareBuffer(buffer, result.colorSpace)?.copy(Bitmap.Config.ARGB_8888, false)
                            }.getOrNull()
                            buffer.close()
                            if (soft != null) deliver(soft, my, strength)
                            else main.post { if (my == session) pending = false }
                        }
                        override fun onFailure(errorCode: Int) {
                            // Android membatasi jarak antar foto layar: coba sekali lagi sebelum jatuh ke wallpaper.
                            if (retry && errorCode == AccessibilityService.ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT) {
                                main.postDelayed({ shoot(service, my, strength, retry = false) }, 340L)
                            } else main.post { if (my == session) pending = false }
                        }
                    })
            }.isSuccess) return
        pending = false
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
