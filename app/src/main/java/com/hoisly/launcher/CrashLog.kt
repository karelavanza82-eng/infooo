package com.hoisly.launcher

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import java.io.File

/**
 * Records why Hoisly died or a background task failed, as Download/hoisly-log-*.txt,
 * so the cause can be read on the phone without a computer.
 */
object CrashLog {
    private var app: Context? = null
    private val seen = HashSet<String>()

    fun install(context: Context) {
        val c = context.applicationContext ?: context
        app = c
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { pending(c).writeText("Thread: ${thread.name}\n${Log.getStackTraceString(error)}") }
            previous?.uncaughtException(thread, error)
        }
        Thread { runCatching { reportLastExit(c) } }.start()
    }

    /** A failure that was caught, so the process stays alive. Written once per error type. */
    fun note(error: Throwable) {
        Log.e("HoislyCrash", "background task failed", error)
        val c = app ?: return
        if (!synchronized(seen) { seen.add(error.javaClass.name) }) return
        Thread { runCatching { save(c, "Caught error\n" + Log.getStackTraceString(error)) } }.start()
    }

    private fun pending(c: Context) = File(c.filesDir, "last_crash.txt")

    private fun reportLastExit(c: Context) {
        val report = StringBuilder()
        val crash = pending(c)
        if (crash.exists()) report.append(crash.readText()).append("\n")
        if (Build.VERSION.SDK_INT >= 30) {
            val prefs = c.getSharedPreferences("crash_log", Context.MODE_PRIVATE)
            val since = prefs.getLong("seen", 0L)
            val exits = c.getSystemService(ActivityManager::class.java)
                .getHistoricalProcessExitReasons(null, 0, 8)
                .filter { it.timestamp > since && it.reason != ApplicationExitInfo.REASON_EXIT_SELF }
            for (e in exits) {
                report.append("Exit ${java.util.Date(e.timestamp)} reason=${e.reason} status=${e.status} ")
                    .append("importance=${e.importance} pss=${e.pss}KB ${e.description}\n")
            }
            exits.maxOfOrNull { it.timestamp }?.let { prefs.edit().putLong("seen", it).apply() }
        }
        if (report.isNotEmpty()) save(c, report.toString())
        crash.delete()
    }

    private fun save(c: Context, text: String) {
        if (Build.VERSION.SDK_INT < 29) return
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "hoisly-log-${System.currentTimeMillis()}.txt")
            put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
        }
        val uri = c.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return
        c.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
    }
}
