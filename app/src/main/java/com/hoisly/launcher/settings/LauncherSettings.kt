package com.hoisly.launcher.settings

import com.hoisly.launcher.ui.theme.Tokens
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.hoisly.launcher.data.LayoutStore
import com.hoisly.launcher.data.LibraryConfig
import com.hoisly.launcher.data.libraryConfigFromJson
import com.hoisly.launcher.data.toJson
import com.hoisly.launcher.data.withOrphansCapped
import com.hoisly.launcher.ui.glass.GlassMode
import com.hoisly.launcher.ui.icon.IconAppearance
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import java.io.File

/** Default values, used when a key was never written. */
private val Defaults: SettingsState = SettingsState()

/**
 * Process-wide settings store backed by SharedPreferences.
 *
 * Both the home screen and the settings screen observe [state], so a change made in
 * settings is reflected on the home screen immediately.
 */
class LauncherSettings private constructor(context: Context) {
    private val appContext: Context = context.applicationContext
    private val prefs: SharedPreferences = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        migrateOnboarding()
        migrateAppAnimationStyle()
        migrateUnlockAnimationStyle()
        prefs.migrateHomeBehavior()
        migrateRowGap()
    }

    /** Sekali saja: pemasangan lama yang masih memakai jarak baris bawaan (15 / 18 dp) pindah ke 22 dp. */
    private fun migrateRowGap() {
        if (prefs.getBoolean("row_gap_22_done", false)) return
        val old = prefs.getFloat(KEY_GRID_ROW_GAP, -1f)
        prefs.edit {
            if (old == 15f || old == 18f) putFloat(KEY_GRID_ROW_GAP, 22f)
            putBoolean("row_gap_22_done", true)
        }
    }

    /** The app-animation picker is gone (single HOISLY SIGNATURE): drop the stale stored choice, never read it. */
    private fun migrateAppAnimationStyle() {
        // Old single picker (0 = Signature, 1 = Dynamic Island) now only decides the close style, once.
        if (prefs.contains(LEGACY_KEY_APP_ANIMATION_STYLE) && !prefs.contains(KEY_CLOSE_ANIM_STYLE)) {
            val old = prefs.getInt(LEGACY_KEY_APP_ANIMATION_STYLE, 0)
            prefs.edit { putInt(KEY_CLOSE_ANIM_STYLE, if (old == 1) 1 else 0) }
        }
        if (prefs.contains(LEGACY_KEY_APP_ANIMATION_STYLE)) prefs.edit { remove(LEGACY_KEY_APP_ANIMATION_STYLE) }
    }

    /** The unlock-style picker (Bloom / Frost / Blur) is gone: drop the stale stored choice, never read it. */
    private fun migrateUnlockAnimationStyle() {
        if (prefs.contains(LEGACY_KEY_UNLOCK_ANIMATION_STYLE)) prefs.edit { remove(LEGACY_KEY_UNLOCK_ANIMATION_STYLE) }
    }

    /** Once: move existing installs to the curved open / close motion at the new normal speed (50 %). */
    private fun migrateCurvedMotion() {
        if (prefs.getBoolean("curved_motion_v187", false)) return
        prefs.edit {
            putInt(KEY_ANIMATION_SPEED, 50)
            putInt(KEY_OPEN_ANIM_STYLE, 1)
            putInt(KEY_CLOSE_ANIM_STYLE, 2)
            putBoolean("curved_motion_v187", true)
        }
    }

    private val _state: MutableStateFlow<SettingsState> = run { migrateCurvedMotion(); MutableStateFlow(read().also(::publishEdge)) }
    val state: StateFlow<SettingsState> = _state

    /**
     * Every write goes through this store, so it publishes the new state itself right after
     * writing: one change, one emission. (A SharedPreferences listener is held only weakly and
     * R8 strips a write-only field, so a listener silently stopped working after a GC in release.)
     */
    private fun write(block: SharedPreferences.Editor.() -> Unit) {
        // apply() updates the in-memory values synchronously, so read() already sees them.
        prefs.edit(action = block)
        _state.value = read().also(::publishEdge)
    }

    /** Applies [transform] to the current settings and saves the result (values are clamped to their ranges). */
    fun update(transform: (SettingsState) -> SettingsState) {
        val next = transform(_state.value).sanitized()
        publishEdge(next)
        write {
            putBoolean(KEY_BLUR, next.blurEffect)
            putBoolean(KEY_CUSTOM_TEXT, next.customTextSize)
            putFloat(KEY_TEXT_SCALE, next.textScale)
            putFloat(KEY_LABEL_SPACING, next.labelSpacing)
            putFloat(KEY_GRID_SIDE, next.gridMargins.side.value)
            putFloat(KEY_GRID_TOP, next.gridMargins.top.value)
            putFloat(KEY_GRID_BOTTOM, next.gridMargins.bottom.value)
            putFloat(KEY_GRID_ROW_GAP, (next.gridMargins.rowGap ?: Tokens.GridRowGapDefault).value)
            putString(KEY_GRID_ALIGNMENT, next.gridAlignment.name)
            putFloat(KEY_WGRID_SIDE, next.widgetGrid.side?.value ?: -1f)
            putFloat(KEY_WGRID_TOP, next.widgetGrid.top?.value ?: -1f)
            putFloat(KEY_WGRID_GAP, next.widgetGrid.gap.value)
            putFloat(KEY_WGRID_ROW_HEIGHT, next.widgetGrid.rowHeight?.value ?: -1f)
            putBoolean(KEY_LAYOUT_LOCKED, next.layoutLocked)
            putString(KEY_TRANSITION, next.pageTransition.name)
            putBoolean(KEY_OPEN_ANIM, next.openCloseAnimation)
            putInt(KEY_OPEN_ANIM_STYLE, next.openAnimationStyle)
            putInt(KEY_CLOSE_ANIM_STYLE, next.closeAnimationStyle)
            putBoolean(KEY_RESUME_ANIM, next.resumeAnimation)
            putInt(KEY_ANIMATION_SPEED, next.animationSpeedPercent)
            putInt(KEY_ANIMATION_STRETCH, next.animationStretchPercent)
            com.hoisly.launcher.ui.home.AppMotion.stretch = next.animationStretchPercent / 100f
            putInt(KEY_UNLOCK_SPRING, next.unlockSpringPercent)
            putInt(KEY_NOTIFICATION_SPRING, next.notificationSpringPercent)
            com.hoisly.launcher.ui.theme.Motion.setSpeedPercent(legacyMotionPercent(next.animationSpeedPercent))
            putFloat(KEY_GLASS_TINT, next.glassTint)
            putBoolean(KEY_GLASS_EDGE, next.glassEdge)
            putString(KEY_GLASS_MODE, next.glassMode.name)
            putBoolean(KEY_PERFORMANCE_MODE, next.performanceMode)
            com.hoisly.launcher.ui.theme.Motion.applyPerformance(next.performanceMode)
            putFloat(KEY_GLASS_REFRACTION, next.glassRefraction)
            putFloat(KEY_GLASS_BLUR_STRENGTH, next.glassBlurStrength)
            putBoolean(KEY_GLASS_TILT, next.glassTiltLight)
            putFloat(KEY_EDGE_STRENGTH, next.glassEdgeStrength)
            putFloat(KEY_DARK_EDGE, next.glassDarkEdge)
            putBoolean(KEY_HOME_BLUR, next.homeBlur)
            putFloat(KEY_HOME_BLUR_RADIUS, next.homeBlurRadius)
            putFloat(KEY_MENU_DIM, next.menuDim)
            putFloat(KEY_ICON_SCALE, next.iconScale)
            putFloat(KEY_ICON_CORNER, next.iconCorner)
            putBoolean(KEY_SHOW_LABELS, next.showLabels)
            IconArea.entries.forEach { putAreaStyle(it, next.style(it)) }
            putFolders(next.folders)
            putString(KEY_ICON_APPEARANCE, next.iconAppearance.name)
            putString(KEY_ICON_PACK, next.iconPackPackage)
            putBoolean(KEY_ICON_TINT_WALLPAPER, next.iconTintFromWallpaper)
            putInt(KEY_ICON_TINT_COLOR, next.iconTintColor)
            putFloat(KEY_ICON_TINT_SATURATION, next.iconTintSaturation)
            putFloat("tint_tile_shade", next.tintTileShade)
            putInt("tint_glyph_light", next.tintGlyphLight)
            putInt("tint_edge_white_v2", next.tintEdgeWhite)
            putInt("tint_edge_black_v2", next.tintEdgeBlack)
            putFloat(KEY_PACK_HUE, next.packHue)
            putFloat(KEY_PACK_SAT, next.packSaturation)
            putFloat(KEY_PACK_BRIGHT, next.packBrightness)
            putInt(KEY_PACK_TINT, next.packTintColor)
            putFloat(KEY_PACK_TINT_AMOUNT, next.packTintAmount)
            putBoolean(KEY_PACK_AUTO, next.packAuto)
            putBoolean(KEY_TINT_CUSTOM_ICONS, next.tintCustomIcons)
            putBoolean(KEY_ICON_EDGE, next.iconEdge)
            putString(KEY_BADGES, next.badges.name)
            putString(KEY_BADGE_COLOR, next.badgeColor.name)
            putBoolean(KEY_SHOW_DOCK, next.showDock)
            putInt(KEY_DOCK_SLOTS, next.dockSlots)
            putBoolean(KEY_DOCK_BACKGROUND, next.dockBackground)
            putBoolean(KEY_SHOW_PILL, next.showPagePill)
            putHomeBehavior(next.homeBehavior)
            putBoolean(KEY_APP_LIBRARY, next.appLibrary)
            putString(KEY_LIBRARY, next.library.toJson())
            putStringSet(KEY_HIDDEN_MENU, next.hiddenMenuActions.map { it.name }.toSet())
            putBoolean(KEY_DYNAMIC_COLOR, next.dynamicColor)
            putIsland(next.island)
            putBoolean(KEY_ONBOARDING_DONE, next.onboardingDone)
            putFloat(KEY_WALLPAPER_DIM, next.wallpaperDim)
            putBoolean(KEY_KEEP_SCREEN_ON, next.keepScreenOn)
            putString(KEY_ORIENTATION, next.orientationLock.name)
            putBoolean(KEY_HIDE_NAV_BAR, next.hideNavigationBar)
            putFloat(KEY_SETTINGS_TEXT_SCALE, next.settingsTextScale)
            putFloat(KEY_SETTINGS_DIM, next.settingsDim)
            putBoolean(KEY_SHOW_FPS, next.showFps)
        }
    }

    // region UI Lab: look presets

    /**
     * The current look (glass, icons, animation, dock, grid margins, UI Lab sliders) as one line of text
     * that can be pasted into another Hoisly ([importLookCode]). Layout, hidden apps, names, icon packs
     * and the like are not part of it. Values keep their type ("f:", "i:", "b:", "s:" prefix).
     */
    fun exportLookCode(): String {
        val json = JSONObject()
        prefs.all.forEach { (key, value) ->
            if (!isLookKey(key)) return@forEach
            val encoded = when (value) {
                is Boolean -> "b:$value"
                is Int -> "i:$value"
                is Long -> "l:$value"
                is Float -> "f:$value"
                is String -> "s:$value"
                else -> null
            }
            if (encoded != null) json.put(key, encoded)
        }
        val payload = android.util.Base64.encodeToString(json.toString().toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP or android.util.Base64.URL_SAFE)
        return LOOK_PREFIX + payload
    }

    /** Applies a code made by [exportLookCode]. Returns how many values were applied, or -1 when [code] is not a valid code. */
    fun importLookCode(code: String): Int {
        val trimmed = code.trim()
        if (!trimmed.startsWith(LOOK_PREFIX)) return -1
        val values = runCatching {
            val text = String(android.util.Base64.decode(trimmed.removePrefix(LOOK_PREFIX), android.util.Base64.URL_SAFE), Charsets.UTF_8)
            val json = JSONObject(text)
            json.keys().asSequence().filter { isLookKey(it) }.mapNotNull { key ->
                val raw = json.getString(key)
                if (raw.length < 2 || raw[1] != ':') return@mapNotNull null
                val body = raw.substring(2)
                val typed: Any? = when (raw[0]) {
                    'b' -> body.toBooleanStrictOrNull()
                    'i' -> body.toIntOrNull()
                    'l' -> body.toLongOrNull()
                    'f' -> body.toFloatOrNull()
                    's' -> body
                    else -> null
                }
                typed?.let { key to it }
            }.toList()
        }.getOrNull() ?: return -1
        if (values.isEmpty()) return -1
        write {
            values.forEach { (key, value) ->
                when (value) {
                    is Boolean -> putBoolean(key, value)
                    is Int -> putInt(key, value)
                    is Long -> putLong(key, value)
                    is Float -> putFloat(key, value)
                    is String -> putString(key, value)
                }
            }
        }
        return values.size
    }

    /** Puts every look value back to its default; layout, hidden apps, names and custom icons stay. */
    fun resetLook() {
        write { prefs.all.keys.filter { isLookKey(it) }.forEach { remove(it) } }
    }

    // endregion

    /** "Get Started" on the last onboarding step: the setup is never shown again. */
    fun completeOnboarding(): Unit = update { it.copy(onboardingDone = true) }

    /**
     * Stores whether this install still needs the onboarding the first time the store is
     * created, so users updating from a version without it skip it (see [isOnboardingNeeded]).
     */
    private fun migrateOnboarding() {
        if (prefs.contains(KEY_ONBOARDING_DONE)) return
        val needed = isOnboardingNeeded(
            storedDone = null,
            hasSavedSettings = prefs.all.isNotEmpty(),
            hasSavedLayout = LayoutStore.hasSavedLayout(appContext),
        )
        prefs.edit { putBoolean(KEY_ONBOARDING_DONE, !needed) }
    }

    fun setBlurEffect(value: Boolean): Unit = update { it.copy(blurEffect = value) }
    fun setCustomTextSize(value: Boolean): Unit = update { it.copy(customTextSize = value) }
    fun setOpenCloseAnimation(value: Boolean): Unit = update { it.copy(openCloseAnimation = value) }

    fun setOpenAnimationStyle(value: Int): Unit = update { it.copy(openAnimationStyle = value.coerceIn(0, SettingsState.OPEN_STYLE_MAX)) }
    fun setCloseAnimationStyle(value: Int): Unit = update { it.copy(closeAnimationStyle = value.coerceIn(0, SettingsState.CLOSE_STYLE_MAX)) }
    fun setResumeAnimation(value: Boolean): Unit = update { it.copy(resumeAnimation = value) }
    fun setAnimationSpeedPercent(value: Int): Unit = update { it.copy(animationSpeedPercent = value.coerceIn(0, 100)) }
    fun setAnimationStretchPercent(value: Int): Unit = update { it.copy(animationStretchPercent = value.coerceIn(0, 70)) }
    fun setUnlockSpringPercent(value: Int): Unit = update { it.copy(unlockSpringPercent = value.coerceIn(0, 100)) }
    fun setNotificationSpringPercent(value: Int): Unit = update { it.copy(notificationSpringPercent = value.coerceIn(0, 100)) }
    fun setPageTransition(value: PageTransition): Unit = update { it.copy(pageTransition = value) }
    fun setTextScale(value: Float): Unit = update { it.copy(textScale = value) }
    fun setLayoutLocked(value: Boolean): Unit = update { it.copy(layoutLocked = value) }
    fun setDynamicColor(value: Boolean): Unit = update { it.copy(dynamicColor = value) }

    fun setMenuActionEnabled(action: MenuAction, enabled: Boolean): Unit = update {
        it.copy(hiddenMenuActions = if (enabled) it.hiddenMenuActions - action else it.hiddenMenuActions + action)
    }

    /**
     * Applies an App Library change ([com.hoisly.launcher.data.LibraryConfig] operations): one
     * write and one emission, nothing when it changes nothing. Assignments and pins of missing
     * apps beyond the limit are forgotten here ([withOrphansCapped]), never those of [keepUsers].
     */
    /** Kirim takaran garis tepi ke keyboard, Dynamic Island, dan komponen setelan. */
    private fun publishEdge(s: SettingsState) {
        val white = if (s.glassEdge) (0.85f * s.glassEdgeStrength).coerceIn(0f, 1f) else 0f
        val black = if (s.glassEdge) (0.38f * s.glassDarkEdge).coerceIn(0f, 1f) else 0f
        org.iosclone.keyboard.theme.CcEdge.white = white
        org.iosclone.keyboard.theme.CcEdge.black = black
        io.github.neoruaa.glasmio.glass.render.highlight.GlassEdgeLevels.white = white
        io.github.neoruaa.glasmio.glass.render.highlight.GlassEdgeLevels.black = black
    }

    fun updateLibrary(present: Set<String>, keepUsers: Set<String>, transform: (LibraryConfig) -> LibraryConfig) {
        val current = _state.value.library
        val next = transform(current).withOrphansCapped(present, keepUsers)
        if (next != current) write { putString(KEY_LIBRARY, next.toJson()) }
    }

    fun setAppHidden(appKey: String, hidden: Boolean) {
        val next = _state.value.hiddenApps.let { if (hidden) it + appKey else it - appKey }
        write { putStringSet(KEY_HIDDEN, next) }
    }

    /** Sets a custom label, or restores the original one when [label] is null or blank. */
    fun setCustomLabel(appKey: String, label: String?) {
        val next = _state.value.customLabels.toMutableMap()
        if (label.isNullOrBlank()) next.remove(appKey) else next[appKey] = label.trim()
        write { putString(KEY_LABELS, JSONObject(next as Map<*, *>).toString()) }
    }

    /** Where the custom icon image of an app is stored (it may not exist). */
    fun customIconFile(appKey: String): File =
        File(appContext.filesDir, "icons/${appKey.replace(Regex("[^A-Za-z0-9._-]"), "_")}.png")

    /** Call after writing [customIconFile]; bumps the version so every icon cache reloads it. */
    fun markCustomIconChanged(appKey: String) {
        val next = _state.value.customIcons + (appKey to System.currentTimeMillis())
        write { putString(KEY_ICONS, JSONObject(next as Map<*, *>).toString()) }
    }

    fun resetCustomIcon(appKey: String) {
        customIconFile(appKey).delete()
        val next = _state.value.customIcons - appKey
        write { putString(KEY_ICONS, JSONObject(next as Map<*, *>).toString()) }
    }

    private fun read(): SettingsState = readRaw().sanitized()

    private fun readRaw(): SettingsState = SettingsState(
        blurEffect = prefs.getBoolean(KEY_BLUR, true),
        customTextSize = prefs.getBoolean(KEY_CUSTOM_TEXT, false),
        textScale = prefs.getFloat(KEY_TEXT_SCALE, 1f),
        labelSpacing = prefs.getFloat(KEY_LABEL_SPACING, Defaults.labelSpacing),
        gridMargins = GridMargins(
            side = prefs.getFloat(KEY_GRID_SIDE, Defaults.gridMargins.side.value).dp,
            top = prefs.getFloat(KEY_GRID_TOP, Defaults.gridMargins.top.value).dp,
            bottom = prefs.getFloat(KEY_GRID_BOTTOM, Defaults.gridMargins.bottom.value).dp,
            rowGap = prefs.getFloat(KEY_GRID_ROW_GAP, (Defaults.gridMargins.rowGap ?: Tokens.GridRowGapDefault).value).dp,
        ),
        gridAlignment = prefs.getString(KEY_GRID_ALIGNMENT, null)
            ?.let { name -> GridAlignment.entries.firstOrNull { it.name == name } }
            ?: Defaults.gridAlignment,
        // Widgets follow the icon grid (one setting); the old separate widget_grid_* values are ignored.
        widgetGrid = WidgetGridPrefs(),
        layoutLocked = prefs.getBoolean(KEY_LAYOUT_LOCKED, Defaults.layoutLocked),
        pageTransition = prefs.getString(KEY_TRANSITION, null)
            ?.let { name -> PageTransition.entries.firstOrNull { it.name == name } }
            ?: PageTransition.Default,
        openCloseAnimation = prefs.getBoolean(KEY_OPEN_ANIM, true),
        // Styles that were removed (Glass Zoom, Spring Pop, Cinematic, Island Liquid / Bloom) fall back to Hoisly Signature.
        openAnimationStyle = prefs.getInt(KEY_OPEN_ANIM_STYLE, 1).let { if (it in 0..SettingsState.OPEN_STYLE_MAX) it else 0 },
        closeAnimationStyle = prefs.getInt(KEY_CLOSE_ANIM_STYLE, 2).let { if (it in 0..SettingsState.CLOSE_STYLE_MAX) it else 0 },
        resumeAnimation = prefs.getBoolean(KEY_RESUME_ANIM, true),
        animationSpeedPercent = prefs.getInt(KEY_ANIMATION_SPEED, Defaults.animationSpeedPercent).coerceIn(0, 100).also { com.hoisly.launcher.ui.theme.Motion.setSpeedPercent(legacyMotionPercent(it)) },
        animationStretchPercent = prefs.getInt(KEY_ANIMATION_STRETCH, Defaults.animationStretchPercent).coerceIn(0, 70)
            .also { com.hoisly.launcher.ui.home.AppMotion.stretch = it / 100f },
        unlockSpringPercent = prefs.getInt(KEY_UNLOCK_SPRING, SettingsState.DEFAULT_SPRING_PERCENT).coerceIn(0, 100),
        notificationSpringPercent = prefs.getInt(KEY_NOTIFICATION_SPRING, SettingsState.DEFAULT_SPRING_PERCENT).coerceIn(0, 100),
        glassTint = prefs.getFloat(KEY_GLASS_TINT, Defaults.glassTint),
        glassEdge = prefs.getBoolean(KEY_GLASS_EDGE, Defaults.glassEdge),
        glassMode = GlassMode.fromStored(prefs.getString(KEY_GLASS_MODE, null), Defaults.glassMode),
        performanceMode = prefs.getBoolean(KEY_PERFORMANCE_MODE, false).also { com.hoisly.launcher.ui.theme.Motion.applyPerformance(it) },
        glassRefraction = prefs.getFloat(KEY_GLASS_REFRACTION, Defaults.glassRefraction),
        glassBlurStrength = prefs.getFloat(KEY_GLASS_BLUR_STRENGTH, Defaults.glassBlurStrength),
        glassTiltLight = prefs.getBoolean(KEY_GLASS_TILT, Defaults.glassTiltLight),
        glassEdgeStrength = prefs.getFloat(KEY_EDGE_STRENGTH, Defaults.glassEdgeStrength),
        glassDarkEdge = prefs.getFloat(KEY_DARK_EDGE, Defaults.glassDarkEdge),
        homeBlur = prefs.getBoolean(KEY_HOME_BLUR, Defaults.homeBlur),
        homeBlurRadius = prefs.getFloat(KEY_HOME_BLUR_RADIUS, Defaults.homeBlurRadius),
        menuDim = prefs.getFloat(KEY_MENU_DIM, Defaults.menuDim),
        iconScale = prefs.getFloat(KEY_ICON_SCALE, Defaults.iconScale),
        iconCorner = prefs.getFloat(KEY_ICON_CORNER, Defaults.iconCorner),
        showLabels = prefs.getBoolean(KEY_SHOW_LABELS, Defaults.showLabels),
        homeStyle = readAreaStyle(IconArea.Home),
        dockStyle = readAreaStyle(IconArea.Dock),
        folderStyle = readAreaStyle(IconArea.Folder),
        folders = FolderPreferences.fromStored(prefs.all),
        iconAppearance = IconAppearance.fromStored(prefs.getString(KEY_ICON_APPEARANCE, null)),
        // The bundled glass looks were removed: a saved "hoisly:" id means the default icons.
        iconPackPackage = prefs.getString(KEY_ICON_PACK, null)?.takeUnless { it.startsWith("hoisly:") },
        iconTintFromWallpaper = prefs.getBoolean(KEY_ICON_TINT_WALLPAPER, Defaults.iconTintFromWallpaper),
        iconTintColor = prefs.getInt(KEY_ICON_TINT_COLOR, Defaults.iconTintColor),
        iconTintSaturation = prefs.getFloat(KEY_ICON_TINT_SATURATION, Defaults.iconTintSaturation),
        tintTileShade = prefs.getFloat("tint_tile_shade", 0.5f),
        tintGlyphLight = prefs.getInt("tint_glyph_light", 40),
        tintEdgeWhite = prefs.getInt("tint_edge_white_v2", 50),
        tintEdgeBlack = prefs.getInt("tint_edge_black_v2", 50),
        packHue = prefs.getFloat(KEY_PACK_HUE, Defaults.packHue),
        packSaturation = prefs.getFloat(KEY_PACK_SAT, Defaults.packSaturation),
        packBrightness = prefs.getFloat(KEY_PACK_BRIGHT, Defaults.packBrightness),
        packTintColor = prefs.getInt(KEY_PACK_TINT, Defaults.packTintColor),
        packTintAmount = prefs.getFloat(KEY_PACK_TINT_AMOUNT, Defaults.packTintAmount),
        packAuto = prefs.getBoolean(KEY_PACK_AUTO, Defaults.packAuto),
        tintCustomIcons = prefs.getBoolean(KEY_TINT_CUSTOM_ICONS, Defaults.tintCustomIcons),
        iconEdge = prefs.getBoolean(KEY_ICON_EDGE, Defaults.iconEdge),
        badges = BadgeStyle.fromStored(prefs.getString(KEY_BADGES, Defaults.badges.name)),
        badgeColor = BadgeColor.fromStored(prefs.getString(KEY_BADGE_COLOR, null)),
        showDock = prefs.getBoolean(KEY_SHOW_DOCK, Defaults.showDock),
        dockSlots = prefs.getInt(KEY_DOCK_SLOTS, Defaults.dockSlots),
        dockBackground = prefs.getBoolean(KEY_DOCK_BACKGROUND, Defaults.dockBackground),
        showPagePill = prefs.getBoolean(KEY_SHOW_PILL, Defaults.showPagePill),
        homeBehavior = prefs.readHomeBehavior(),
        appLibrary = prefs.getBoolean(KEY_APP_LIBRARY, Defaults.appLibrary),
        library = libraryConfigFromJson(prefs.getString(KEY_LIBRARY, null)),
        hiddenMenuActions = prefs.getStringSet(KEY_HIDDEN_MENU, emptySet()).orEmpty()
            .mapNotNull { name -> MenuAction.entries.firstOrNull { it.name == name } }.toSet(),
        hiddenApps = prefs.getStringSet(KEY_HIDDEN, emptySet()).orEmpty().toSet(),
        customLabels = readJsonMap(KEY_LABELS) { obj, key -> obj.getString(key) },
        customIcons = readJsonMap(KEY_ICONS) { obj, key -> obj.getLong(key) },
        dynamicColor = prefs.getBoolean(KEY_DYNAMIC_COLOR, Defaults.dynamicColor),
        island = IslandPreferences.fromStored(prefs.all),
        onboardingDone = prefs.getBoolean(KEY_ONBOARDING_DONE, Defaults.onboardingDone),
        wallpaperDim = prefs.getFloat(KEY_WALLPAPER_DIM, Defaults.wallpaperDim),
        keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, Defaults.keepScreenOn),
        orientationLock = OrientationLock.fromStored(prefs.getString(KEY_ORIENTATION, null)),
        hideNavigationBar = prefs.getBoolean(KEY_HIDE_NAV_BAR, Defaults.hideNavigationBar),
        settingsTextScale = prefs.getFloat(KEY_SETTINGS_TEXT_SCALE, Defaults.settingsTextScale),
        settingsDim = prefs.getFloat(KEY_SETTINGS_DIM, Defaults.settingsDim),
        showFps = prefs.getBoolean(KEY_SHOW_FPS, Defaults.showFps),
    )

    /** An inherited value is stored as a missing key. */
    private fun SharedPreferences.Editor.putAreaStyle(area: IconArea, style: AreaStyle) {
        val key = area.keyPrefix
        style.iconScale?.let { putFloat("${key}_icon_scale", it) } ?: remove("${key}_icon_scale")
        style.labelScale?.let { putFloat("${key}_label_scale", it) } ?: remove("${key}_label_scale")
        style.showLabels?.let { putBoolean("${key}_labels", it) } ?: remove("${key}_labels")
    }

    private fun readAreaStyle(area: IconArea): AreaStyle {
        val key = area.keyPrefix
        return AreaStyle(
            iconScale = "${key}_icon_scale".takeIf(prefs::contains)?.let { prefs.getFloat(it, 1f) },
            labelScale = "${key}_label_scale".takeIf(prefs::contains)?.let { prefs.getFloat(it, 1f) },
            showLabels = "${key}_labels".takeIf(prefs::contains)?.let { prefs.getBoolean(it, true) },
        )
    }

    private val IconArea.keyPrefix: String get() = "area_${name.lowercase()}"

    private fun <T> readJsonMap(prefKey: String, value: (JSONObject, String) -> T): Map<String, T> {
        val json = prefs.getString(prefKey, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(json)
            obj.keys().asSequence().associateWith { value(obj, it) }
        }.getOrDefault(emptyMap())
    }

    /** Every stored setting, for a backup. */
    fun exportValues(): Map<String, Any?> = prefs.all.mapValues { it.value }

    /**
     * Replaces all stored settings with [values] (restore). Written synchronously, because the
     * process is restarted right after; false when the write failed.
     */
    fun importValues(values: Map<String, Any>): Boolean {
        val written = prefs.edit().apply {
            clear()
            values.forEach { (key, value) ->
                when (value) {
                    is Boolean -> putBoolean(key, value)
                    is Int -> putInt(key, value)
                    is Long -> putLong(key, value)
                    is Float -> putFloat(key, value)
                    is String -> putString(key, value)
                    is Set<*> -> putStringSet(key, value.filterIsInstance<String>().toSet())
                }
            }
        }.commit()
        if (written) _state.value = read()
        return written
    }

    /**
     * Applies the settings of a saved preset on top of the current ones (icon pack, glass, animations, dock, folders,
     * island...). Unlike [importValues] nothing is cleared and no restart is needed; the onboarding flag stays as it is.
     */
    /** Pengaturan pemakaian Hoisly: tidak ikut diganti oleh preset / tema. */
    private val NOT_IN_THEME = setOf(
        "layout_locked", "hidden_apps", "hidden_menu_actions", "app_library_config", "performance_mode",
        "lab_keep_screen_on", "lab_orientation", "lab_hide_nav_bar", "lab_settings_text_scale", "lab_settings_dim", "lab_show_fps",
    )

    fun applyPreset(values: Map<String, Any>): Boolean {
        val written = prefs.edit().apply {
            // Pengirim memakai ikon bawaan / tanpa ikon ganti manual: kuncinya tidak tersimpan di preset.
            // Pilihan ikon lama penerima harus dihapus, kalau tidak ikonnya tidak ikut berubah.
            if (KEY_ICON_PACK !in values) remove(KEY_ICON_PACK)
            if (KEY_ICONS !in values) remove(KEY_ICONS)
            values.forEach { (key, value) ->
                if (key == KEY_ONBOARDING_DONE || key in NOT_IN_THEME) return@forEach
                when (value) {
                    is Boolean -> putBoolean(key, value)
                    is Int -> putInt(key, value)
                    is Long -> putLong(key, value)
                    is Float -> putFloat(key, value)
                    is String -> putString(key, value)
                    is Set<*> -> putStringSet(key, value.filterIsInstance<String>().toSet())
                }
            }
        }.commit()
        if (written) {
            _state.value = read().also(::publishEdge)
            // Re-save through the normal path so side effects (animation speed, performance mode) are applied too.
            update { it }
        }
        return written
    }

    companion object {
        private const val KEY_BLUR = "blur_effect"
        private const val KEY_CUSTOM_TEXT = "custom_text_size"
        private const val KEY_TEXT_SCALE = "text_scale"
        private const val KEY_LABEL_SPACING = "icon_label_spacing"
        /** Rows of the four-column grid before the grid was saved with the layout; only read to migrate it. */
        private const val KEY_LEGACY_GRID_ROWS = "grid_rows"
        private const val KEY_GRID_SIDE = "grid_margin_side"
        private const val KEY_GRID_TOP = "grid_margin_top"
        private const val KEY_GRID_BOTTOM = "grid_margin_bottom"
        private const val KEY_GRID_ROW_GAP = "grid_row_gap"
        private const val KEY_GRID_ALIGNMENT = "grid_alignment"
        private const val KEY_WGRID_SIDE = "widget_grid_side"
        private const val KEY_WGRID_TOP = "widget_grid_top"
        private const val KEY_WGRID_GAP = "widget_grid_gap"
        private const val KEY_WGRID_ROW_HEIGHT = "widget_grid_row_height"
        private const val KEY_LAYOUT_LOCKED = "layout_locked"
        private const val KEY_TRANSITION = "page_transition"
        private const val KEY_OPEN_ANIM = "open_close_animation"
        private const val KEY_OPEN_ANIM_STYLE = "app_open_animation_style"
        private const val KEY_CLOSE_ANIM_STYLE = "app_close_animation_style"
        private const val KEY_RESUME_ANIM = "resume_animation"
        /**
         * The slider is now an animation scale where 80 % = 1x. The rest of the launcher's springs (Motion) were tuned at the old
         * default of 30 %, so 80 % must still give them exactly that: 80 -> 30, lower stays slower, higher a bit faster.
         */
        internal fun legacyMotionPercent(scalePercent: Int): Int {
            // The default (50) lands on 70, where Motion's duration multiplier is about 1x.
            val p = scalePercent.coerceIn(0, 100)
            return if (p <= 50) p * 70 / 50 else 70 + (p - 50) * 30 / 50
        }

        private const val KEY_ANIMATION_STRETCH = "animation_stretch_percent_v4"
        private const val KEY_ANIMATION_SPEED = "animation_speed_percent"
        private const val KEY_UNLOCK_SPRING = "unlock_spring_percent"
        private const val KEY_NOTIFICATION_SPRING = "notification_spring_percent"
        /** Retired picker (HIOSLY 1-3): the key is only ever removed, see [migrateAppAnimationStyle]. */
        private const val LEGACY_KEY_APP_ANIMATION_STYLE = "app_animation_style"
        /** Retired picker (Bloom / Frost / Blur): only ever removed, see [migrateUnlockAnimationStyle]. */
        private const val LEGACY_KEY_UNLOCK_ANIMATION_STYLE = "unlock_animation_style"
        private const val KEY_HIDDEN = "hidden_apps"
        private const val KEY_LABELS = "custom_labels"
        private const val KEY_ICONS = "custom_icons"
        private const val KEY_GLASS_TINT = "glass_tint"
        private const val KEY_GLASS_EDGE = "glass_edge"
        private const val KEY_GLASS_MODE = "glass_mode"
        private const val KEY_PERFORMANCE_MODE = "performance_mode"
        private const val KEY_GLASS_REFRACTION = "glass_refraction"
        private const val KEY_GLASS_BLUR_STRENGTH = "glass_blur_strength_v1"
        private const val KEY_GLASS_TILT = "glass_tilt_light"
        private const val KEY_EDGE_STRENGTH = "glass_edge_line"
        private const val KEY_DARK_EDGE = "glass_edge_dark"
        private const val KEY_HOME_BLUR = "home_blur"
        private const val KEY_HOME_BLUR_RADIUS = "home_blur_radius"
        private const val KEY_MENU_DIM = "menu_dim"
        private const val KEY_ICON_SCALE = "icon_scale"
        private const val KEY_ICON_CORNER = "icon_corner"
        private const val KEY_SHOW_LABELS = "show_labels"
        private const val KEY_ICON_APPEARANCE = "icon_appearance"
        private const val KEY_ICON_PACK = "icon_pack_package"
        private const val KEY_ICON_TINT_WALLPAPER = "icon_tint_wallpaper"
        private const val KEY_ICON_TINT_COLOR = "icon_tint_color"
        private const val KEY_ICON_TINT_SATURATION = "icon_tint_saturation"
        private const val KEY_PACK_HUE = "pack_color_hue"
        private const val KEY_PACK_SAT = "pack_color_saturation"
        private const val KEY_PACK_BRIGHT = "pack_color_brightness"
        private const val KEY_PACK_TINT = "pack_color_tint"
        private const val KEY_PACK_TINT_AMOUNT = "pack_color_tint_amount"
        private const val KEY_PACK_AUTO = "pack_color_auto"
        private const val KEY_TINT_CUSTOM_ICONS = "tint_custom_icons"
        private const val KEY_ICON_EDGE = "icon_edge"
        private const val KEY_BADGES = "notification_badges"
        private const val KEY_BADGE_COLOR = "notification_badge_color"
        private const val KEY_SHOW_DOCK = "show_dock"
        private const val KEY_DOCK_SLOTS = "dock_slots"
        private const val KEY_DOCK_BACKGROUND = "dock_background"
        private const val KEY_SHOW_PILL = "show_page_pill"
        private const val KEY_APP_LIBRARY = "app_library"
        private const val KEY_LIBRARY = "app_library_config"
        private const val KEY_HIDDEN_MENU = "hidden_menu_actions"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
        private const val KEY_DYNAMIC_COLOR = "dynamic_color"
        private const val KEY_WALLPAPER_DIM = "lab_wallpaper_dim"
        private const val KEY_KEEP_SCREEN_ON = "lab_keep_screen_on"
        private const val KEY_ORIENTATION = "lab_orientation"
        private const val KEY_HIDE_NAV_BAR = "lab_hide_nav_bar"
        private const val KEY_SETTINGS_TEXT_SCALE = "lab_settings_text_scale"
        private const val KEY_SETTINGS_DIM = "lab_settings_dim"
        private const val KEY_SHOW_FPS = "lab_show_fps"

        private const val LOOK_PREFIX = "HOISLY-LOOK:"

        /** Preference keys that belong to the look of the launcher (shared by look codes and the look reset). */
        private val LOOK_KEYS: Set<String> = setOf(
            KEY_BLUR, KEY_CUSTOM_TEXT, KEY_TEXT_SCALE, KEY_LABEL_SPACING,
            KEY_GRID_SIDE, KEY_GRID_TOP, KEY_GRID_BOTTOM, KEY_GRID_ROW_GAP, KEY_GRID_ALIGNMENT,
            KEY_WGRID_SIDE, KEY_WGRID_TOP, KEY_WGRID_GAP, KEY_WGRID_ROW_HEIGHT,
            KEY_TRANSITION, KEY_OPEN_ANIM, KEY_OPEN_ANIM_STYLE, KEY_CLOSE_ANIM_STYLE, KEY_RESUME_ANIM, KEY_ANIMATION_SPEED, KEY_ANIMATION_STRETCH, KEY_UNLOCK_SPRING, KEY_NOTIFICATION_SPRING,
            KEY_GLASS_TINT, KEY_GLASS_EDGE, KEY_EDGE_STRENGTH, KEY_DARK_EDGE, KEY_GLASS_MODE, KEY_PERFORMANCE_MODE, KEY_GLASS_REFRACTION, KEY_GLASS_BLUR_STRENGTH, KEY_GLASS_TILT,
            KEY_HOME_BLUR, KEY_HOME_BLUR_RADIUS, KEY_MENU_DIM,
            KEY_ICON_SCALE, KEY_ICON_CORNER, KEY_SHOW_LABELS, KEY_ICON_APPEARANCE,
            KEY_ICON_TINT_WALLPAPER, KEY_ICON_TINT_COLOR, KEY_ICON_TINT_SATURATION, "tint_tile_shade", "tint_glyph_light", KEY_TINT_CUSTOM_ICONS, KEY_ICON_EDGE,
            KEY_PACK_HUE, KEY_PACK_SAT, KEY_PACK_BRIGHT, KEY_PACK_TINT, KEY_PACK_TINT_AMOUNT, KEY_PACK_AUTO,
            KEY_BADGES, KEY_BADGE_COLOR, KEY_SHOW_DOCK, KEY_DOCK_SLOTS, KEY_DOCK_BACKGROUND, KEY_SHOW_PILL, KEY_DYNAMIC_COLOR,
            KEY_WALLPAPER_DIM, KEY_SETTINGS_TEXT_SCALE, KEY_SETTINGS_DIM,
        )

        private fun isLookKey(key: String): Boolean = key in LOOK_KEYS || key.startsWith("area_")

        @Volatile
        private var instance: LauncherSettings? = null

        /**
         * Grid rows saved by versions that kept them in the settings, null when never chosen.
         * The layout file stores its grid since then, so this is read only for older layouts.
         */
        fun legacyGridRows(context: Context): Int? {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return if (prefs.contains(KEY_LEGACY_GRID_ROWS)) prefs.getInt(KEY_LEGACY_GRID_ROWS, 0) else null
        }

        private const val PREFS_NAME = "settings"

        fun get(context: Context): LauncherSettings =
            instance ?: synchronized(this) { instance ?: LauncherSettings(context).also { instance = it } }
    }
}
