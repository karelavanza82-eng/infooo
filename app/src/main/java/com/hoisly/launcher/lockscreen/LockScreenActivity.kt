package com.hoisly.launcher.lockscreen

import android.app.ActivityManager
import android.view.WindowManager
import android.app.KeyguardManager
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.hoisly.launcher.settings.LauncherSettings

/**
 * Hoisly's lock-screen surface: a dedicated, single-instance Activity shown above Android's keyguard
 * with `showWhenLocked` (never `turnScreenOn`). It is started by [ScreenStateController] when the user turns the screen on
 * while the keyguard is locked.
 *
 * This is NOT the system keyguard and does not replace it. Security stays with Android: the Activity never
 * unlocks the device itself, it only asks the system to dismiss the keyguard, and PIN, pattern, password and
 * biometrics are still enforced by Android. Home, Back and Recents behave normally. `excludeFromRecents`
 * only hides the task from the Recents list; it does not make the app unstoppable.
 */
class LockScreenActivity : ComponentActivity() {
    private var torchOn by mutableStateOf(false)
    private var settingsSignal by mutableIntStateOf(0)
    private var torchId: String? = null
    /** Naik setiap kali lockscreen dibuka dari Home (ketuk 2x); 0 = tanpa transisi masuk. */
    private var enterRequest by mutableIntStateOf(0)
    /** true selama lockscreen memudar ke Home setelah sidik jari disentuh. */
    private var fadingOut by mutableStateOf(false)

