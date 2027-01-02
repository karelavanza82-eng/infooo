package com.hoisly.launcher.ui.icon

import android.content.Context
import androidx.compose.runtime.mutableStateMapOf
import com.hoisly.launcher.settings.SettingsState

/** Warna tile khusus satu aplikasi. Aplikasi tanpa entri di sini mengikuti setelan semua aplikasi. */
internal object AppTiles {
    private val values = mutableStateMapOf<String, String>()
    private var loaded = false

    private fun prefs(context: Context) = context.getSharedPreferences("app_tiles", Context.MODE_PRIVATE)

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        prefs(context).all.forEach { (key, value) -> if (value is String) values[key] = value }
    }

    /** Dipanggil setelah preset / tema diterapkan. */
    fun reload(context: Context) {
        loaded = false
        values.clear()
        load(context)
    }

    fun has(appKey: String): Boolean = appKey in values

    /** [global] dengan setelan ikon milik [appKey]; [global] apa adanya bila aplikasi ini belum punya. */
    fun settingsFor(appKey: String, global: SettingsState): SettingsState {
        val p = values[appKey]?.split(',') ?: return global
        if (p.size != 8) return global
        return runCatching {
            global.copy(
                iconAppearance = IconAppearance.fromStored(p[0]), iconTintFromWallpaper = p[1].toBoolean(),
                iconTintColor = p[2].toInt(), iconTintSaturation = p[3].toFloat(), tintTileShade = p[4].toFloat(),
                tintGlyphLight = p[5].toInt(), tintEdgeWhite = p[6].toInt(), tintEdgeBlack = p[7].toInt(),
                tintCustomIcons = true, packAuto = false,
            )
        }.getOrDefault(global)
    }

    fun set(context: Context, appKey: String, s: SettingsState) {
        val v = listOf(
            s.iconAppearance.name, s.iconTintFromWallpaper, s.iconTintColor, s.iconTintSaturation,
            s.tintTileShade, s.tintGlyphLight, s.tintEdgeWhite, s.tintEdgeBlack,
        ).joinToString(",")
        values[appKey] = v
        prefs(context).edit().putString(appKey, v).apply()
    }

    fun reset(context: Context, appKey: String) {
        values.remove(appKey)
        prefs(context).edit().remove(appKey).apply()
    }
}
