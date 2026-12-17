package com.hoisly.launcher.lockscreen

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * See-through helper behind the editors' "Wallpaper" button: opens the system picker and installs the photo for
 * the Lock Screen or the Notification Center, without a trip to Hoisly's settings.
 */
class WallpaperPickActivity : Activity() {
    private val scope = MainScope()

    private val target get() = intent.getStringExtra(EXTRA_TARGET) ?: TARGET_LOCK

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return
        if (Build.VERSION.SDK_INT >= 27) setShowWhenLocked(true)
        val keyguard = getSystemService(KeyguardManager::class.java)
        if (keyguard.isKeyguardLocked) {
            // The gallery cannot open behind the keyguard: Android asks for the unlock first.
            keyguard.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() = pick()
                override fun onDismissCancelled() = finish()
                override fun onDismissError() = finish()
            })
        } else pick()
    }

    private fun pick() {
        val get = Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE)
        @Suppress("DEPRECATION")
        runCatching { startActivityForResult(get, 1) }.onFailure { finish() }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val uri = data?.data
        if (resultCode != RESULT_OK || uri == null) { finish(); return }
        val app = applicationContext
        scope.launch {
            val ok = if (target == TARGET_NC) {
                val stamp = NotificationCenterWallpaper.save(app, uri)
                if (stamp != null) {
                    // A new picture: the old depth cut-out no longer lines up with it.
                    NotificationCenterSubject.remove(app)
                    NotificationCenterPreferences.update(app) { it.copy(wallpaperVersion = stamp) }
                }
                stamp != null
            } else LockScreenOwnWallpaper.save(app, uri) != null
            Toast.makeText(app, if (ok) "Wallpaper dipasang" else "Gagal membaca gambar itu", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_TARGET = "target"
        const val TARGET_LOCK = "lock"
        const val TARGET_NC = "nc"

        fun start(context: Context, target: String, pickNew: Boolean) {
            if (!pickNew) {
                if (target == TARGET_NC) {
                    NotificationCenterWallpaper.remove(context)
                    NotificationCenterSubject.remove(context)
                    NotificationCenterPreferences.update(context) { it.copy(wallpaperVersion = 0L) }
                } else LockScreenOwnWallpaper.remove(context)
                return
            }
            var host: Context = context
            while (host is android.content.ContextWrapper && host !is Activity) host = host.baseContext
            val intent = Intent(host, WallpaperPickActivity::class.java).putExtra(EXTRA_TARGET, target)
            if (host !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { host.startActivity(intent) }
        }
    }
}
