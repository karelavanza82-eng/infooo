package com.hoisly.launcher.controlcenter

import android.content.Context
import android.os.Build
import android.content.pm.PackageManager
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

val LocalTileSizes = staticCompositionLocalOf<Map<String, Float>> { emptyMap() }

/** Which tiles are in the shade: up to five wide tiles on top, then up to fifteen round tiles in order. */
data class TileLayout(val highlight: List<String>, val grid: List<String>) {
    /** Tiles not placed anywhere, for the editor's "available" list. */
    fun unused(ctx: Context? = null): List<String> = TileCatalog.builtIn.filter { it !in highlight && it !in grid && (ctx == null || TileCatalog.isSupported(it, ctx)) }
}

/** Every tile the shade knows, by id. App shortcuts ("app:<package>") are created on demand. */
object TileCatalog {
    /** Tiles that can be wide: they have an on/off state and a details screen. */
    val highlightable: List<String> get() = builtIn

    val builtIn = listOf(
        "wifi", "bt", "cell", "flashlight", "airplane", "rotation", "quickshare", "night", "battery",
        "darkmode", "screenshot", "hotspot", "dnd", "location", "nfc", "datasaver", "camera_access",
        "mic_access", "caffeine", "extradim", "invert", "wallet", "alarm", "timer", "calculator", "camera",
        "screenrecord", "rotlock", "silent", "qr", "mirror", "shazam",
    )

    /** Hide controls that cannot exist on this device/API instead of offering dead shortcuts. */
    fun isSupported(id: String, ctx: Context): Boolean {
        val pm = ctx.packageManager
        return when (id) {
            "nfc" -> pm.hasSystemFeature(PackageManager.FEATURE_NFC)
            "camera_access", "mic_access" -> Build.VERSION.SDK_INT >= 31
            "screenrecord" -> Build.VERSION.SDK_INT >= 29
            "wallet" -> Build.VERSION.SDK_INT >= 30
            "quickshare" -> Build.VERSION.SDK_INT >= 29
            "hotspot" -> pm.hasSystemFeature(PackageManager.FEATURE_WIFI)
            "camera" -> pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
            else -> true
        }
    }

    fun create(id: String, ctx: Context): Tile? = when {
        id.startsWith(AppTile.PREFIX) -> AppTile(id.removePrefix(AppTile.PREFIX), ctx)
        else -> when (id) {
            "wifi" -> WifiTile()
            "bt" -> BluetoothTile()
            "cell" -> MobileDataTile()
            "flashlight" -> FlashlightTile(ctx)
            "airplane" -> AirplaneTile()
            "rotation" -> RotationTile()
            "quickshare" -> QuickShareTile()
            "night" -> EyeComfortTile()
            "battery" -> BatterySaverTile()
            "darkmode" -> DarkModeTile()
            "screenshot" -> ScreenshotTile()
            "hotspot" -> HotspotTile()
            "dnd" -> DndTile()
            "location" -> LocationTile()
            else -> extraTile(id)
        }
    }
}

/** Saves the layout in SharedPreferences and shares it between the shade and the editor. */
object TileLayoutStore {
    /**
     * Edit tiles and the shade are the same list: the wide tiles fill the active layout's wide slots in
     * order, the round tiles fill its round slots. Each layout (Hiosly 1..4) keeps its own lists.
     */
    private fun current(ctx: Context): CcLayout {
        ControlCenterPreferences.init(ctx)
        return ControlCenterPreferences.state.value.layout
    }

    /** Wide / round slots of the layout in use. */
    val MAX_HIGHLIGHT: Int get() = CcPresets.get(ControlCenterPreferences.state.value.layout).pillSlots
    val MAX_GRID: Int get() = CcPresets.get(ControlCenterPreferences.state.value.layout).roundSlots

    /** Tiles the active layout ships with. */
    val DEFAULT: TileLayout get() = CcPresets.get(ControlCenterPreferences.state.value.layout).defaults()

    private var flow: MutableStateFlow<TileLayout>? = null
    private var sizeFlow: MutableStateFlow<Map<String, Float>>? = null

    @Synchronized fun sizes(ctx: Context): StateFlow<Map<String, Float>> = sizeFlow ?: MutableStateFlow(loadSizes(ctx)).also { sizeFlow = it }

    fun saveSize(ctx: Context, id: String, value: Float) {
        val clean = value.coerceIn(0.75f, 1.35f)
        val current = sizes(ctx).value.toMutableMap().apply { put(id, clean) }
        prefs(ctx).edit().putString("tile_sizes", current.entries.joinToString(";") { "${it.key}:${it.value}" }).apply()
        (sizes(ctx) as MutableStateFlow).value = current
    }

    private fun loadSizes(ctx: Context): Map<String, Float> = prefs(ctx).getString("tile_sizes", null)?.split(";")?.mapNotNull { entry ->
        val parts = entry.split(":", limit = 2); if (parts.size == 2) parts[0] to (parts[1].toFloatOrNull()?.coerceIn(0.75f, 1.35f) ?: 1f) else null
    }?.toMap() ?: emptyMap()

    @Synchronized
    fun layout(ctx: Context): StateFlow<TileLayout> = flow ?: MutableStateFlow(load(ctx)).also { flow = it }

    fun save(ctx: Context, layout: TileLayout) {
        val name = current(ctx).name
        val highlight = layout.highlight.distinct().take(MAX_HIGHLIGHT)
        val clean = layout.copy(highlight = highlight, grid = layout.grid.distinct().filter { it !in highlight }.take(MAX_GRID))
        prefs(ctx).edit()
            .putString("highlight_$name", clean.highlight.joinToString(","))
            .putString("grid_$name", clean.grid.joinToString(","))
            .apply()
        (layout(ctx) as MutableStateFlow).value = clean
    }

    /** Back to the tiles the active layout ships with. */
    fun reset(ctx: Context) {
        val name = current(ctx).name
        prefs(ctx).edit().remove("highlight_$name").remove("grid_$name").apply()
        reload(ctx)
    }

    /** Call after the layout changed: the lists of the new layout replace the old ones in the shade and the editor. */
    fun reload(ctx: Context) {
        (layout(ctx) as MutableStateFlow).value = load(ctx)
    }

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences("tiles_ios", Context.MODE_PRIVATE)

    private fun load(ctx: Context): TileLayout {
        val layout = current(ctx)
        val p = prefs(ctx)
        // The old Hiosly preset used four connectivity pills and a different round-tile order.
        // Clear that one-time saved assignment so the new iOS reference layout starts with the
        // correct Focus / round controls instead of accidentally placing Wi-Fi in the Focus slot.
        if (!p.getBoolean("ios26_reference_layout_migrated", false)) {
            p.edit()
                .remove("highlight_${layout.name}")
                .remove("grid_${layout.name}")
                .putBoolean("ios26_reference_layout_migrated", true)
                .apply()
        }
        val h = p.getString("highlight_${layout.name}", null)?.split(",")?.filter { it.isNotBlank() }
        val g = p.getString("grid_${layout.name}", null)?.split(",")?.filter { it.isNotBlank() }
        val preset = CcPresets.get(layout)
        // Nothing saved yet: the layout's own tiles. An empty saved list is respected (the user removed them all).
        return if (h == null || g == null) preset.defaults()
        else TileLayout(h.distinct().take(preset.pillSlots), g.distinct().take(preset.roundSlots))
    }
}
