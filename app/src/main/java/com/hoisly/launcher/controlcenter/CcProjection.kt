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
import android.os.IBinder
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
    private var reader: ImageReader? = null
    private val main = Handler(Looper.getMainLooper())
    private val thread by lazy { HandlerThread("hoisly-cc-capture").apply { start() } }
    private val worker by lazy { Handler(thread.looper) }
    private var starting = false
    private var asked = false

    val ready: Boolean get() = display != null

    /** Sesi diambil alih aplikasi lain (mis. perekam layar): jangan direbut lagi sampai HP dikunci dan dibuka. */
    @Volatile var yielded = false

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

    /** Siapkan sesi saat CC tertutup. Tanpa Shizuku, dialog izin muncul paling banyak sekali per proses. */
    fun ensure(context: Context) {
        if (ready || starting || yielded) return
        if (context.getSystemService(KeyguardManager::class.java).isKeyguardLocked) return
        starting = true
        main.postDelayed({ starting = false }, 8000L)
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
                context.stopService(Intent(context, CcProjectionService::class.java))
            }
        }, main)
        val bounds = context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
        projection = p
        display = p.createVirtualDisplay(
            "HoislyCc", bounds.width(), bounds.height(), context.resources.displayMetrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, null, null, null,
        )
        starting = false
    }

    internal fun release() {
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
        runCatching { reader?.close() }
        reader = null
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
        startActivityForResult(getSystemService(MediaProjectionManager::class.java).createScreenCaptureIntent(), 1)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (resultCode == RESULT_OK && data != null) {
            startForegroundService(Intent(this, CcProjectionService::class.java).putExtra("code", resultCode).putExtra("data", data))
        }
        finish()
    }
}

class CcProjectionService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        @Suppress("DEPRECATION")
        val data = intent?.getParcelableExtra<Intent>("data")
        if (data == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        runCatching {
            CcProjection.foreground(this)
            CcProjection.release()
            CcProjection.attach(this, intent.getIntExtra("code", 0), data)
        }.onFailure { stopSelf() }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        CcProjection.release()
        super.onDestroy()
    }
}
