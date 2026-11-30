package com.hoisly.launcher.lockscreen

import android.app.KeyguardManager
import android.content.Context
import com.hoisly.launcher.controlcenter.Shell
import com.hoisly.launcher.statusbar.CleanBarController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Lock-screen side of Hoisly's single Shizuku grant.
 *
 * It reuses the permission Hide Status Bar already holds ([CleanBarController.hasPermission]),
 * so the user approves Shizuku once for the whole app. While the lock screen is up and the real
 * keyguard is locked, Home / Recents / Back are disabled; leaving restores the status-bar flags
 * that Hide Status Bar needs (or clears everything when it is off), so the two features never
 * overwrite each other.
 *
 * This is not device security. Without Shizuku running the lock screen is just a window.
 */
object LockScreenShizuku {
    private const val NAV_FLAGS = "home recents back"
    private const val BAR_FLAGS = "system-icons clock notification-icons"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex() // keeps engage/release in the order they were requested

    private fun wanted(context: Context): Boolean {
        LockScreenPreferences.init(context)
        return LockScreenPreferences.state.value.let { it.enabled && it.shizukuLock } && CleanBarController.hasPermission()
    }

    /** Blocks navigation, only while Android's keyguard is really showing (never in the settings preview). */
    fun engage(context: Context) {
        val app = context.applicationContext
        if (!wanted(app)) return
        if (app.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked != true) return
        val flags = if (CleanBarController.isActive(app)) "$NAV_FLAGS $BAR_FLAGS" else NAV_FLAGS
        scope.launch { mutex.withLock { Shell.run("cmd statusbar send-disable-flag $flags") } }
    }

    /** Restores the status-bar state that Hide Status Bar wants. Safe to call any time. */
    fun release(context: Context) {
        val app = context.applicationContext
        if (!CleanBarController.hasPermission()) return
        val flags = if (CleanBarController.isActive(app)) BAR_FLAGS else "none"
        scope.launch { mutex.withLock { Shell.run("cmd statusbar send-disable-flag $flags") } }
    }

    /**
     * Called when the accessibility service connects: frees a lock left behind by a crash and keeps
     * Hoisly out of Doze / standby buckets so the lock screen can come up quickly.
     */
    fun onServiceStart(context: Context) {
        val app = context.applicationContext
        if (!CleanBarController.hasPermission()) return
        if (app.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked != true) release(app)
        if (!wanted(app)) return
        val pkg = app.packageName
        scope.launch {
            mutex.withLock {
                Shell.run("cmd deviceidle whitelist +$pkg")
                Shell.run("am set-standby-bucket $pkg active")
            }
        }
    }
}
