package com.hoisly.launcher.controlcenter

import android.app.Activity
import android.app.AppOpsManager
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.Process
import android.view.WindowManager
import rikka.shizuku.Shizuku

/**
 * HOISLY-CC-PROJECTION: satu sesi MediaProjection yang disimpan. Saat CC dibuka, permukaan dipasang,
 * satu frame diambil, lalu dilepas lagi. Saat diam tidak ada frame yang diproses.
 */
object CcProjection {
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    @Volatile private var reader: ImageReader? = null

    // Mode tanpa jeda: frame terakhir ditahan selama CC tertutup. Hanya disentuh di thread capture.
    private var held: android.media.Image? = null
    private var appContext: Context? = null
    @Volatile var frameSeq = 0L
        private set
    @Volatile private var hasFrame = false
    val streaming: Boolean get() = reader != null && hasFrame
    private const val PREWARM_MS = 500L

    fun zeroDelay(context: Context): Boolean =
        context.getSharedPreferences("cc_capture", Context.MODE_PRIVATE).getBoolean("blur_screen", true)

    fun setZeroDelay(context: Context, value: Boolean) {
        context.getSharedPreferences("cc_capture", Context.MODE_PRIVATE).edit().putBoolean("blur_screen", value).apply()
        appContext = context.applicationContext
        // Saklar ini tidak pernah membuka sesi MediaProjection, jadi tidak ada popup berbagi layar.
        if (!value) CcOneShot.clearCache()
    }

    private fun screen(context: Context) = context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds

    private fun copy(image: android.media.Image): Bitmap {
        val plane = image.planes[0]
        plane.buffer.rewind()
        val padded = Bitmap.createBitmap(plane.rowStride / plane.pixelStride, image.height, Bitmap.Config.ARGB_8888)
        padded.copyPixelsFromBuffer(plane.buffer)
        return Bitmap.createBitmap(padded, 0, 0, image.width, image.height)
    }

    private val prewarm = object : Runnable {
        override fun run() {
            if (CcOneShot.busy) { worker.postDelayed(this, PREWARM_MS); return }
            val image = held ?: return
            val bitmap = runCatching { copy(image) }.getOrNull() ?: return
            appContext?.let { CcOneShot.prepare(it, bitmap, frameSeq) }
        }
    }

    /** Alirkan layar selama CC tertutup. Dipanggil di main thread. */
    fun resume() {
        val context = appContext ?: return
        val d = display ?: return
        if (reader != null || !zeroDelay(context)) return
        runCatching {
            val bounds = screen(context)
            val r = ImageReader.newInstance(bounds.width(), bounds.height(), PixelFormat.RGBA_8888, 3)
            reader = r
            r.setOnImageAvailableListener({ source ->
                if (reader !== r) return@setOnImageAvailableListener
                val next = runCatching { source.acquireLatestImage() }.getOrNull() ?: return@setOnImageAvailableListener
                held?.close()
                held = next
                frameSeq++
                hasFrame = true
                // Tunda selama layar masih bergerak, supaya tidak mengganggu scroll/animasi.
                worker.removeCallbacks(prewarm)
                worker.postDelayed(prewarm, PREWARM_MS)
            }, worker)
            d.resize(bounds.width(), bounds.height(), context.resources.displayMetrics.densityDpi)
            d.setSurface(r.surface)
        }.onFailure { detach() }
    }

    fun pause() = detach()

    /** Ambil frame yang sudah ditahan tanpa menunggu capture baru, lalu jeda aliran. */
    fun grab(context: Context, done: (Bitmap?) -> Unit): Boolean {
        val r = reader ?: return false
        val bounds = screen(context)
        if (!hasFrame || r.width != bounds.width() || r.height != bounds.height()) return false
        worker.post { done(held?.let { runCatching { copy(it) }.getOrNull() }) }
        detach() // penutupan diantre setelah penyalinan di atas
        return true
    }
    private val main = Handler(Looper.getMainLooper())
    private val thread by lazy { HandlerThread("hoisly-cc-capture").apply { start() } }
    private val worker by lazy { Handler(thread.looper) }
    private var starting = false
    private var asked = false

    val ready: Boolean get() = display != null

    private var watching = false

    /** Siapkan sesi begitu Shizuku tersambung atau diizinkan, tanpa menunggu jeda tetap. */
    fun watch(context: Context) {
        if (watching) return
        watching = true
        val app = context.applicationContext
        runCatching {
            Shizuku.addBinderReceivedListenerSticky({ main.post { ensure(app) } }, main)
            Shizuku.addRequestPermissionResultListener({ _, result ->
                if (result == PackageManager.PERMISSION_GRANTED) main.post { starting = false; ensure(app) }
            }, main)
        }
    }

