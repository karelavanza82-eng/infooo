package com.hoisly.launcher.statusbar

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.View
import android.view.Window
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.hoisly.launcher.controlcenter.Shell

/**
 * Hides the navigation bar on every layer we can reach, because OEM skins differ:
 *
 *  1. Immersive mode on the window (works everywhere, but Xiaomi/HyperOS and some Transsion skins
 *     bring the bar back, or fall back to 3 buttons when a third-party launcher is the default).
 *  2. Xiaomi / Redmi / POCO: the system's own "full screen gestures" flag (`force_fsg_nav_bar`) and
 *     `hide_gesture_line`, written through WRITE_SECURE_SETTINGS or, failing that, through Shizuku.
 *  3. Tecno / Infinix / itel (Transsion): the standard gesture navigation mode (`navigation_mode`)
 *     and gesture-pill hiding keys, same two ways of writing.
 *
 * Previous values are saved before the first change and restored when the option is turned off.
 */
object NavBarHider {
    private const val TAG = "NavBarHider"
    private const val PREFS = "navbar_hider"

    /** adb command that grants the permission once; shown to the user when nothing else works. */
    const val ADB_GRANT = "adb shell pm grant com.hoisly.launcher android.permission.WRITE_SECURE_SETTINGS"

    enum class Oem { Xiaomi, Transsion, Other }

    fun oem(): Oem {
        val s = (Build.MANUFACTURER + " " + Build.BRAND).lowercase()
        return when {
            listOf("xiaomi", "redmi", "poco").any { it in s } -> Oem.Xiaomi
            listOf("tecno", "infinix", "itel", "transsion").any { it in s } -> Oem.Transsion
            else -> Oem.Other
        }
    }

    fun hasSecurePermission(ctx: Context): Boolean =
        ctx.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    /** One entry of the system settings we touch. */
    private data class Key(val table: String, val name: String, val hiddenValue: String)

    private fun keysFor(oem: Oem): List<Key> = when (oem) {
        Oem.Xiaomi -> listOf(
            Key("global", "force_fsg_nav_bar", "1"),
            Key("global", "hide_gesture_line", "1"),
        )
        Oem.Transsion -> listOf(
            Key("secure", "navigation_mode", "2"),
            Key("global", "hide_gesture_line", "1"),
            Key("global", "gesture_line_hide", "1"),
        )
        Oem.Other -> emptyList()
    }

    private fun read(ctx: Context, k: Key): String? = try {
        if (k.table == "global") Settings.Global.getString(ctx.contentResolver, k.name)
        else Settings.Secure.getString(ctx.contentResolver, k.name)
    } catch (_: Throwable) {
        null
    }

    private fun writeDirect(ctx: Context, k: Key, value: String?): Boolean = try {
        if (k.table == "global") {
            if (value == null) Settings.Global.putString(ctx.contentResolver, k.name, null)
            else Settings.Global.putString(ctx.contentResolver, k.name, value)
        } else {
            if (value == null) Settings.Secure.putString(ctx.contentResolver, k.name, null)
            else Settings.Secure.putString(ctx.contentResolver, k.name, value)
        }
    } catch (t: Throwable) {
        Log.w(TAG, "direct write ${k.name} failed: ${t.message}")
        false
    }

    private suspend fun writeShell(k: Key, value: String?): Boolean =
        if (value == null) Shell.run("settings delete ${k.table} ${k.name}")
        else Shell.run("settings put ${k.table} ${k.name} $value")

    /**
     * Applies or undoes the system-level part. Returns true when at least one setting was written.
     * Safe to call repeatedly (e.g. on every resume: some ROMs reset the flag when the launcher changes).
     */
    suspend fun applySystem(ctx: Context, hide: Boolean): Boolean {
        val keys = keysFor(oem())
        if (keys.isEmpty()) return false
        val prefs = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val direct = hasSecurePermission(ctx)
        if (!direct && !Shell.available()) return false
        var wrote = false
        for (k in keys) {
            val savedKey = "saved_${k.table}_${k.name}"
            if (hide) {
                // Remember the original only once, so repeated calls never overwrite it with our own value.
                if (!prefs.contains(savedKey)) {
                    prefs.edit().putString(savedKey, read(ctx, k) ?: "__null__").apply()
                }
                if (read(ctx, k) == k.hiddenValue) { wrote = true; continue }
                val ok = if (direct) writeDirect(ctx, k, k.hiddenValue) else writeShell(k, k.hiddenValue)
                wrote = wrote || ok
            } else {
                if (!prefs.contains(savedKey)) continue
                val old = prefs.getString(savedKey, "__null__").takeIf { it != "__null__" }
                val ok = if (direct) writeDirect(ctx, k, old) else writeShell(k, old)
                if (ok) prefs.edit().remove(savedKey).apply()
                wrote = wrote || ok
            }
        }
        return wrote
    }

    /** Window-level immersive hiding, including the legacy flags that old MIUI builds still obey. */
    @Suppress("DEPRECATION")
    fun applyWindow(window: Window, hide: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (hide) {
            controller.hide(WindowInsetsCompat.Type.navigationBars())
            if (Build.VERSION.SDK_INT < 30) {
                window.decorView.systemUiVisibility = window.decorView.systemUiVisibility or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            }
        } else {
            controller.show(WindowInsetsCompat.Type.navigationBars())
            if (Build.VERSION.SDK_INT < 30) {
                window.decorView.systemUiVisibility = window.decorView.systemUiVisibility and
                    (View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY).inv()
            }
        }
    }
}
