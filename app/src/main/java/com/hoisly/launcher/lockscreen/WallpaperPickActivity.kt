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
        if (target == TARGET_APP) {
            val app = intent.getStringExtra(EXTRA_PACKAGE)
            val launch = app?.let { packageManager.getLaunchIntentForPackage(it) }
            if (launch != null) {
                HoislyLockGuard.openByUser(app)
                runCatching { startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            finish()
            return
        }
        val get = Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE)
        // Tanpa ini penjaga lockscreen menganggap galeri sebagai aplikasi lain dan langsung memantulkannya.
        HoislyLockGuard.pickerPackages = packageManager.queryIntentActivities(get, 0).map { it.activityInfo.packageName }.toSet() +
            setOf("android", "com.android.intentresolver", "com.android.documentsui", "com.google.android.documentsui",
                "com.google.android.apps.photos", "com.google.android.providers.media.module", "com.android.providers.media.module",
                "com.coloros.gallery3d", "com.oneplus.gallery", "com.miui.gallery", "com.sec.android.gallery3d", "com.transsion.gallery")
        @Suppress("DEPRECATION")
        runCatching { startActivityForResult(get, 1) }.onFailure { finish() }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        HoislyLockGuard.pickerPackages = emptySet()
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
        if (isFinishing) HoislyLockGuard.pickerPackages = emptySet()
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_TARGET = "target"
        const val TARGET_LOCK = "lock"
        const val TARGET_NC = "nc"
        private const val TARGET_APP = "app"
        private const val EXTRA_PACKAGE = "package"

        /** Unlocks first when needed, then opens [pkg] without the lock guard bouncing it. */
        fun openApp(context: Context, pkg: String): Boolean = runCatching {
            context.startActivity(
                Intent(context, WallpaperPickActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra(EXTRA_TARGET, TARGET_APP).putExtra(EXTRA_PACKAGE, pkg),
            )
        }.isSuccess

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