    /** Sesi diambil alih aplikasi lain (mis. perekam layar): jangan direbut lagi sampai HP dikunci dan dibuka. */
    @Volatile var yielded = false

    /** null = tidak bisa dicek, true = masih ada sesi rekam/cast, false = sudah bebas. */
    private fun projectionBusy(): Boolean? {
        return runCatching {
        if (!Shizuku.pingBinder() || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) return null
        val method = Shizuku::class.java.getDeclaredMethod(
            "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java,
        )
        method.isAccessible = true
        val process = method.invoke(null, arrayOf("dumpsys", "media_projection"), null, null) as java.lang.Process
        val lines = process.inputStream.bufferedReader().readLines()
        process.waitFor()
        val head = lines.indexOfFirst { it.trim().startsWith("Media Projection:") }
        if (head < 0) return null
        val value = lines[head].substringAfter(':').trim().ifEmpty { lines.getOrNull(head + 1)?.trim().orEmpty() }
        value != "null"
        }.getOrNull()
    }

    private var recorderWatch: Runnable? = null

    /**
     * Cek tiap 3 detik sampai perekam selesai, lalu sambungkan lagi sendiri. Hanya tersambung lagi kalau
     * sesi aplikasi lain pernah terlihat, jadi tombol "berhenti berbagi" dari pengguna tetap dihormati.
     */
    private fun watchRecorder(app: Context) {
        recorderWatch?.let { worker.removeCallbacks(it) }
        var seen = false
        var idle = 0
        val check = object : Runnable {
            override fun run() {
                if (!yielded) return
                when (projectionBusy()) {
                    true -> seen = true
                    false -> if (seen) {
                        main.post { yielded = false; ensure(app) }
                        return
                    } else if (++idle >= 3) return
                    null -> return
                }
                worker.postDelayed(this, 3000L)
            }
        }
        recorderWatch = check
        worker.postDelayed(check, 1000L)
    }

    private fun allowed(context: Context): Boolean = runCatching {
        context.getSystemService(AppOpsManager::class.java)
            .unsafeCheckOpNoThrow("android:project_media", Process.myUid(), context.packageName) == AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)

