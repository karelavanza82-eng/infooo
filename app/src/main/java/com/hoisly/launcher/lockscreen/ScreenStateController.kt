package com.hoisly.launcher.lockscreen

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import androidx.core.content.ContextCompat
import java.util.concurrent.CopyOnWriteArraySet

/**
 * Single owner of the "screen on / off, locked / unlocked" state that drives [LockScreenActivity].
 *
 * - ONE receiver, registered on the application context, for SCREEN_ON, SCREEN_OFF and USER_PRESENT.
 *   [start] is idempotent and [stop] unregisters it, so there are never two receivers and nothing leaks.
 * - The state is read on demand from [PowerManager] and [KeyguardManager]; nothing polls.
 * - The Hoisly lock screen is launched whenever the screen turns on and the feature is enabled. Authentication (PIN, pattern, password, biometrics) is never touched here:
 *   the Activity asks Android to dismiss the keyguard and Android decides.
 *
 * It never changes navigation (Home, Back, Recents) and does not need Shizuku.
 */
object ScreenStateController {
    private const val TAG = "ScreenState"

    /** Gap before the single re-check when the keyguard flag was not up yet at SCREEN_ON. */
    private const val RECHECK_DELAY_MS = 0L

    private const val PRELAUNCH_DELAY_MS = 500L

    /** Snapshot of the device at one moment. */
    data class State(val interactive: Boolean, val keyguardLocked: Boolean)

    /** Callbacks are delivered on the main thread. */
    interface Listener {
        /** Android dismissed the keyguard (USER_PRESENT). */
        fun onUnlocked() {}

        /** The screen turned off. */
        fun onScreenOff() {}
    }

    private val listeners = CopyOnWriteArraySet<Listener>()
    private val handler = Handler(Looper.getMainLooper())
    private var receiver: BroadcastReceiver? = null
    private var recheck: Runnable? = null

    fun addListener(listener: Listener) {
        listeners.add(listener)
    }

    fun removeListener(listener: Listener) {
        listeners.remove(listener)
    }

    /** Current device state. Cheap system calls, safe to use from any lifecycle callback. */
    fun snapshot(context: Context): State {
        val power = context.getSystemService(PowerManager::class.java)
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        return State(
            interactive = power?.isInteractive == true,
            keyguardLocked = keyguard?.isKeyguardLocked == true,
        )
    }

    /** Registers the receiver once. Call from a long-lived component (the accessibility service). */
    @Synchronized
    fun start(context: Context) {
        if (receiver != null) return
        val app = context.applicationContext
        val created = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) = handle(c.applicationContext, intent.action)
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(app, created, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        receiver = created
        LockWallpaperCache.preload(app)
    }

    /** Unregisters the receiver. Safe to call when [start] was never called. */
    @Synchronized
    fun stop(context: Context) {
        val current = receiver ?: return
        receiver = null
        cancelRecheck()
        runCatching { context.applicationContext.unregisterReceiver(current) }
    }

    /**
     * Shows the lock screen if the device is locked right now and the lock screen is not already up.
     * Also used after the service (re)starts, because the SCREEN_ON broadcast of that moment was missed.
     */
    fun showIfNeeded(context: Context, requireLocked: Boolean = false): Boolean {
        val app = context.applicationContext
        // requireLocked: used when the accessibility service (re)connects. Then there is no SCREEN_ON event,
        // and an unlocked phone (for example mid-game) must never get the lock screen on top.
        if (requireLocked && !snapshot(app).keyguardLocked) return false
        if (!shouldShow(app)) return false
        // From this moment nothing else may take the screen until the lock rules are completed.
        HoislyLockGuard.engage()
        val started = launch(app)
        if (!started) HoislyLockGuard.release()
        return started
    }

    /** Brings the lock screen back to the front immediately (guard bounce). No visibility check, no delay. */
    fun relaunch(context: Context): Boolean = launch(context.applicationContext)

