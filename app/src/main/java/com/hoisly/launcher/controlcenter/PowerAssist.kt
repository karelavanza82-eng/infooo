package com.hoisly.launcher.controlcenter

import android.content.Context
import android.provider.Settings

/**
 * Tahan tombol daya -> asisten. Ini setelan sistem (global), jadi hanya bisa diubah dengan izin
 * WRITE_SECURE_SETTINGS (lewat adb) atau Shizuku, dan hanya kalau Hoisly sudah jadi asisten default.
 */
internal object PowerAssist {
    private const val KEY = "power_button_long_press"
    private const val ASSISTANT = 5

    suspend fun apply(ctx: Context) {
        val current = Settings.Secure.getString(ctx.contentResolver, "assistant").orEmpty()
        if (!current.startsWith(ctx.packageName + "/")) return
        val done = runCatching { Settings.Global.putInt(ctx.contentResolver, KEY, ASSISTANT) }.getOrDefault(false)
        if (!done) Shell.run("settings put global $KEY $ASSISTANT")
    }
}