    /** Izin diam-diam lewat Shizuku, seperti APK referensi. */
    private fun grant(context: Context) {
        runCatching {
            if (!Shizuku.pingBinder() || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) return
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java,
            )
            method.isAccessible = true
            val command = arrayOf("appops", "set", context.packageName, "PROJECT_MEDIA", "allow")
            (method.invoke(null, command, null, null) as java.lang.Process).waitFor()
        }
    }

    // HOISLY-NO-CAST-INDICATOR: sesi MediaProjection yang disimpan hidup (fun ensure() lama) membuat Android
    // menganggap Hoisly SEDANG berbagi/merekam layar terus-menerus selama service hidup, sehingga ikon "cast"
    // di status bar dan dialog "Hentikan berbagi layar?" bisa muncul kapan saja, walau tidak ada frame yang
    // benar-benar diambil saat itu. Ini bukan bug di sisi Android, dan tidak bisa disembunyikan selama objek
    // MediaProjection masih hidup (makin ketat sejak Android 14, demi privasi). Satu-satunya cara agar indikator
    // itu tidak pernah muncul adalah TIDAK pernah membuka sesi MediaProjection untuk alur blur instan ini: ensure()
    // dibuat tidak aktif, sehingga CcOneShot.shoot() di bawah otomatis selalu jatuh ke AccessibilityService
    // .takeScreenshot() (API 30+) — screenshot sekali-ambil yang TIDAK pernah membuat sesi berbagi layar.
    // Ini juga yang dipakai APK referensi (Mega Glass Control Center): accessibility_service.xml mereka punya
    // android:canTakeScreenshot="true" dan tidak ada sesi MediaProjection yang dibuka untuk blur Control Center-nya;
    // izin FOREGROUND_SERVICE_MEDIA_PROJECTION di manifest mereka untuk fitur lain (perekam layar sungguhan),
    // yang memang wajar menampilkan dialog itu. Konsekuensinya: frame blur Hoisly tidak lagi "instan nol-delay",
    // tapi menunggu takeScreenshot() (biasanya puluhan-ratusan ms, masih di bawah MAX_WAIT_MS) — ini yang dipilih
    // Mega Glass CC juga, dan harga yang wajar untuk menghilangkan popup sepenuhnya.
    private const val LIVE_SESSION_DISABLED = true

    /** Siapkan sesi saat CC tertutup. Tanpa Shizuku, dialog izin muncul paling banyak sekali per proses. */
    fun ensure(context: Context) {
        if (LIVE_SESSION_DISABLED) return
        if (ready || starting || yielded) return
        if (context.getSystemService(KeyguardManager::class.java).isKeyguardLocked) return
        starting = true
        main.postDelayed({ starting = false }, 2500L)
        val app = context.applicationContext
        worker.post {
            if (!allowed(app)) grant(app)
            val silent = allowed(app)
            main.post {
                if (silent || !asked) {
                    if (!silent) asked = true
                    runCatching {
                        context.startActivity(Intent(context, CcProjectionActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
            }
        }
    }

    internal fun attach(context: Context, code: Int, data: Intent) {
        val p = context.getSystemService(MediaProjectionManager::class.java).getMediaProjection(code, data) ?: return
        p.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                // Sesi lama yang digantikan tidak boleh mematikan sesi baru.
                if (projection !== p) return
                yielded = !context.getSystemService(KeyguardManager::class.java).isKeyguardLocked
                release()
                ShadeService.running?.stopForeground(Service.STOP_FOREGROUND_REMOVE)
                if (yielded) watchRecorder(context.applicationContext)
            }
        }, main)
        val bounds = context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
        projection = p
        display = p.createVirtualDisplay(
            "HoislyCc", bounds.width(), bounds.height(), context.resources.displayMetrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, null, null, null,
        )
        starting = false
        appContext = context.applicationContext
        CcOneShot.resumeSoon()
    }

    internal fun release() {
        CcOneShot.clearCache()
        detach()
        runCatching { display?.release() }
        display = null
        val old = projection
        projection = null
        runCatching { old?.stop() }
        starting = false
    }

    private fun detach() {
        runCatching { display?.setSurface(null) }
        val old = reader ?: return
        reader = null
        hasFrame = false
        // Ditutup di thread capture: menutup dari main saat frame sedang disalin bisa crash native.
        worker.post {
            worker.removeCallbacks(prewarm)
            runCatching { held?.close() }
            held = null
            runCatching { old.close() }
        }
    }

    /** Satu frame layar, dipanggil di main thread. [done] jalan di thread capture. */
    fun capture(context: Context, done: (Bitmap?) -> Unit): Boolean {
        val d = display ?: return false
        return runCatching {
            detach()
            val bounds = context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
            val w = bounds.width()
            val h = bounds.height()
            val r = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
            reader = r
            var taken = false
            r.setOnImageAvailableListener({ source ->
                if (taken) return@setOnImageAvailableListener
                val bitmap = runCatching {
                    source.acquireLatestImage()?.use { image ->
                        val plane = image.planes[0]
                        val padded = Bitmap.createBitmap(plane.rowStride / plane.pixelStride, h, Bitmap.Config.ARGB_8888)
                        padded.copyPixelsFromBuffer(plane.buffer)
                        Bitmap.createBitmap(padded, 0, 0, w, h)
                    }
                }.getOrNull() ?: return@setOnImageAvailableListener
                taken = true
                main.post { if (reader === r) detach() }
                done(bitmap)
            }, worker)
            d.resize(w, h, context.resources.displayMetrics.densityDpi)
            d.setSurface(r.surface)
        }.isSuccess
    }

    /** Batalkan frame yang belum datang. */
    fun cancel() = detach()

    internal fun foreground(service: Service) {
        service.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("ccblur", "Blur Control Center", NotificationManager.IMPORTANCE_MIN))
        val notification = Notification.Builder(service, "ccblur")
            .setSmallIcon(android.R.drawable.presence_video_online)
            .setContentTitle("Blur Control Center aktif")
            .setOngoing(true)
            .build()
        service.startForeground(78, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
    }
}

class CcProjectionActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return
        val manager = getSystemService(MediaProjectionManager::class.java)
        // Android 14+: paksa seluruh layar, bukan "satu aplikasi".
        val intent = if (android.os.Build.VERSION.SDK_INT >= 34) {
            manager.createScreenCaptureIntent(android.media.projection.MediaProjectionConfig.createConfigForDefaultDisplay())
        } else manager.createScreenCaptureIntent()
        startActivityForResult(intent, 1)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (resultCode == RESULT_OK && data != null) {
            ShadeService.running?.let { service ->
                runCatching {
                    CcProjection.foreground(service)
                    CcProjection.release()
                    CcProjection.attach(service, resultCode, data)
                }.onFailure {
                    com.hoisly.launcher.CrashLog.note(it)
                    service.stopForeground(Service.STOP_FOREGROUND_REMOVE)
                }
            }
        }
        finish()
    }
}