    /** Set when the device was unlocked: the Compose screen then plays its half of the unlock animation. */
    private var unlockExit by mutableStateOf<UnlockExit?>(null)
    private var exitStarted = false
    private var fingerClose = false
    private var closed = false
    private val handler = Handler(Looper.getMainLooper())
    private val closeRunnable = Runnable { closeNow() }

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchId || torchId == null) torchOn = enabled
        }

        override fun onTorchModeUnavailable(cameraId: String) {
            if (cameraId == torchId) torchOn = false
        }
    }

    /** True when opened from Settings: the device may be unlocked and the screen is only a preview. */
    private var preview = false

    private val screenListener = object : ScreenStateController.Listener {
        // Android unlocking must not silently bypass the separate Hoisly app-level PIN gate.
        // The custom PIN flow calls requestSystemUnlock() after its own verification.
        override fun onUnlocked() { }
    }

    /**
     * The device is unlocked: play the lock half of the chosen unlock animation, then close. Home plays the
     * other half (see [UnlockHandoff]). Safe to call from several places; only the first call does anything.
     */
    private fun beginUnlockExit() {
        if (exitStarted || closed) return
        exitStarted = true
        // The lock rules (swipe / Hoisly PIN) are done: nothing needs to be guarded any more.
        HoislyLockGuard.release()
        LockScreenPreferences.sessionActive = false
        // A Spotify / TikTok shortcut was tapped: Android has just been unlocked, so open that app now.
        pendingApp?.let { app -> pendingApp = null; HoislyLockGuard.openByUser(app.component?.packageName); runCatching { startActivity(app) } }
        HoislyLockGuard.pendingNotification?.let { n -> HoislyLockGuard.pendingNotification = null; n.sendOpening() }
        val settings = LauncherSettings.get(this).state.value
        // Sidik jari memakai animasi buka asli (pegas Hoisly); hanya wallpaper-nya disimpan untuk kunci berikutnya.
        fingerClose = LockEnter.byFinger
        LockEnter.byFinger = false
        fadingOut = true
        WallGlide.commit()
        UnlockHandoff.arm()
        unlockExit = UnlockExit(settings.unlockSpringPercent)
        // Never leave the lock screen up if the animation cannot run (screen turned off, window not drawn).
        handler.postDelayed(closeRunnable, EXIT_SAFETY_MS)
    }

    private fun closeNow() {
        if (closed) return
        closed = true
        LockEnter.out = 0f
        handler.removeCallbacks(closeRunnable)
        // Setelah sidik jari, wallpaper disimpan supaya kunci berikutnya langsung muncul.
        if (!fingerClose) LockWallpaperCache.clear()
        finishAndRemoveTask()
        UnlockHandoff.lockClosed()
        // The animation already ended on the last frame Home continues from: no system transition on top of it.
        if (Build.VERSION.SDK_INT >= 34) overrideActivityTransition(android.app.Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
        else @Suppress("DEPRECATION") overridePendingTransition(0, 0)
    }

    /** Keeps this task out of Recents. The manifest flag alone is ignored by some ROMs (HiOS / XOS). */
    private fun hideFromRecents() {
        runCatching { getSystemService(ActivityManager::class.java).appTasks.forEach { it.setExcludeFromRecents(true) } }
    }

    private fun deviceLocked(): Boolean = ScreenStateController.snapshot(this).keyguardLocked

    /**
     * Shows above the keyguard. It NEVER turns the screen on: the phone only wakes when the user presses the
     * power button (or the system itself wakes it for a call / alarm). Hoisly must not light the screen.
     */
    private fun configureOverKeyguard() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(false)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
            @Suppress("DEPRECATION")
            window.clearFlags(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // HOISLY-WAKE-FIX: never restore saved state. After the process was killed in the background the system rebuilt this
        // Activity from its saved state; the old code then saw "not locked" (several ROMs report the keyguard late or never)
        // and closed it at once: a wallpaper with no lock screen, or a crash loop while Compose restored stale state.
        // The lock screen is always built fresh from ScreenStateController.
        super.onCreate(null)
        configureOverKeyguard()
        preview = isPreviewIntent(intent)
        LockEnter.byFinger = false
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false
        LockScreenPreferences.init(this)
        UnlockHandoff.clear()
        WallGlide.reset()
        WallGlide.load(this)
        hideFromRecents()
        // Keep the app-level gate visible on Back. This is not a system security boundary:
        // Home/Recents, force-stop, reboot, safe mode or uninstall can still bypass an app overlay.
        onBackPressedDispatcher.addCallback(this) {
            if (preview) finishAndRemoveTask()
        }
        // A real lock (not the Settings preview) keeps the guard engaged until it is unlocked.
        // Dimuat lebih awal saat layar masih mati: penjaga baru aktif saat layar menyala (alarm tidak terganggu).
        if (!preview && ScreenStateController.snapshot(this).interactive) HoislyLockGuard.engage()
        // Defer camera discovery until the flashlight is requested; querying cameras during
        // lock-screen startup can noticeably delay first frame on vendor ROMs.
        // Once Android has really unlocked the device, this surface is no longer needed.
        ScreenStateController.addListener(screenListener)
        if (intent?.getBooleanExtra(EXTRA_EDIT, false) == true) settingsSignal = 1
        pinSetup = pinSetupOf(intent)
        takeEnterRequest(intent)
        setContent { com.hoisly.launcher.ui.theme.HoislyFontScope {
            LockEnterFrame(enterRequest, fadingOut, { relock() }) { HoislyLockScreen(
                actions = LockActions(
                    unlock = { requestSystemUnlock() },
                    toggleTorch = { toggleTorch() },
                    openCamera = { openCamera() },
                    openApp = { packages -> prepareApp(packages) },
                ),
                torchOn = torchOn,
                settingsSignal = settingsSignal,
                exit = unlockExit,
                onExitDone = { closeNow() },
                pinSetup = pinSetup,
                // Back to Settings once the PIN was created, changed, removed or the pad was dismissed.
                onPinSetupDone = { pinSetup = null; finishAndRemoveTask() },
            ) }
         }}
    }

    private var pinSetup by mutableStateOf<PinSetupAction?>(null)

    private fun pinSetupOf(intent: Intent?): PinSetupAction? =
        intent?.getStringExtra(EXTRA_PIN_SETUP)?.let { name -> PinSetupAction.entries.firstOrNull { it.name == name } }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // A system start (screen on) is not a preview; Settings sets the flag explicitly.
        preview = isPreviewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_EDIT, false)) settingsSignal += 1
        pinSetupOf(intent)?.let { pinSetup = it }
        takeEnterRequest(intent)
    }

    private fun takeEnterRequest(intent: Intent?) {
        if (intent?.getBooleanExtra(LockEnter.EXTRA_FROM_HOME, false) != true) return
        intent.removeExtra(LockEnter.EXTRA_FROM_HOME)
        // Home (bukan wallpaper sistem) harus terlihat di bagian yang belum tertutup lockscreen.
        window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        if (exitStarted) relock() else enterRequest++
    }

    /** Dikunci lagi sebelum lockscreen sempat tertutup. */
    private fun relock() {
        if (closed) return
        handler.removeCallbacks(closeRunnable)
        exitStarted = false
        fadingOut = false
        unlockExit = null
        UnlockHandoff.clear()
        WallGlide.reset()
        WallGlide.load(this)
        HoislyLockGuard.engage()
        LockScreenPreferences.sessionActive = true
        LockEnter.relocked++
        enterRequest++
    }

    override fun onResume() {
        super.onResume()
        hideFromRecents()
        HoislyLockGuard.lockOnTop = true
    }

    override fun onPause() {
        HoislyLockGuard.lockOnTop = false
        super.onPause()
    }

    override fun onStart() {
        super.onStart()
        LockScreenPreferences.visible = true
        LockScreenPreferences.sessionActive = true
        LockScreenPreferences.lastLaunch.value = "Lock screen shown"
        runCatching { getSystemService(CameraManager::class.java).registerTorchCallback(torchCallback, Handler(Looper.getMainLooper())) }
    }

    override fun onStop() {
        LockScreenPreferences.visible = false
        runCatching { getSystemService(CameraManager::class.java).unregisterTorchCallback(torchCallback) }
        // Never leave the flashlight burning behind a screen nobody can see.
        if (torchOn) {
            setTorch(false)
            torchOn = false
        }
        super.onStop()
    }

    override fun onDestroy() {
        // Closed after unlocking (closed == true) or previewing: never leave the guard behind.
        if (closed || preview) HoislyLockGuard.release()
        handler.removeCallbacks(closeRunnable)
        ScreenStateController.removeListener(screenListener)
        super.onDestroy()
    }

    private fun flashCameraId(): String? = runCatching {
        val manager = getSystemService(CameraManager::class.java)
        manager.cameraIdList.firstOrNull { id ->
            manager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
    }.getOrNull()

    private fun toggleTorch() = setTorch(!torchOn)

    private fun setTorch(on: Boolean) {
        val id = torchId ?: flashCameraId().also { torchId = it }
        if (id == null) {
            Toast.makeText(this, "This phone has no flashlight", Toast.LENGTH_SHORT).show()
            return
        }
        runCatching { getSystemService(CameraManager::class.java).setTorchMode(id, on) }
            .onFailure { Toast.makeText(this, "The flashlight is busy", Toast.LENGTH_SHORT).show() }
    }

    /** The secure camera works over the keyguard; the normal camera and the standard capture screen are fallbacks. */
    private fun openCamera() {
        // The secure camera is part of the lock screen: let it show above the guard.
        HoislyLockGuard.allowNextWindow()
        val attempts = listOf(
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA_SECURE),
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
            Intent(MediaStore.ACTION_IMAGE_CAPTURE),
        )
        val started = attempts.any { runCatching { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess }
        if (!started) Toast.makeText(this, "No camera app found", Toast.LENGTH_SHORT).show()
    }

    /** The app a lock-screen shortcut should open once the device is unlocked (see [beginUnlockExit]). */
    private var pendingApp: Intent? = null

    /**
     * Remembers the first installed app of [packages] for after the unlock. An empty list forgets it (the PIN
     * screen was dismissed). Returns false, with a message, when none of the apps is installed.
     */
    private fun prepareApp(packages: List<String>): Boolean {
        pendingApp = null
        if (packages.isEmpty()) return false
        val intent = packages.firstNotNullOfOrNull { packageManager.getLaunchIntentForPackage(it) }
        if (intent == null) {
            Toast.makeText(this, "App is not installed", Toast.LENGTH_SHORT).show()
            return false
        }
        pendingApp = intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return true
    }

    private fun requestSystemUnlock() {
        val keyguard = getSystemService(KeyguardManager::class.java)
        if (keyguard?.isKeyguardLocked != true) {
            beginUnlockExit()
            return
        }
        keyguard.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() {
                beginUnlockExit()
            }

            override fun onDismissCancelled() {
                // Stay on the Hoisly screen; Android keeps the device protected.
                pendingApp = null
                LockUiBus.unlockCancelled.intValue++
            }

            override fun onDismissError() {
                LockUiBus.unlockCancelled.intValue++
                Toast.makeText(this@LockScreenActivity, "Use Android's own lock screen to unlock", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun isPreviewIntent(intent: Intent?): Boolean =
        intent?.getBooleanExtra(EXTRA_PREVIEW, false) == true || intent?.getBooleanExtra(EXTRA_EDIT, false) == true ||
            intent?.hasExtra(EXTRA_PIN_SETUP) == true

    companion object {
        /** Set by Settings: show the lock screen even though the device is unlocked. */
        const val EXTRA_PREVIEW = "com.hoisly.launcher.lockscreen.EXTRA_PREVIEW"

        /** Starts the lock screen with its small settings sheet (wallpaper + clock brightness) open. */
        const val EXTRA_EDIT = "com.hoisly.launcher.lockscreen.EXTRA_EDIT"

        /** Set by Settings: open the passcode pad to create / change / remove the PIN (value = [PinSetupAction] name). */
        const val EXTRA_PIN_SETUP = "com.hoisly.launcher.lockscreen.EXTRA_PIN_SETUP"

        /** Longest the lock screen waits for its half of the unlock animation before closing anyway. */
        private const val EXIT_SAFETY_MS = 1_200L
    }
}
