package com.hoisly.launcher.controlcenter

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.provider.MediaStore
import android.provider.Settings
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.QrCodeScanner
import kotlinx.coroutines.delay

/** Rotation lock: "active" means auto-rotate is OFF (portrait locked), like the reference. */
class RotationLockTile : Tile("rotlock") {
    override fun read(ctx: Context) = TileUi(
        id, "Rotation lock", IosIcons.RotationLock,
        Settings.System.getInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 1) == 0,
    )

    override suspend fun click(host: TileHost): Boolean? {
        val ctx = host.context
        val locked = read(ctx).active
        if (Settings.System.canWrite(ctx)) {
            Settings.System.putInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (locked) 1 else 0)
            return !locked
        }
        host.launch(
            Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS)
                .setData(android.net.Uri.parse("package:" + ctx.packageName))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        return null
    }
}

/** The bell: active when the ringer is silent or vibrating. */
class SilentTile : Tile("silent") {
    override fun read(ctx: Context): TileUi {
        val silent = ctx.getSystemService(AudioManager::class.java).ringerMode != AudioManager.RINGER_MODE_NORMAL
        return TileUi(id, "Silent", if (silent) Icons.Rounded.NotificationsOff else Icons.Rounded.Notifications, silent)
    }

    override suspend fun click(host: TileHost): Boolean? {
        val ctx = host.context
        val am = ctx.getSystemService(AudioManager::class.java)
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val silent = am.ringerMode != AudioManager.RINGER_MODE_NORMAL
        return try {
            am.ringerMode = when {
                silent -> AudioManager.RINGER_MODE_NORMAL
                nm.isNotificationPolicyAccessGranted -> AudioManager.RINGER_MODE_SILENT
                else -> AudioManager.RINGER_MODE_VIBRATE
            }
            !silent
        } catch (_: SecurityException) {
            host.launch(settingsIntent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            null
        }
    }

    override fun longClick(host: TileHost) = host.launch(settingsIntent(Settings.ACTION_SOUND_SETTINGS))
}

/** Where the tile sends the tap: Hoisly's own recorder, or any app the user picked (long-press the tile). */
object RecorderChoice {
    private const val FILE = "tiles_ios"
    private const val KEY = "recorder_pkg"
    private const val KEY_SC = "recorder_shortcut"
    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    fun get(ctx: Context): String? =
        prefs(ctx).getString(KEY, null)
            ?.takeIf { it.isNotBlank() && ctx.packageManager.getLaunchIntentForPackage(it) != null }
    /** Pintasan di dalam aplikasi perekam (mis. "Mulai rekam"), atau null kalau cukup membuka aplikasinya. */
    fun shortcut(ctx: Context): String? = if (get(ctx) == null) null else prefs(ctx).getString(KEY_SC, null)?.takeIf { it.isNotBlank() }
    fun set(ctx: Context, pkg: String?, shortcutId: String? = null) {
        prefs(ctx).edit().apply {
            if (pkg == null) { remove(KEY); remove(KEY_SC) } else {
                putString(KEY, pkg)
                if (shortcutId == null) remove(KEY_SC) else putString(KEY_SC, shortcutId)
            }
        }.apply()
    }
}

/**
 * Screen Recording tile. The icon and the name never change, whichever recorder is behind it:
 * tap starts Hoisly's own recorder, or opens the app chosen with long-press ([RecorderChoice]).
 */
class ScreenRecordTile : Tile("screenrecord") {
    override fun read(ctx: Context): TileUi {
        val external = RecorderChoice.get(ctx) != null
        // Same icon either way. An external recorder has no state we can read, so it never draws "on".
        return TileUi(id, "Screen Recording", IosIcons.ScreenRecord, !external && ScreenRecordService.recording)
    }

    override suspend fun click(host: TileHost): Boolean? {
        val ctx = host.context
        RecorderChoice.get(ctx)?.let { pkg ->
            RecorderChoice.shortcut(ctx)?.let { sid ->
                val la = ctx.getSystemService(android.content.pm.LauncherApps::class.java)
                val sc = AppShortcutTile.findShortcut(ctx, pkg, sid)
                if (la != null && sc != null && sc.isEnabled) {
                    host.collapse()
                    if (try { la.startShortcut(sc, null, null); true } catch (_: Throwable) { false }) return null
                }
            }
            ctx.packageManager.getLaunchIntentForPackage(pkg)?.let {
                host.launch(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return null
            }
        }
        if (ScreenRecordService.recording) {
            ScreenRecordService.toggle(ctx)
            return false
        }
        host.launch(Intent(ctx, ScreenRecordActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return null
    }

    /** Long-press: pick which app records the screen (any installed app, or back to Hoisly's own). */
    override fun longClick(host: TileHost) = host.launch(AddShortcutActivity.recorderIntent(host.context))
}

internal fun iosTile(id: String): Tile? = when (id) {
    "rotlock" -> RotationLockTile()
    "silent" -> SilentTile()
    "screenrecord" -> ScreenRecordTile()
    "qr" -> LaunchTile(id, "Scan Code", Icons.Rounded.QrCodeScanner) {
        // Google Lens reads QR codes; fall back to the camera if it isn't installed.
        it.packageManager.getLaunchIntentForPackage("com.google.ar.lens")
            ?: Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
    }
    "mirror" -> LaunchTile(id, "Screen Mirroring", IosIcons.ScreenMirror) { Intent(Settings.ACTION_CAST_SETTINGS) }
    "shazam" -> LaunchTile(id, "Recognize Music", IosIcons.Shazam) {
        it.packageManager.getLaunchIntentForPackage("com.shazam.android")
            ?: it.packageManager.getLaunchIntentForPackage("com.google.android.googlequicksearchbox")
    }
    else -> null
}
