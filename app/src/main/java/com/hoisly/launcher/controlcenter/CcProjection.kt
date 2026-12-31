package com.hoisly.launcher.controlcenter

import android.app.Activity
import android.app.AppOpsManager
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
 * HOISLY-CC-PROJECTION: sesi MediaProjection sekali pakai. Saat CC dibuka, sesi dibuat,
 * satu frame diambil, lalu sesi langsung dihentikan. Izinnya diberikan diam-diam lewat Shizuku.
 */
object CcProjection {
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var pendingShot: ((Bitmap?) -> Unit)? = null

    private val main = Handler(Looper.getMainLooper())
    private val thread by lazy { HandlerThread("hoisly-cc-capture").apply { start() } }
    private val worker by lazy { Handler(thread.looper) }
    private var watching = false

    /** Saklar "Mode tanpa jeda": mati berarti layar tidak pernah ditangkap. */
    fun zeroDelay(context: Context): Boolean =
        context.getSharedPreferences("cc_capture", Context.MODE_PRIVATE).getBoolean("blur_screen", true)

    fun setZeroDelay(context: Context, value: Boolean) {
        context.getSharedPreferences("cc_capture", Context.MODE_PRIVATE).edit().putBoolean("blur_screen", value).apply()
        if (value) ensure(context) else stopSession()
    }

    /** Siapkan izin begitu Shizuku tersambung atau diizinkan. */
    fun watch(context: Context) {
        if (watching) return
        watching = true
        val app = context.applicationContext
        runCatching {
            Shizuku.addBinderReceivedListenerSticky({ ensure(app) }, main)
            Shizuku.addRequestPermissionResultListener({ _, result ->
                if (result == PackageManager.PERMISSION_GRANTED) ensure(app)
            }, main)
        }
    }

    /** Berikan izin tangkap layar lewat Shizuku kalau belum ada. Tidak menampilkan dialog. */
    fun ensure(context: Context) {
        val app = context.applicationContext
        if (zeroDelay(app)) worker.post { if (!allowed(app)) grant(app) }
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

    /**
     * Ambil satu frame layar. [done] jalan di thread capture. false = tidak bisa (izin belum ada
     * atau perekam layar Hoisly sedang merekam, karena sesi baru akan mematikan rekaman).
     */
    fun oneShot(context: Context, done: (Bitmap?) -> Unit): Boolean {
        if (!allowed(context) || ScreenRecordService.recording) return false
        pendingShot = done
        return runCatching {
            context.startActivity(
                Intent(context, CcProjectionActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
            )
        }.onFailure { pendingShot = null }.isSuccess
    }

    /** false = permintaan sudah dibatalkan, jangan buka sesi. */
    internal val wanted: Boolean get() = pendingShot != null

    internal fun shoot(context: Context, code: Int, data: Intent) {
        val done = pendingShot ?: return
        release()
        val p = context.getSystemService(MediaProjectionManager::class.java).getMediaProjection(code, data) ?: return
        projection = p
        p.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                if (projection === p) stopSession()
            }
        }, main)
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
            main.post { if (reader === r) stopSession() }
            done(bitmap)
        }, worker)
        display = p.createVirtualDisplay(
            "HoislyCc", w, h, context.resources.displayMetrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, r.surface, null, null,
        )
        pendingShot = null
    }

    /** Batalkan permintaan dan tutup sesi. */
    fun stopSession() {
        pendingShot = null
        release()
        ShadeService.running?.stopForeground(Service.STOP_FOREGROUND_REMOVE)
    }

    private fun release() {
        runCatching { display?.release() }
        display = null
        val oldReader = reader
        reader = null
        // Ditutup di thread capture: menutup saat frame sedang disalin bisa crash native.
        if (oldReader != null) worker.post { runCatching { oldReader.close() } }
        val oldProjection = projection
        projection = null
        runCatching { oldProjection?.stop() }
    }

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
        // Tanpa area kosong di bawah bilah status / kamera punch-hole.
        window.setDecorFitsSystemWindows(false)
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
        if (resultCode == RESULT_OK && data != null && CcProjection.wanted) {
            ShadeService.running?.let { service ->
                runCatching {
                    CcProjection.foreground(service)
                    CcProjection.shoot(service, resultCode, data)
                }.onFailure {
                    com.hoisly.launcher.CrashLog.note(it)
                    CcProjection.stopSession()
                }
            }
        }
        finish()
    }
}
