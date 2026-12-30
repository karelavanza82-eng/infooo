package com.hoisly.launcher.statusbar

import android.content.Context
import com.akira.island.core.IslandBus
import com.hoisly.launcher.controlcenter.Shell
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku

/**
 * One-time setup as soon as Shizuku is running and allows Hoisly: hides the system status bar,
 * turns off heads-up popups and enables "hide system icons". It runs once, so a user who later
 * switches any of these off is not overridden.
 */
object ShizukuAutoSetup {
    private const val PREFS = "hoisly_shizuku_auto"
    private const val DONE = "done"
    private val running = AtomicBoolean(false)
    private val asked = AtomicBoolean(false)

    fun start(context: Context) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // Build v4/v5 sempat membatalkan pengaturan otomatis; jalankan lagi sekali.
        if (prefs.getBoolean("reverted", false)) prefs.edit().clear().apply()
        runCatching {
            Shizuku.addBinderReceivedListenerSticky { attempt(app) }
            Shizuku.addRequestPermissionResultListener { _, _ -> attempt(app) }
        }
    }

    private fun attempt(app: Context) {
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(DONE, false)) {
            // Penjaga uninstall hilang setelah HP restart: hidupkan lagi begitu Shizuku aktif.
            IslandBus.scope.launch(Dispatchers.IO) { CleanBarController.ensureGuard(app) }
            return
        }
        if (!CleanBarController.hasPermission()) {
            // Shizuku shows its own Allow dialog; ask only once per process.
            if (asked.compareAndSet(false, true)) CleanBarController.requestPermission()
            return
        }
        if (!running.compareAndSet(false, true)) return
        IslandBus.scope.launch(Dispatchers.IO) {
            try {
                Shell.run("pm grant ${app.packageName} ${SystemIconHider.PERMISSION}")
                StatusBarStore.init(app)
                StatusBarStore.update { it.copy(hideSystemIcons = true) }
                Shell.run("settings put global heads_up_notifications_enabled 0")
                if (CleanBarController.apply(app, true).isSuccess) prefs.edit().putBoolean(DONE, true).apply()
            } finally {
                running.set(false)
            }
        }
    }
}
