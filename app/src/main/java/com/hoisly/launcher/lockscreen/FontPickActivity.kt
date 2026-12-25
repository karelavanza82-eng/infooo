package com.hoisly.launcher.lockscreen

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast

/** Membuka pemilih file untuk font jam (.ttf / .otf), pola yang sama dengan WallpaperPickActivity. */
class FontPickActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return
        setShowWhenLocked(true)
        val keyguard = getSystemService(KeyguardManager::class.java)
        if (keyguard.isKeyguardLocked) {
            keyguard.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() = pick()
                override fun onDismissCancelled() = finish()
                override fun onDismissError() = finish()
            })
        } else pick()
    }

    private fun pick() {
        val get = Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE)
            .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        HoislyLockGuard.pickerPackages = packageManager.queryIntentActivities(get, 0).map { it.activityInfo.packageName }.toSet() +
            setOf("android", "com.android.intentresolver", "com.android.documentsui", "com.google.android.documentsui")
        @Suppress("DEPRECATION")
        runCatching { startActivityForResult(get, 1) }.onFailure { finish() }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        HoislyLockGuard.pickerPackages = emptySet()
        val clip = data?.clipData
        val uris = if (clip != null) (0 until clip.itemCount).map { clip.getItemAt(it).uri } else listOfNotNull(data?.data)
        if (resultCode == RESULT_OK && uris.isNotEmpty()) {
            val added = uris.count { CustomClockFont.import(applicationContext, it) }
            if (added > 0) LockScreenPreferences.update(applicationContext) { it.copy(clockFont = "custom") }
            if (added < uris.size) Toast.makeText(this, "${uris.size - added} file bukan font yang bisa dibaca (pakai .ttf / .otf)", Toast.LENGTH_LONG).show()
        }
        finish()
    }

    companion object {
        fun start(context: Context) {
            runCatching { context.startActivity(Intent(context, FontPickActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
}
