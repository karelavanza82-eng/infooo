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
 * Lock-screen side of Hoisly's single Shizuku grant ("strict mode").
 *
 * Switch OFF  -> the Hoisly lock screen is a plain overlay: Home / Recents stay usable.
 * Switch ON   -> Home / Recents / Back are disabled through SystemUI, and [LockScreenGuard] pulls the lock
 *                screen back if a ROM ignores those flags. The only way out is Android's own unlock step.
 *
 * It reuses the permission Hide Status Bar already holds ([CleanBarController.hasPermission]), so the user
 * approves Shizuku once for the whole app. Leaving restores the status-bar flags Hide Status Bar needs (or
 * clears everything when it is off), so the two features never overwrite each other.
 *
 * This is not device security. Without Shizuku running the lock screen is just a window.
 */
object LockScreenShizuku {
    private const val NAV_FLAGS = "home recents back"
    private const val BAR_FLAGS = "system-icons clock notification-icons"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex() // keeps engage/release in the order they were requested

    /** True between [arm]/[engage] and [release]; lets the watchdogs release only what we set. */
    @Volatile private var armed = false

    private fun wanted(context: Context): Boolean {
        LockScreenPreferences.init(context)
        return LockScreenPreferences.state.value.let { it.enabled && it.shizukuLock } && CleanBarController.hasPermission()
    }

    private fun lockFlags(app: Context): String =
        if (CleanBarController.isActive(app)) "$NAV_FLAGS $BAR_FLAGS" else NAV_FLAGS

    private fun send(flags: String) {
        scope.launch { mutex.withLock { Shell.run("cmd statusbar send-disable-flag $flags") } }
    }

    /**
     * Called the moment the screen turns OFF: the navigation lock is already in place when the screen lights
     * up again, so there is no window where Recents / Home still work while the lock screen is starting.
     * If the device turns out not to be locked, [engage] / [watchdog] release it again.
     */
    fun arm(context: Context) {
        val app = context.applicationContext
        if (!wanted(app)) return
        armed = true
        send(lockFlags(app))
    }

    /** Blocks navigation, only while Android's keyguard is really showing (never in the settings preview). */
    fun engage(context: Context) {
        val app = context.applicationContext
        if (!wanted(app)) return
        if (app.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked != true) {
            if (armed) release(app) // armed on screen-off but there is no keyguard: never leave navigation disabled
            return
        }
        armed = true
        send(lockFlags(app))
    }

    /** Restores the status-bar state that Hide Status Bar wants. Safe to call any time. */
    fun release(context: Context) {
        val app = context.applicationContext
        armed = false
        if (!CleanBarController.hasPermission()) return
        send(if (CleanBarController.isActive(app)) BAR_FLAGS else "none")
    }

    /** Safety net after the screen turned on: if the keyguard is not up, nothing may stay disabled. */
    fun watchdog(context: Context) {
        val app = context.applicationContext
        if (!armed) return
        if (app.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked != true) release(app)
    }

    /** Shizuku can start long after boot: apply the lock as soon as it becomes available. */
    fun onShizukuReady(context: Context) {
        val app = context.applicationContext
        onServiceStart(app)
        if (LockScreenPreferences.sessionActive) engage(app)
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
                Shell.run("cmd deviceidle whitelist +$pkg; am set-standby-bucket $pkg active")
            }
        }
    }
}
