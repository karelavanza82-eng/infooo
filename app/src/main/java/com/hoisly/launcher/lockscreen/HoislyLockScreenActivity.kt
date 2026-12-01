package com.hoisly.launcher.lockscreen

import android.app.ActivityManager
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Hoisly's own lock-screen surface, shown above Android's keyguard.
 * Security stays with Android: this Activity never unlocks the device itself, it only asks the
 * system to dismiss the keyguard (PIN, pattern and biometrics are still enforced by Android).
 */
class HoislyLockScreenActivity : ComponentActivity() {
    private var torchOn by mutableStateOf(false)
    private var settingsSignal by mutableIntStateOf(0)
    private var torchId: String? = null

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchId || torchId == null) torchOn = enabled
        }

        override fun onTorchModeUnavailable(cameraId: String) {
            if (cameraId == torchId) torchOn = false
        }
    }

    private val wallpaperPicker = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            LockScreenPreferences.update(this) { it.copy(wallpaperUri = uri.toString()) }
            // Open Hoisly's wallpaper-apply panel immediately after the gallery selection.
            settingsSignal += 1
        }
    }

    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            LockScreenShizuku.release(this@HoislyLockScreenActivity)
            LockScreenPreferences.resumeGuard()
            LockScreenPreferences.sessionActive = false
            LockWallpaperCache.clear()
            finishAndRemoveTask()
        }
    }

    /** Keeps this task out of Recents. The manifest flag alone is ignored by some ROMs (HiOS / XOS). */
    private fun hideFromRecents() {
        runCatching { getSystemService(ActivityManager::class.java).appTasks.forEach { it.setExcludeFromRecents(true) } }
    }

    private fun deviceLocked(): Boolean = getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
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
        hideFromRecents()
        // Back must not drop the user out of the lock screen while the device is locked.
        onBackPressedDispatcher.addCallback(this) { if (!deviceLocked()) finishAndRemoveTask() }
        // Defer camera discovery until the flashlight is requested; querying cameras during
        // lock-screen startup can noticeably delay first frame on vendor ROMs.
        // Once Android has really unlocked the device, this surface is no longer needed.
        registerReceiver(unlockReceiver, IntentFilter(Intent.ACTION_USER_PRESENT), Context.RECEIVER_NOT_EXPORTED)
        if (intent?.getBooleanExtra(EXTRA_EDIT, false) == true) settingsSignal = 1
        setContent {
            HoislyLockScreen(
                actions = LockActions(
                    unlock = { requestSystemUnlock() },
                    toggleTorch = { toggleTorch() },
                    openCamera = { openCamera() },
                    pickWallpaper = { LockScreenPreferences.pauseGuard(); LockScreenShizuku.release(this); wallpaperPicker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
                ),
                torchOn = torchOn,
                settingsSignal = settingsSignal,
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_EDIT, false)) settingsSignal += 1
    }

    override fun onResume() {
        super.onResume()
        hideFromRecents()
        // Coming back from the camera / picker: guard is active again.
        LockScreenPreferences.resumeGuard()
        LockScreenShizuku.engage(this)
    }

    override fun onStart() {
        super.onStart()
        LockScreenPreferences.visible = true
        LockScreenPreferences.sessionActive = true
        LockScreenPreferences.lastLaunch.value = "Lock screen shown"
        runCatching { getSystemService(CameraManager::class.java).registerTorchCallback(torchCallback, Handler(Looper.getMainLooper())) }
        // Re-applies the navigation lock only while the real keyguard is up; no-op without Shizuku or the switch.
        LockScreenShizuku.engage(this)
    }

    override fun onStop() {
        LockScreenPreferences.visible = false
        runCatching { getSystemService(CameraManager::class.java).unregisterTorchCallback(torchCallback) }
        // Never leave the flashlight burning behind a screen nobody can see.
        if (torchOn) {
            setTorch(false)
            torchOn = false
        }
        // Mitigation for item 6 (see the implementation report): this Activity is a window
        // above the keyguard, not a replacement for it, so Android can still background it
        // (e.g. a recent-apps / task-switch gesture). When that happens while the device is
        // genuinely still locked, bring this screen straight back to the front instead of
        // leaving whatever was underneath reachable.
        if (!isFinishing && LockScreenGuard.strict(this) && !LockScreenPreferences.guardPaused() && deviceLocked()) {
            LockScreenGuard.bringToFront(this)
        }
        super.onStop()
    }

    /**
     * Called when the user performs a gesture that would normally leave the Activity, such as
     * recent-apps / task-switch. There is no API surface for a regular app to block that
     * gesture outright (see the implementation report), so the practical mitigation is the
     * immediate re-launch above in [onStop], which fires right after this.
     */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(unlockReceiver) }
        if (isFinishing) LockScreenShizuku.release(this)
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
        LockScreenShizuku.release(this) // never trap the user inside the camera without Back
        LockScreenPreferences.pauseGuard()
        val attempts = listOf(
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA_SECURE),
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
            Intent(MediaStore.ACTION_IMAGE_CAPTURE),
        )
        val started = attempts.any { runCatching { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess }
        if (!started) Toast.makeText(this, "No camera app found", Toast.LENGTH_SHORT).show()
    }

    private fun requestSystemUnlock() {
        val keyguard = getSystemService(KeyguardManager::class.java)
        if (keyguard?.isKeyguardLocked != true) {
            LockScreenPreferences.sessionActive = false
            finishAndRemoveTask()
            return
        }
        keyguard.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() {
                LockScreenShizuku.release(this@HoislyLockScreenActivity)
                LockScreenPreferences.resumeGuard()
                LockScreenPreferences.sessionActive = false
                finishAndRemoveTask()
            }

            override fun onDismissCancelled() {
                // Stay on the Hoisly screen; Android keeps the device protected.
            }

            override fun onDismissError() {
                Toast.makeText(this@HoislyLockScreenActivity, "Use Android's own lock screen to unlock", Toast.LENGTH_SHORT).show()
            }
        })
    }

    companion object {
        /** Starts the lock screen with its small settings sheet (wallpaper + clock brightness) open. */
        const val EXTRA_EDIT = "com.hoisly.launcher.lockscreen.EXTRA_EDIT"
    }
}
