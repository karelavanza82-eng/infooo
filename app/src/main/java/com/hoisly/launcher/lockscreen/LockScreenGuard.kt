package com.hoisly.launcher.lockscreen

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.os.SystemClock
import com.hoisly.launcher.controlcenter.Shell
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Keeps the Hoisly lock screen in front while the device is locked.
 *
 * Android has no API that lets a normal app switch off Recents / Home, and `cmd statusbar
 * send-disable-flag` is ignored by several launchers (HiOS / XOS in gesture mode). So this is a second
 * line of defence that does not depend on the launcher: the accessibility service reports every window
 * change, and when the window belongs to Recents or a launcher while the lock screen is supposed to be up,
 * the lock screen is brought straight back to the front (through Shizuku `am start` when it is available,
 * because that is never blocked by background-launch rules).
 *
 * It never touches calls, alarms, the secure camera or the wallpaper picker: only launcher / Recents windows
 * trigger it, and it stands down while [LockScreenPreferences.guardPaused].
 */
object LockScreenGuard {
    private const val COMPONENT = "com.hoisly.launcher/com.hoisly.launcher.lockscreen.HoislyLockScreenActivity"
    private const val DEBOUNCE_MS = 150L
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val knownLaunchers = setOf(
        "com.transsion.hilauncher", "com.transsion.XOSLauncher", "com.transsion.launcher3",
        "com.android.launcher3", "com.google.android.apps.nexuslauncher", "com.android.quickstep",
        "com.miui.home", "com.sec.android.app.launcher", "com.oppo.launcher", "com.android.launcher",
    )
    private val recentsClassHints = listOf("recents", "overview", "quickstep", "taskswitcher")

    @Volatile private var homePackages: Set<String>? = null
    @Volatile private var lastBounce = 0L

    private fun homes(context: Context): Set<String> = homePackages ?: runCatching {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        context.packageManager.queryIntentActivities(home, 0).map { it.activityInfo.packageName }.toSet()
    }.getOrDefault(emptySet()).also { homePackages = it }

    /** Strict mode = the "Kunci navigasi (Shizuku)" switch. Off -> the lock screen is a normal overlay and nothing is forced back. */
    fun strict(context: Context): Boolean {
        LockScreenPreferences.init(context)
        return LockScreenPreferences.state.value.let { it.enabled && it.shizukuLock }
    }

    /** True while the lock screen is up, the keyguard is locked and strict mode is on. */
    private fun guardActive(context: Context): Boolean {
        if (!strict(context)) return false
        if (!LockScreenPreferences.sessionActive || LockScreenPreferences.guardPaused()) return false
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        val power = context.getSystemService(PowerManager::class.java)
        return keyguard?.isKeyguardLocked == true && power?.isInteractive == true
    }

    /** True when [pkg] / [className] is Recents or a launcher and the lock screen must come back. */
    fun shouldBounce(context: Context, pkg: String, className: String?): Boolean {
        if (pkg == context.packageName) return false
        if (!guardActive(context)) return false
        val cls = className?.lowercase().orEmpty()
        val recentsWindow = recentsClassHints.any { cls.contains(it) }
        val launcherWindow = pkg in knownLaunchers || pkg in homes(context)
        return recentsWindow || launcherWindow
    }

    /**
     * Hoisly is itself the launcher, so the Home gesture lands in Hoisly's own MainActivity, which
     * [shouldBounce] deliberately ignores. The launcher calls this from onNewIntent(HOME) for the fastest reaction.
     */
    fun onHomePressed(context: Context) {
        if (guardActive(context)) bringToFront(context)
    }

    /** Brings the lock screen back on top of whatever is showing (Recents, a launcher, ...). */
    fun bringToFront(context: Context) {
        val now = SystemClock.uptimeMillis()
        if (now - lastBounce < DEBOUNCE_MS) return
        lastBounce = now
        val app = context.applicationContext
        val intent = Intent(app, HoislyLockScreenActivity::class.java).addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION or
                Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS,
        )
        runCatching { app.startActivity(intent) }
        // Background-launch rules can silently drop the call above; the shell user is exempt from them.
        scope.launch {
            if (Shell.available()) {
                Shell.run("am start -n $COMPONENT --activity-reorder-to-front --activity-single-top --activity-no-animation")
            }
        }
    }
}
