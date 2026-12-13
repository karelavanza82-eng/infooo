package com.hoisly.launcher.ui.onboarding

import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import com.hoisly.launcher.R
import com.hoisly.launcher.data.BackupCodec
import com.hoisly.launcher.data.LayoutRepository
import com.hoisly.launcher.data.LayoutStore
import com.hoisly.launcher.data.layoutFromJson
import com.hoisly.launcher.settings.LauncherSettings
import com.hoisly.launcher.ui.glass.FactoryWallpaper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The look Hoisly ships with, like the Home Screen of a brand new iPhone: the factory wallpaper, the settings
 * and the Home Screen layout of `res/raw/default_setup.json` (a normal Hoisly backup file). It is applied while
 * the setup says "Setting Up", so the very first Home already shows it, and never again afterwards.
 */
internal object FactorySetup {
    private const val TAG = "FactorySetup"

    /** Settings that only make sense on the phone the backup was made on (files that are not inside it). */
    private val DEVICE_ONLY_KEYS = setOf("custom_icons")
    private const val KEY_ICON_PACK = "icon_pack_package"

    /** @return true when the settings and the layout of the bundled setup were applied. */
    suspend fun apply(context: Context, settings: LauncherSettings): Boolean {
        val app = context.applicationContext
        val backup = withContext(Dispatchers.IO) {
            runCatching {
                app.resources.openRawResource(R.raw.default_setup).use { it.readBytes().toString(Charsets.UTF_8) }
            }.getOrNull()?.let(BackupCodec::decode)
        } ?: return false

        // 1) wallpaper first, so the glass of the first Home frame already has its picture
        withContext(Dispatchers.IO) { FactoryWallpaper.apply(app) }

        // 2) settings; an icon pack that is not installed here falls back to the built-in one
        val values = backup.settings.filterKeys { it !in DEVICE_ONLY_KEYS }.toMutableMap()
        (values[KEY_ICON_PACK] as? String)?.let { pack ->
            if (!isBuiltIn(pack) && !isInstalled(app, pack)) values.remove(KEY_ICON_PACK)
        }
        val settingsOk = settings.applyPreset(values)

        // 3) layout last, so the final state on screen is the setup's one
        val layout = backup.layout?.let { json ->
            withContext(Dispatchers.IO) { layoutFromJson(json, LayoutStore(app).legacyGrid()) }
        }
        if (layout != null) LayoutRepository.get(app).update(layout)
        else Log.w(TAG, "The bundled layout could not be read")
        return settingsOk && layout != null
    }

    private fun isBuiltIn(id: String): Boolean = com.hoisly.launcher.ui.icon.IosIconPack.Variant.fromId(id) != null

    private fun isInstalled(context: Context, pkg: String): Boolean = try {
        context.packageManager.getPackageInfo(pkg, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }
}
