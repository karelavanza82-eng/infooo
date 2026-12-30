package com.hoisly.launcher.controlcenter

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.core.content.edit

/**
 * Keeps Hoisly's accessibility service on.
 *
 * "Clear all" in Recents on many phones FORCE-STOPS the app, and Android then switches its accessibility service off in
 * Settings. Nothing can run in a force-stopped app, so it can't be prevented, but it can be undone at once: pressing Home
 * starts Hoisly (the launcher) again, and if the service was on before, it is written back into the enabled list.
 *
 * Needs WRITE_SECURE_SETTINGS, granted once over adb (or Shizuku):
 *   adb shell pm grant com.hoisly.launcher android.permission.WRITE_SECURE_SETTINGS
 *
 * "Was on before" = the service connected and was not switched off by the person: a normal switch-off calls onDestroy,
 * a force-stop does not, so [markStopped] is only called from onDestroy and the flag survives a force-stop.
 */
object A11yKeeper {
    private const val PREFS = "a11y_keeper"
    private const val KEY_WANT = "want_on"
    private const val KEY_FORCE = "force_keep_opt_in"
    private val SERVICE = "com.akira.island.service.IslandService"

    fun markRunning(ctx: Context) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean(KEY_WANT, true) }
    }

    /**
     * "Paksa tetap aktif" (default OFF, hanya kalau pengguna menyalakannya): Hoisly puts its service back whenever the phone switches it off (clear all,
     * RAM cleaners, HiOS/ColorOS/MIUI battery managers), no matter whether onDestroy ran or not. Some phones DO run
     * onDestroy before they kill the process, so the old "onDestroy = the person turned it off" rule lost the flag.
     */
    fun forceKeep(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_FORCE, false)

    fun setForceKeep(ctx: Context, on: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putBoolean(KEY_FORCE, on)
            if (!on) putBoolean(KEY_WANT, false)
        }
        if (on) {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean(KEY_WANT, true) }
            ensure(ctx)
        } else {
            A11yWatchdog.stop()
        }
    }

    /** Called from the service's onDestroy: with "paksa aktif" on, nothing is forgotten, so it comes back by itself. */
    fun markStopped(ctx: Context) {
        if (forceKeep(ctx)) return
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean(KEY_WANT, false) }
    }

    /**
     * One call that does everything possible, from every place Hoisly gets to run (app start, Home, boot, update):
     * writes the service back into the enabled list (WRITE_SECURE_SETTINGS, or Shizuku when that grant is missing, and
     * Shizuku then also grants it for good) and starts the Shizuku watchdog that survives a force-stop.
     */
    fun ensure(ctx: Context) {
        val app = ctx.applicationContext
        // Mati: hentikan juga penjaga lama yang mungkin masih berjalan lewat Shizuku.
        if (!forceKeep(app)) { A11yWatchdog.stop(); return }
        // A person who never switched the service on has want_on=false: nothing is forced on them.
        if (!app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_WANT, false)) return
        if (!canRestore(app)) A11yWatchdog.restoreWithShizuku(app, SERVICE)
        restoreIfNeeded(app)
        A11yWatchdog.start(app, SERVICE)
    }

    /** Call right after something that may take the service down (Clear all): ensures watchdog and re-enables at once. */
    fun restoreSoon(ctx: Context) {
        val app = ctx.applicationContext
        if (!forceKeep(app)) return
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean(KEY_WANT, true) }
        restoreIfNeeded(app)
        A11yWatchdog.start(app, SERVICE)
        A11yWatchdog.restoreNow(app, SERVICE)
    }

    fun canRestore(ctx: Context): Boolean =
        ctx.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    /** Puts the service back in the enabled list if it was on and got switched off behind our back. Safe to call often. */
    fun restoreIfNeeded(ctx: Context): Boolean = runCatching {
        val app = ctx.applicationContext
        if (!app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_WANT, false)) return false
        if (!canRestore(app)) return false
        val component = ComponentName(app.packageName, SERVICE)
        val full = component.flattenToString()
        val short = component.flattenToShortString()
        val cur = Settings.Secure.getString(app.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        val parts = cur.split(':').filter { it.isNotBlank() }
        if (parts.any { it == full || it == short }) return false
        // Append: other accessibility services the person uses stay enabled.
        Settings.Secure.putString(app.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, (parts + short).joinToString(":"))
        Settings.Secure.putInt(app.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
        true
    }.getOrDefault(false)
}