    private fun shouldShow(app: Context): Boolean {
        LockScreenPreferences.init(app)
        val prefs = LockScreenPreferences.state.value
        if (!prefs.enabled) {
            LockScreenPreferences.lastLaunch.value = "Hoisly lock screen is switched off in settings"
            return false
        }
        // Do not require isKeyguardLocked: several ROMs (HiOS / XOS) raise it late or never report it, which
        // hid the lock screen entirely. The Activity itself never unlocks anything; Android still decides.
        if (LockScreenPreferences.visible) return false
        return snapshot(app).interactive
    }

    private fun handle(app: Context, action: String?) {
        when (action) {
            Intent.ACTION_SCREEN_ON -> {
                // Sudah dimuat saat layar mati: cukup aktifkan penjaganya.
                if (LockScreenPreferences.visible) HoislyLockGuard.engage()
                else if (!showIfNeeded(app)) scheduleRecheck(app)
            }
            Intent.ACTION_SCREEN_OFF -> {
                cancelRecheck()
                LockScreenPreferences.sessionActive = false
                HoislyLockGuard.release()
                // Decode the wallpaper now so the first frame after SCREEN_ON is not a black window.
                LockWallpaperCache.preload(app)
                listeners.forEach { it.onScreenOff() }
                HoislyLockGuard.pendingNotification = null
                schedulePrelaunch(app)
                // The lock screen is NOT started while the screen is off: starting an activity then can light the
                // screen by itself on several ROMs. It starts on SCREEN_ON, i.e. only after the user woke the phone.
            }
            Intent.ACTION_USER_PRESENT -> {
                cancelRecheck()
                LockScreenPreferences.sessionActive = false
                // Android's keyguard was dismissed (for example by its own PIN): never leave the guard engaged then.
                HoislyLockGuard.release()
                listeners.forEach { it.onUnlocked() }
                // Keep the cache only while it can be needed again; the Activity clears it on close too.
                if (!LockScreenPreferences.visible) LockWallpaperCache.clear()
            }
        }
    }

    /** One delayed re-check (not a loop): some ROMs raise the keyguard flag just after SCREEN_ON. */
    private fun scheduleRecheck(app: Context) {
        cancelRecheck()
        val task = Runnable {
            recheck = null
            showIfNeeded(app)
        }
        recheck = task
        handler.postDelayed(task, RECHECK_DELAY_MS)
    }

    /**
     * Menyiapkan lockscreen selagi layar mati supaya sudah tergambar saat layar menyala. Activity tidak pernah
     * menyalakan layar (setTurnScreenOn(false)). Dilewati saat ada panggilan.
     */
    private fun schedulePrelaunch(app: Context) {
        val task = Runnable {
            recheck = null
            LockScreenPreferences.init(app)
            val audio = app.getSystemService(android.media.AudioManager::class.java)
            if (LockScreenPreferences.state.value.enabled && !snapshot(app).interactive &&
                audio?.mode == android.media.AudioManager.MODE_NORMAL
            ) launch(app)
        }
        recheck = task
        handler.postDelayed(task, PRELAUNCH_DELAY_MS)
    }

    private fun cancelRecheck() {
        recheck?.let(handler::removeCallbacks)
        recheck = null
    }

    private fun launch(app: Context): Boolean {
        // No CLEAR_TASK: the single instance is reused (onNewIntent) instead of rebuilt, so the first frame is fast.
        val intent = Intent(app, LockScreenActivity::class.java).addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS,
        )
        return try {
            app.startActivity(intent)
            LockScreenPreferences.lastLaunch.value = "Lock screen started on screen on"
            true
        } catch (e: Exception) {
            // Background launch rules of some ROMs can refuse this; Android's own keyguard simply stays.
            Log.w(TAG, "Could not start the lock screen", e)
            LockScreenPreferences.lastLaunch.value = "startActivity failed: ${e.javaClass.simpleName}"
            false
        }
    }
}
