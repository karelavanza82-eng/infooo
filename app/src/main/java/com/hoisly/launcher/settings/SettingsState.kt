package com.hoisly.launcher.settings

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.data.DEFAULT_DOCK_CAPACITY
import com.hoisly.launcher.data.DOCK_CAPACITY_OPTIONS
import com.hoisly.launcher.data.LibraryConfig
import com.hoisly.launcher.ui.glass.GlassMode
import com.hoisly.launcher.ui.icon.DEFAULT_ICON_TINT
import com.hoisly.launcher.ui.icon.IconAppearance
import com.hoisly.launcher.ui.theme.Tokens

/** How home screen pages animate while swiping between them. */
enum class PageTransition { Default, Rotation, Flip, ZoomIn, Alpha }

/** Items of the long-press menu that the user can turn off. */
enum class MenuAction {
    Shortcuts, RenameFolder, AddToHome, AppInfo, Dock, HideApp, EditHome, RemoveApp,
    /** App Library only: pin or unpin the app at the top of the library. */
    LibraryPin,
    /** App Library only: choose the app's category. */
    LibraryCategory,
}

/** Orientation the home screen is allowed to rotate to. */
enum class OrientationLock {
    Portrait, Auto, Landscape;

    companion object {
        fun fromStored(name: String?): OrientationLock = entries.firstOrNull { it.name == name } ?: Portrait
    }
}

/** Notification counts on app icons: off, the number in a red circle, or just a red dot. */
enum class BadgeStyle {
    Off, Number, Dot, Custom;

    companion object {
        fun fromStored(name: String?): BadgeStyle = entries.firstOrNull { it.name == name } ?: Number
    }
}

/** Colour of the notification badge: classic red, or the system colour taken from the wallpaper (number darker than the box). */
enum class BadgeColor {
    Red, System;

    companion object {
        fun fromStored(name: String?): BadgeColor = entries.firstOrNull { it.name == name } ?: Red
    }
}

