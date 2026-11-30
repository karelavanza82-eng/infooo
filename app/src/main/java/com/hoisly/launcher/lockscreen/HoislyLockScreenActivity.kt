package com.hoisly.launcher.lockscreen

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
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import java.io.File

/**
 * Hoisly's own lock-screen surface, shown above Android's keyguard.
 * Security stays with Android: this Activity never unlocks the device itself, it only asks the
 * system to dismiss the keyguard (PIN, pattern and biometrics are still enforced by Android).
 */
class HoislyLockScreenActivity : ComponentActivity() {
    private var torchOn by mutableStateOf(false)
    private var editSignal by mutableIntStateOf(0)
    private var torchId: String? = null

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchId || torchId == null) torchOn = enabled
        }

        override fun onTorchModeUnavailable(cameraId: String) {
            if (cameraId == torchId) torchOn = false
        }
    }

    private val wallpaperPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            LockScreenPreferences.update(this) { it.copy(wallpaperUri = uri.toString()) }
        }
    }

    private val fontPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importFont(uri)
    }

    private val depthForegroundPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            LockScreenPreferences.update(this) { it.copy(depthForegroundUri = uri.toString(), depthEffectEnabled = true) }
        }
    }

    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false
        LockScreenPreferences.init(this)
        torchId = flashCameraId()
        // Once Android has really unlocked the device, this surface is no longer needed.
        registerReceiver(unlockReceiver, IntentFilter(Intent.ACTION_USER_PRESENT), Context.RECEIVER_NOT_EXPORTED)
        val startEditing = intent?.getBooleanExtra(EXTRA_EDIT, false) == true
        if (startEditing) editSignal = 1
        setContent {
            HoislyLockScreen(
                actions = LockActions(
                    unlock = { requestSystemUnlock() },
                    toggleTorch = { toggleTorch() },
                    openCamera = { openCamera() },
                    pickFont = { fontPicker.launch(arrayOf("*/*")) },
                    pickWallpaper = { wallpaperPicker.launch(arrayOf("image/*")) },
                    pickDepthForeground = { depthForegroundPicker.launch(arrayOf("image/png", "image/webp")) },
                ),
                torchOn = torchOn,
                startEditing = startEditing,
                editSignal = editSignal,
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_EDIT, false)) editSignal += 1
    }

    override fun onStart() {
        super.onStart()
        LockScreenPreferences.visible = true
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
        // Mitigation for item 6 (see the implementation report): this Activity is a window
        // above the keyguard, not a replacement for it, so Android can still background it
        // (e.g. a recent-apps / task-switch gesture). When that happens while the device is
        // genuinely still locked, bring this screen straight back to the front instead of
        // leaving whatever was underneath reachable.
        if (!isFinishing) {
            val keyguard = getSystemService(KeyguardManager::class.java)
            if (keyguard?.isKeyguardLocked == true) {
                val relaunch = Intent(this, HoislyLockScreenActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                runCatching { startActivity(relaunch) }
            }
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
            finish()
            return
        }
        keyguard.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() {
                finish()
            }

            override fun onDismissCancelled() {
                // Stay on the Hoisly screen; Android keeps the device protected.
            }

            override fun onDismissError() {
                Toast.makeText(this@HoislyLockScreenActivity, "Use Android's own lock screen to unlock", Toast.LENGTH_SHORT).show()
            }
        })
    }

    /** Copies the chosen font into private storage after checking Android can really load it. */
    private fun importFont(uri: android.net.Uri) {
        val temp = File(filesDir, "lockscreen_clock_font.tmp")
        val ok = runCatching {
            contentResolver.openInputStream(uri)?.use { input ->
                temp.outputStream().use { out ->
                    val buffer = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        total += n
                        require(total <= MAX_FONT_BYTES) { "font too large" }
                        out.write(buffer, 0, n)
                    }
                }
            } ?: error("cannot open font")
            // Throws if the file is not a usable font.
            android.graphics.fonts.Font.Builder(temp).build()
            val target = customClockFontFile(this)
            if (target.exists()) target.delete()
            check(temp.renameTo(target)) { "cannot store font" }
        }.isSuccess
        if (ok) {
            LockScreenPreferences.update(this) { it.copy(clockFont = ClockFont.Custom.key, customFontStamp = System.currentTimeMillis()) }
        } else {
            temp.delete()
            Toast.makeText(this, "That file is not a usable font", Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        /** Starts the lock screen directly in edit mode (used by the Settings screen). */
        const val EXTRA_EDIT = "com.hoisly.launcher.lockscreen.EXTRA_EDIT"
        private const val MAX_FONT_BYTES = 12L * 1024 * 1024
    }
}
