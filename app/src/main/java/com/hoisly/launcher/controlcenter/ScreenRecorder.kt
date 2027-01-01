package com.hoisly.launcher.controlcenter

import android.Manifest
import com.akira.island.core.ChronoInfo
import com.akira.island.core.IslandBus
import com.akira.island.core.RecordingKind
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.view.WindowManager
import android.widget.Toast
import kotlin.math.roundToInt

/** Asks for the microphone (optional) and the system's capture consent, then starts [ScreenRecordService]. */
class ScreenRecordActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        } else consent()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) = consent()

    private fun consent() {
        startActivityForResult(getSystemService(MediaProjectionManager::class.java).createScreenCaptureIntent(), 2)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (resultCode == RESULT_OK && data != null) {
            startForegroundService(
                Intent(this, ScreenRecordService::class.java).putExtra("code", resultCode).putExtra("data", data),
            )
        }
        finish()
    }
}

/** Records the screen (with microphone when allowed) into Movies/Hoisly. Tap the tile or the notification to stop. */
class ScreenRecordService : Service() {
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var recorder: MediaRecorder? = null
    private var file: ParcelFileDescriptor? = null
    private var uri: Uri? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        @Suppress("DEPRECATION")
        val data = intent?.getParcelableExtra<Intent>("data")
        if (data == null) {
            // From the notification: no capture consent attached means "stop".
            stopSelf()
            return START_NOT_STICKY
        }
        if (recording) return START_NOT_STICKY
        val mic = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        runCatching {
            foreground(mic)
            start(intent.getIntExtra("code", 0), data, mic)
        }.onFailure {
            Toast.makeText(this, "Rekam layar gagal: ${it.message}", Toast.LENGTH_LONG).show()
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun foreground(mic: Boolean) {
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("record", "Rekam layar", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(this, 0, Intent(this, javaClass), PendingIntent.FLAG_IMMUTABLE)
        val notification = Notification.Builder(this, "record")
            .setSmallIcon(android.R.drawable.presence_video_online)
            .setContentTitle("Merekam layar")
            .setContentText("Ketuk untuk berhenti")
            .setContentIntent(stop)
            .setOngoing(true)
            .build()
        var type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        if (mic && Build.VERSION.SDK_INT >= 30) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        startForeground(77, notification, type)
    }

    private fun start(code: Int, data: Intent, mic: Boolean) {
        val bounds = getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
        val scale = minOf(1f, 720f / minOf(bounds.width(), bounds.height()))
        val width = (bounds.width() * scale).roundToInt() / 16 * 16
        val height = (bounds.height() * scale).roundToInt() / 16 * 16
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "Hoisly_${System.currentTimeMillis()}.mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/Hoisly")
        }
        val target = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)!!
        uri = target
        file = contentResolver.openFileDescriptor(target, "w")!!
        @Suppress("DEPRECATION")
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else MediaRecorder()
        recorder = r
        if (mic) r.setAudioSource(MediaRecorder.AudioSource.MIC)
        r.setVideoSource(MediaRecorder.VideoSource.SURFACE)
        r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        r.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
        if (mic) {
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioSamplingRate(44_100)
            r.setAudioEncodingBitRate(128_000)
        }
        r.setVideoSize(width, height)
        r.setVideoFrameRate(30)
        r.setVideoEncodingBitRate(6_000_000)
        r.setOutputFile(file!!.fileDescriptor)
        r.prepare()
        val p = getSystemService(MediaProjectionManager::class.java).getMediaProjection(code, data)!!
        projection = p
        p.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { stopSelf() }
        }, Handler(Looper.getMainLooper()))
        display = p.createVirtualDisplay(
            "HoislyRecord", width, height, resources.displayMetrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, r.surface, null, null,
        )
        r.start()
        recording = true
        active.value = true
        showOnIsland()
    }

    /** NotifListener skips Hoisly's own notifications, so the recorder tells the island itself. */
    private fun showOnIsland() {
        val now = System.currentTimeMillis()
        val stop = PendingIntent.getService(this, 0, Intent(this, javaClass), PendingIntent.FLAG_IMMUTABLE)
        IslandBus.chrono.value = IslandBus.chrono.value + (ISLAND_KEY to ChronoInfo(
            key = ISLAND_KEY, pkg = packageName, title = "Merekam layar", icon = null,
            base = now, countDown = false, postTime = now, stop = stop,
            recordingKind = RecordingKind.SCREEN,
        ))
    }

    override fun onDestroy() {
        val saved = recording && runCatching { recorder?.stop() }.isSuccess
        recording = false
        active.value = false
        IslandBus.chrono.value = IslandBus.chrono.value - ISLAND_KEY
        runCatching { recorder?.release() }
        runCatching { display?.release() }
        runCatching { projection?.stop() }
        runCatching { file?.close() }
        if (saved) Toast.makeText(this, "Rekaman disimpan di Movies/Hoisly", Toast.LENGTH_LONG).show()
        else uri?.let { runCatching { contentResolver.delete(it, null, null) } }
        super.onDestroy()
    }

    companion object {
        private const val ISLAND_KEY = "hoisly:screenrecord"

        @Volatile var recording = false
            private set

        /** Observable copy of [recording] for the status bar clock capsule. */
        val active = kotlinx.coroutines.flow.MutableStateFlow(false)

        fun toggle(context: Context) {
            if (recording) context.stopService(Intent(context, ScreenRecordService::class.java))
        }
    }
}