/** Every user-configurable option of the launcher. Defaults match a fresh install. */
data class SettingsState(
    /** Frosted glass (blurred wallpaper) on the dock, pills and menus. Off = flat tint. */
    val blurEffect: Boolean = true,
    /** Whether [textScale] is applied to icon labels. */
    val customTextSize: Boolean = false,
    /** Icon label size multiplier, see [MIN_TEXT_SCALE]..[MAX_TEXT_SCALE]. */
    val textScale: Float = 1f,
    /** Vertical distance between an app icon and its label, in dp. */
    val labelSpacing: Float = 6f,
    /** Space around the home grid; the grid size itself is saved with the layout (see LayoutData.grid). */
    val gridMargins: GridMargins = GridMargins.Default,
    val gridAlignment: GridAlignment = GridAlignment.Top,
    /** Margins, gap and row height of the widgets, apart from the icons' [gridMargins]. */
    val widgetGrid: WidgetGridPrefs = WidgetGridPrefs(),
    /** Turns off moving, adding and removing things on the Home Screen; apps still open and pages still swipe. */
    val layoutLocked: Boolean = false,
    val pageTransition: PageTransition = PageTransition.Default,
    /** Scale animation when an app is launched from its icon. */
    val openCloseAnimation: Boolean = true,
    /** How an app opens: 0 = Hoisly Signature, 1 = Flagship Glide. Mixes freely with [closeAnimationStyle]. */
    val openAnimationStyle: Int = 1,
    /** How an app closes: 0 = Signature, 1 = Dynamic Island, 2..5 = flagship styles, 6..7 = new island styles. */
    val closeAnimationStyle: Int = 2,
    /** Icons zoom into place when returning to the home screen from an app. */
    val resumeAnimation: Boolean = true,
    /** Global animation speed preference, 0 = slowest and 100 = fastest. */
    val animationSpeedPercent: Int = 50,
    /** "Melar" of the Flagship Glide card, 0..30. */
    val animationStretchPercent: Int = 70,
    /**
     * Speed of the icon spring after the PIN / unlock. Separate from [animationSpeedPercent] and from
     * [notificationSpringPercent]. 20 % (default) plays like 0 % of the app animation speed; lower is slower.
     */
    val unlockSpringPercent: Int = DEFAULT_SPRING_PERCENT,
    /** Speed of the icon spring after the Notification Center closes. Same scale as [unlockSpringPercent]. */
    val notificationSpringPercent: Int = DEFAULT_SPRING_PERCENT,

    /** Opacity of the white tint laid over glass surfaces, see [MAX_GLASS_TINT]. */
    val glassTint: Float = DEFAULT_GLASS_TINT,
    /** Thin highlight along the edge of glass surfaces. */
    val glassEdge: Boolean = true,
    /** Frosted or Liquid glass; Liquid needs Android 13+ and falls back to Frosted elsewhere. */
    val glassMode: GlassMode = DEFAULT_GLASS_MODE,
    /**
     * Performance mode: every feature stays on, but the costly effects (Liquid glass, tilt light,
     * bouncy springs, endless decorative loops) are switched off and glass is always Frosted.
     */
    val performanceMode: Boolean = false,
    /** How strongly the rim of Liquid glass bends the wallpaper, 0..1. */
    val glassRefraction: Float = DEFAULT_GLASS_REFRACTION,
    /** Blur strength inside Liquid Glass surfaces, independent from tint/opacity (0..1). */
    val glassBlurStrength: Float = DEFAULT_GLASS_BLUR_STRENGTH,
    /** The highlight of Liquid glass follows the tilt of the phone. */
    val glassTiltLight: Boolean = true,
    val glassEdgeStrength: Float = 1.0f,
    val vitroBlur: Float = 0.35f,
    val vitroBgBlur: Float = 0.6f,
    val vitroBgDim: Float = 0.35f,
    val vitroBrightness: Float = 0.10f,
    val vitroRefraction: Float = 0.55f,
    val vitroHighlight: Float = 1.0f,
    val vitroSaturation: Float = 1.5f,
    /** Blur the home screen behind folders, menus and search. */
    val homeBlur: Boolean = true,
    /** Radius of [homeBlur] in dp, see [MIN_HOME_BLUR]..[MAX_HOME_BLUR]. */
    val homeBlurRadius: Float = DEFAULT_HOME_BLUR,
    /** How much the screen is darkened behind the long-press menu (0..[MAX_MENU_DIM]). */
    val menuDim: Float = DEFAULT_MENU_DIM,

    /** App icon size multiplier, see [MIN_ICON_SCALE]..[MAX_ICON_SCALE]. */
    val iconScale: Float = 1f,
    /** Icon corner radius relative to the icon size: 0 is a square, 0.5 a circle. */
    val iconCorner: Float = DEFAULT_ICON_CORNER,
    /** Labels under home screen and folder icons. */
    val showLabels: Boolean = true,
    /** Own icon and label sizes of the home pages, the dock and folders; inherited by default. */
    val homeStyle: AreaStyle = AreaStyle.Inherit,
    val dockStyle: AreaStyle = AreaStyle.Inherit,
    val folderStyle: AreaStyle = AreaStyle.Inherit,
    val folders: FolderPreferences = FolderPreferences(),
    /** Default, Dark, Tinted or Auto (Default/Dark following the system theme). */
    val iconAppearance: IconAppearance = IconAppearance.Default,
    /** Selected third-party icon pack package; null uses Hoisly built-in icons. */
    val iconPackPackage: String? = null,
    /** Tinted icons take their hue from the wallpaper instead of [iconTintColor]. */
    val iconTintFromWallpaper: Boolean = true,
    /** Opaque ARGB color picked by the user for Tinted icons. */
    val iconTintColor: Int = DEFAULT_ICON_TINT,
    /** Saturation of the tint, 0 (white) to 1 (vivid). */
    val iconTintSaturation: Float = DEFAULT_TINT_SATURATION,
    /** Colour adjustment of icons from an installed icon pack (hue / saturation / brightness / tint). */
    val packHue: Float = 0f,
    val packSaturation: Float = 1f,
    val packBrightness: Float = 0f,
    val packTintColor: Int = com.hoisly.launcher.ui.icon.DEFAULT_PACK_TINT,
    val packTintAmount: Float = 0f,
    /** Icon-pack icons become frosted glass in the wallpaper's colour, live; no manual colour settings. */
    val packAuto: Boolean = true,
    /** Whether Dark and Tinted also restyle custom icons picked by the user. */
    val tintCustomIcons: Boolean = true,
    /** The glass edge highlight (as on the dock and menus) along every app icon, in every appearance. */
    val iconEdge: Boolean = true,
    /** Off until the user picks a style; counts need notification access, checked at runtime. */
    val badges: BadgeStyle = BadgeStyle.Number,
    /** Red (default) or the wallpaper's system colour. */
    val badgeColor: BadgeColor = BadgeColor.Red,

    val showDock: Boolean = true,
    /** Favorite apps the dock holds, one of [DOCK_CAPACITY_OPTIONS]. */
    val dockSlots: Int = DEFAULT_DOCK_CAPACITY,
    /** Glass background behind the dock icons. */
    val dockBackground: Boolean = true,
    /** The "Search" / page dots pill above the dock. */
    val showPagePill: Boolean = true,
    /** Saved gesture commands, Home navigation and launcher feedback. */
    val homeBehavior: HomeBehavior = HomeBehavior(),
    /** The optional App Library page; disabling it preserves its configuration. */
    val appLibrary: Boolean = true,
    /** View, categories, pins and new-app placement of the App Library. */
    val library: LibraryConfig = LibraryConfig(),
    /** Long-press menu items the user turned off. */
    val hiddenMenuActions: Set<MenuAction> = emptySet(),

    /** Keys ([com.hoisly.launcher.data.AppInfo.key]) of apps hidden from the home screen. */
    val hiddenApps: Set<String> = emptySet(),
    /** App key → label chosen by the user. */
    val customLabels: Map<String, String> = emptyMap(),
    /** App key → version stamp of a custom icon image stored in [LauncherSettings.customIconFile]. */
    val customIcons: Map<String, Long> = emptyMap(),

    /** Accent color of buttons, switches and sliders taken from the wallpaper (Dynamic Color). */
    val dynamicColor: Boolean = false,

    /** UI Lab: how much the wallpaper is darkened behind the home screen (0..[MAX_WALLPAPER_DIM]). */
    val wallpaperDim: Float = 0f,
    /** UI Lab: the screen stays on while the home screen is in front. */
    val keepScreenOn: Boolean = false,
    /** UI Lab: portrait (as before), sensor-controlled or landscape home screen. */
    val orientationLock: OrientationLock = OrientationLock.Portrait,
    /** UI Lab: the navigation bar is hidden on the home screen (swipe from the edge to peek). */
    val hideNavigationBar: Boolean = false,
    /** UI Lab: text size multiplier of the settings app only, see [MIN_SETTINGS_TEXT]..[MAX_SETTINGS_TEXT]. */
    val settingsTextScale: Float = 1f,
    /** UI Lab: darkness of the blurred wallpaper behind settings pages. */
    val settingsDim: Float = DEFAULT_SETTINGS_DIM,
    /** UI Lab: live frame-rate readout over the home screen. */
    val showFps: Boolean = false,

    /** Optional music/charging window; access is checked separately at runtime. */
    val island: IslandPreferences = IslandPreferences(),

    /** The first-run setup was finished with "Get Started" (or the install predates it, see [isOnboardingNeeded]). */
    val onboardingDone: Boolean = false,
) {
    /** The label multiplier that should actually be used. */
    val labelScale: Float get() = if (customTextSize) textScale else 1f

    /** General icon size; the home pages, the dock and folders may override it ([look]). */
    val iconSize: Dp get() = Tokens.IconSize * iconScale

    fun style(area: IconArea): AreaStyle = when (area) {
        IconArea.Home -> homeStyle
        IconArea.Dock -> dockStyle
        IconArea.Folder -> folderStyle
    }

    fun withStyle(area: IconArea, style: AreaStyle): SettingsState = when (area) {
        IconArea.Home -> copy(homeStyle = style)
        IconArea.Dock -> copy(
            dockStyle = style,
            homeStyle = if (style.iconScale != dockStyle.iconScale) {
                homeStyle.copy(iconScale = style.iconScale ?: iconScale)
            } else homeStyle,
        )
        IconArea.Folder -> copy(folderStyle = style)
    }

    /** What [area] draws: its own values, the general ones otherwise. The dock shows no names unless asked to. */
    fun look(area: IconArea): AreaLook {
        val style = style(area)
        return AreaLook(
            iconScale = style.iconScale ?: iconScale,
            labelScale = style.labelScale ?: labelScale,
            showLabels = style.showLabels ?: (area != IconArea.Dock && showLabels),
        )
    }

    /**
     * Dock height: grows and shrinks with the dock icons so their margins stay the same, and
     * makes room for [dockLabelBlock] (gap and one line of text) when the dock shows names.
     */
    fun dockHeight(dockLabelBlock: Dp): Dp {
        val dock = look(IconArea.Dock)
        return Tokens.DockHeight + (dock.iconSize - Tokens.IconSize) + if (dock.showLabels) dockLabelBlock else 0.dp
    }

    /** Space under the home grid taken by the page pill and the dock. */
    fun bottomBarHeight(dockLabelBlock: Dp): Dp =
        (if (showPagePill) Tokens.PillHeight + PILL_MARGIN * 2 else 0.dp) +
            (if (showDock) dockHeight(dockLabelBlock) + Tokens.DockBottomMargin else 0.dp)

    fun isMenuActionEnabled(action: MenuAction): Boolean = action !in hiddenMenuActions

    /** Search can be opened from a home page: the swipe or the "Search" pill. */
    val hasHomeSearch: Boolean get() = homeBehavior.swipeUp == HomeAction.Search || homeBehavior.swipeDown == HomeAction.Search ||
        homeBehavior.emptyDoubleTap == HomeAction.Search || homeBehavior.repeatHome == HomeAction.Search || showPagePill

    /** Brings every numeric value back into its allowed range. */
    fun sanitized(): SettingsState = copy(
        textScale = textScale.coerceIn(MIN_TEXT_SCALE, MAX_TEXT_SCALE),
        animationSpeedPercent = animationSpeedPercent.coerceIn(0, 100),
        animationStretchPercent = animationStretchPercent.coerceIn(0, 70),
        unlockSpringPercent = unlockSpringPercent.coerceIn(0, 100),
        notificationSpringPercent = notificationSpringPercent.coerceIn(0, 100),
        openAnimationStyle = openAnimationStyle.coerceIn(0, OPEN_STYLE_MAX),
        closeAnimationStyle = closeAnimationStyle.coerceIn(0, CLOSE_STYLE_MAX),
        labelSpacing = if (labelSpacing.isNaN()) 6f else labelSpacing.coerceIn(MIN_LABEL_SPACING, MAX_LABEL_SPACING),
        gridMargins = gridMargins.sanitized(),
        widgetGrid = widgetGrid.sanitized(),
        homeStyle = homeStyle.sanitized(),
        dockStyle = dockStyle.sanitized(),
        folderStyle = folderStyle.sanitized(),
        folders = folders.sanitized(),
        glassTint = glassTint.coerceIn(0f, MAX_GLASS_TINT),
        glassEdgeStrength = if (glassEdgeStrength.isNaN()) 1.0f else glassEdgeStrength.coerceIn(0.0f, 2.0f),
        vitroBlur = if (vitroBlur.isNaN()) 0.35f else vitroBlur.coerceIn(0.0f, 1.0f),
        vitroBgBlur = if (vitroBgBlur.isNaN()) 0.6f else vitroBgBlur.coerceIn(0.0f, 1.0f),
        vitroBgDim = if (vitroBgDim.isNaN()) 0.35f else vitroBgDim.coerceIn(0.0f, 0.85f),
        vitroBrightness = if (vitroBrightness.isNaN()) 0.10f else vitroBrightness.coerceIn(0.0f, 0.6f),
        vitroRefraction = if (vitroRefraction.isNaN()) 0.55f else vitroRefraction.coerceIn(0.0f, 1.0f),
        vitroHighlight = if (vitroHighlight.isNaN()) 1.0f else vitroHighlight.coerceIn(0.0f, 2.0f),
        vitroSaturation = if (vitroSaturation.isNaN()) 1.5f else vitroSaturation.coerceIn(1.0f, 2.0f),
        glassRefraction = if (glassRefraction.isNaN()) DEFAULT_GLASS_REFRACTION else glassRefraction.coerceIn(0f, 1f),
        glassBlurStrength = if (glassBlurStrength.isNaN()) DEFAULT_GLASS_BLUR_STRENGTH else glassBlurStrength.coerceIn(0f, 1f),
        homeBlurRadius = homeBlurRadius.coerceIn(MIN_HOME_BLUR, MAX_HOME_BLUR),
        menuDim = menuDim.coerceIn(0f, MAX_MENU_DIM),
        iconScale = iconScale.coerceIn(MIN_ICON_SCALE, MAX_ICON_SCALE),
        iconCorner = iconCorner.coerceIn(0f, MAX_ICON_CORNER),
        iconTintColor = iconTintColor or OPAQUE,
        packHue = if (packHue.isNaN()) 0f else packHue.coerceIn(-180f, 180f),
        packSaturation = if (packSaturation.isNaN()) 1f else packSaturation.coerceIn(0f, 2f),
        packBrightness = if (packBrightness.isNaN()) 0f else packBrightness.coerceIn(-0.5f, 0.5f),
        packTintColor = packTintColor or OPAQUE,
        packTintAmount = if (packTintAmount.isNaN()) 0f else packTintAmount.coerceIn(0f, 1f),
        iconTintSaturation = if (iconTintSaturation.isNaN()) DEFAULT_TINT_SATURATION else iconTintSaturation.coerceIn(0f, 1f),
        dockSlots = dockSlots.coerceIn(DOCK_CAPACITY_OPTIONS.first(), DOCK_CAPACITY_OPTIONS.last()),
        homeBehavior = homeBehavior.sanitized(),
        wallpaperDim = if (wallpaperDim.isNaN()) 0f else wallpaperDim.coerceIn(0f, MAX_WALLPAPER_DIM),
        settingsTextScale = if (settingsTextScale.isNaN()) 1f else settingsTextScale.coerceIn(MIN_SETTINGS_TEXT, MAX_SETTINGS_TEXT),
        settingsDim = if (settingsDim.isNaN()) DEFAULT_SETTINGS_DIM else settingsDim.coerceIn(MIN_SETTINGS_DIM, MAX_SETTINGS_DIM),
    )

    companion object {
        const val OPEN_STYLE_MAX = 1
        /** Default of both spring sliders; it plays like 0 % of the app animation speed (see UnlockMotion.springFactor). */
        const val DEFAULT_SPRING_PERCENT = 20
        const val CLOSE_STYLE_MAX = 2
        const val MIN_TEXT_SCALE = 0.7f
        const val MAX_TEXT_SCALE = 1.3f
        const val MIN_LABEL_SPACING = 0f
        const val MAX_LABEL_SPACING = 24f

        const val DEFAULT_GLASS_TINT = 0.12f
        const val MAX_GLASS_TINT = 0.5f
        val DEFAULT_GLASS_MODE: GlassMode = GlassMode.Liquid
        const val DEFAULT_GLASS_REFRACTION: Float = 0.8f
        const val DEFAULT_GLASS_BLUR_STRENGTH: Float = 0.65f
        const val DEFAULT_HOME_BLUR = 20f
        const val MIN_HOME_BLUR = 4f
        const val MAX_HOME_BLUR = 40f
        const val DEFAULT_MENU_DIM = 0.45f
        const val MAX_MENU_DIM = 0.85f
        const val MIN_ICON_SCALE = 0.75f
        const val MAX_ICON_SCALE = 3f
        const val DEFAULT_ICON_CORNER = 0.225f
        const val MAX_ICON_CORNER = 0.5f
        const val DEFAULT_TINT_SATURATION = 0.7f
        const val MAX_WALLPAPER_DIM = 0.7f
        const val MIN_SETTINGS_TEXT = 1f
        const val MAX_SETTINGS_TEXT = 1.4f
        const val DEFAULT_SETTINGS_DIM = 0.35f
        const val MIN_SETTINGS_DIM = 0.05f
        const val MAX_SETTINGS_DIM = 0.85f
        private const val OPAQUE = 0xFF000000.toInt()

        /** Vertical margin above and below the page pill. */
        val PILL_MARGIN: Dp = 10.dp
    }
}
