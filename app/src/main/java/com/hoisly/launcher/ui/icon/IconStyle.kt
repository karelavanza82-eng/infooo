package com.hoisly.launcher.ui.icon

import com.hoisly.launcher.settings.SettingsState
import kotlin.math.abs
import kotlin.math.roundToInt

/** How app icons look, like the iOS 18 "Customize" sheet. Stored by [name]. */
enum class IconAppearance {
    /** The apps' own colors. */
    Default,
    /** Dark backdrop, bright foreground. */
    Dark,
    /** Monochrome glyphs in one tint color on a dark backdrop. */
    Tinted,
    /** [Default] in the light system theme, [Dark] in the dark one. */
    Auto,
    /** Kotak ikon terang. */
    Light,
    /** Kaca bening: kotak tembus, logo putih. */
    Clear;

    /** The appearance actually drawn: resolves [Auto] against the system night mode. */
    fun effective(nightMode: Boolean): IconAppearance = when (this) {
        Auto -> if (nightMode) Dark else Default
        else -> this
    }

    companion object {
        /** Unknown or missing values fall back to [Default]. */
        fun fromStored(name: String?): IconAppearance = entries.firstOrNull { it.name == name } ?.takeUnless { it == Light } ?: Default
    }
}

/** A concrete look baked into an icon bitmap ([IconAppearance] with Auto and the tint color resolved). */
sealed interface IconStyle {
    /** Part of the icon cache key. */
    val key: String

    data object Plain : IconStyle {
        override val key: String = "p"
    }

    data object Dark : IconStyle {
        override val key: String = "d"
    }

    /** [color] is opaque ARGB. */
    data class Tinted(val color: Int) : IconStyle {
        override val key: String = "t" + Integer.toHexString(color)
    }
}

/** Everything that is baked into icon bitmaps; a new value means new bitmaps. */
data class IconSpec(
    /** The general icon size (Settings › Icons); smaller icons get a thinner edge relative to it. */
    val sizePx: Int,
    val corner: Float,
    val style: IconStyle,
    /** Whether [style] also applies to custom icons picked by the user (otherwise they stay [IconStyle.Plain]). */
    val styleCustomIcons: Boolean,
    /** The glass edge highlight along the icon outline. */
    val edge: Boolean,
    /** Colour adjustment of icon-pack (APK) icons; part of the cache key. */
    val packColor: PackColor = PackColor.None,
    /** Warna kotak ikon (logo tetap); null = warna asli. */
    val tileColor: Int? = null,
    /** Terang logo mode Tinted; 40 = asli. */
    val glyphLight: Int = 40,
    /** Kekuatan garis tepi Tinted 0..100 (putih atas-bawah, hitam kiri-kanan). */
    val edgeWhite: Int = 0,
    val edgeBlack: Int = 0,
) {
    /** Style of one icon: custom icons may opt out of Dark and Tinted. */
    fun styleFor(custom: Boolean): IconStyle = if (custom && !styleCustomIcons) IconStyle.Plain else style

    /** Cache keys made for this spec end with one of these. */
    fun keySuffixes(): Set<String> = setOf(suffix(style), suffix(IconStyle.Plain))

    internal fun suffix(style: IconStyle): String = "#$sizePx#$corner#${if (edge) "e" else ""}${style.key}${packColor.key}${tileColor?.let { "k" + Integer.toHexString(it) }.orEmpty()}${if (glyphLight != 40) "g$glyphLight" else ""}w${edgeWhite}b$edgeBlack"
}

/**
 * Cache key of one icon bitmap of [sizePx]. [version] changes when the app is updated,
 * [customStamp] when the user picks another custom icon, so neither can show a stale bitmap.
 */
fun iconCacheKey(appKey: String, version: Int, customStamp: Long?, sizePx: Int, spec: IconSpec): String {
    val custom = if (customStamp != null) "@$customStamp" else ""
    return "$appKey~$version$custom/$sizePx${spec.suffix(spec.styleFor(customStamp != null))}"
}

/**
 * Glass colour of auto icon-pack mode, taken from the wallpaper's REAL colour: a black wallpaper gives black glass,
 * a grey one grey glass; only a clearly coloured, bright wallpaper gives a coloured tint. (Forcing full brightness,
 * as [tintColor] does for Tinted icons, turned a black wallpaper's faint hue into bright green.)
 */
internal fun autoPackTint(wallpaper: Int): Int {
    val hsv = rgbToHsv(wallpaper)
    val v = hsv[2]
    // Colourfulness fades in with brightness: dark or grey wallpapers stay neutral.
    val vis = ((v - 0.12f) / 0.30f).coerceIn(0f, 1f)
    val s = if (hsv[1] < 0.12f) 0f else (hsv[1] * 0.75f * vis).coerceIn(0f, 0.6f)
    return hsvToRgb(hsv[0], s, v.coerceIn(0.06f, 1f))
}

/** Soft, frosted look of auto icon-pack colour. */
private const val AUTO_PACK_AMOUNT = 0.85f

/** What the launcher knows about the wallpaper: [color] is `null` when it has none (e.g. some live wallpapers). */
data class WallpaperTint(val color: Int?)

/**
 * Resolves the settings into the bitmap spec. Returns `null` while the wallpaper color is
 * still loading ([wallpaper] is `null`) and the icons depend on it, so nothing is rendered twice.
 */
fun SettingsState.iconSpec(baseSizePx: Int, nightMode: Boolean, wallpaper: WallpaperTint?): IconSpec? {
    // Icon pack (APK) in auto mode: frosted glass in the wallpaper colour, followed live.
    val autoPack = packAuto && iconPackPackage != null &&
        com.hoisly.launcher.ui.icon.IosIconPack.Variant.fromId(iconPackPackage) == null
    val style = when (iconAppearance.effective(nightMode)) {
        IconAppearance.Dark -> IconStyle.Dark
        IconAppearance.Tinted -> {
            val base = if (iconTintFromWallpaper) {
                (wallpaper ?: return null).color ?: DEFAULT_ICON_TINT
            } else {
                iconTintColor
            }
            val own = FloatArray(3).also { android.graphics.Color.colorToHSV(base, it) }[1]
            val exact = !iconTintFromWallpaper && kotlin.math.abs(own - iconTintSaturation) < 0.01f
            IconStyle.Tinted(if (exact) base or (0xFF shl 24) else tintColor(base, iconTintSaturation))
        }
        else -> IconStyle.Plain
    }
    // A manually selected Tinted appearance must recolour every third-party APK icon-pack
    // drawable too (including icons supplied by the pack and fallback app icons). The loader
    // applies this duotone after resolving the source drawable, so no app is skipped.
    val externalPack = iconPackPackage != null && IosIconPack.Variant.fromId(iconPackPackage) == null
    // Icon colouring was removed: icon packs are always shown with their own colours.
    val packColor = PackColor.None
    // External icon-pack assets are colour-adjusted once, after source resolution in IconLoader.
    // Keep their base render plain here to avoid double tinting; this includes pack artwork,
    // missing-pack fallbacks and user-selected custom icon images.
    val bitmapStyle = if (externalPack && iconAppearance.effective(nightMode) == IconAppearance.Tinted) IconStyle.Plain else style
    val tileColor = when (iconAppearance.effective(nightMode)) {
        IconAppearance.Light -> LIGHT_TILE_COLOR
        IconAppearance.Dark -> DARK_TILE_COLOR
        IconAppearance.Tinted -> (style as? IconStyle.Tinted)?.color?.let { shadeColor(it, tintTileShade) }
        IconAppearance.Clear -> CLEAR_TILE_COLOR
        else -> null
    }
    return IconSpec((baseSizePx * iconScale).roundToInt(), iconCorner, bitmapStyle, tintCustomIcons, iconEdge && tileColor != CLEAR_TILE_COLOR, packColor, tileColor,
        if (iconAppearance.effective(nightMode) == IconAppearance.Tinted) tintGlyphLight else 40,
        if (iconAppearance.effective(nightMode) == IconAppearance.Tinted) tintEdgeWhite else 0,
        if (iconAppearance.effective(nightMode) == IconAppearance.Tinted) tintEdgeBlack else 0)
}

// region Tint color

/** Colors offered for the tint; the first one is the default. Stored as plain ARGB values. */
val ICON_TINT_PALETTE: List<Int> = listOf(
    0xFFFFC94D.toInt(), // amber
    0xFFFF8A3D.toInt(), // orange
    0xFFFF5A5F.toInt(), // red
    0xFFFF6FB5.toInt(), // pink
    0xFFB07CFF.toInt(), // purple
    0xFF4C9BFF.toInt(), // blue
    0xFF3FD0C9.toInt(), // teal
    0xFF5ED37A.toInt(), // green
)

/** Tint used when the user's choice is unavailable (no wallpaper colors). */
val DEFAULT_ICON_TINT: Int = ICON_TINT_PALETTE.first()

/** Below this saturation a base color has no meaningful hue: the tint becomes neutral white. */
private const val ACHROMATIC = 0.08f

/** Glyphs are drawn on a near-black backdrop, so the tint keeps at least this luminance. */
internal const val MIN_TINT_LUMA = 0.45f

/**
 * Final tint: preserve the selected hue and value from [base], while applying the requested saturation.
 * This allows genuinely deep navy/near-black shades instead of lifting every tint into pastel colours.
 */
fun tintColor(base: Int, saturation: Float): Int {
    val hsv = rgbToHsv(base)
    val s = if (hsv[1] < ACHROMATIC) 0f else saturation.coerceIn(0f, 1f)
    return hsvToRgb(hsv[0], s, hsv[2].coerceIn(0.08f, 1f))
}

/** Hue in degrees 0..360, saturation and value 0..1. */
fun rgbToHsv(color: Int): FloatArray {
    val r = red(color) / 255f
    val g = green(color) / 255f
    val b = blue(color) / 255f
    val max = maxOf(r, g, b)
    val delta = max - minOf(r, g, b)
    val hue = when {
        delta == 0f -> 0f
        max == r -> 60f * (((g - b) / delta).mod(6f))
        max == g -> 60f * ((b - r) / delta + 2f)
        else -> 60f * ((r - g) / delta + 4f)
    }
    return floatArrayOf(hue, if (max == 0f) 0f else delta / max, max)
}

/** Opaque ARGB from hue 0..360, saturation and value 0..1. */
fun hsvToRgb(hue: Float, saturation: Float, value: Float): Int {
    val c = value * saturation
    val h = (hue.mod(360f)) / 60f
    val x = c * (1f - abs(h.mod(2f) - 1f))
    val (r, g, b) = when (h.toInt()) {
        0 -> Triple(c, x, 0f)
        1 -> Triple(x, c, 0f)
        2 -> Triple(0f, c, x)
        3 -> Triple(0f, x, c)
        4 -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    val m = value - c
    return argb(255, ((r + m) * 255).roundToInt(), ((g + m) * 255).roundToInt(), ((b + m) * 255).roundToInt())
}

// endregion

// region Color math (plain Kotlin, so it runs in JVM tests)

internal const val WHITE: Int = -1

internal fun alpha(c: Int): Int = c ushr 24
internal fun red(c: Int): Int = (c shr 16) and 0xFF
internal fun green(c: Int): Int = (c shr 8) and 0xFF
internal fun blue(c: Int): Int = c and 0xFF

internal fun argb(a: Int, r: Int, g: Int, b: Int): Int =
    (a.coerceIn(0, 255) shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)

/** Perceived brightness 0..1 (Rec. 709 weights on sRGB values; good enough for icons). */
internal fun luma(c: Int): Float = (0.2126f * red(c) + 0.7152f * green(c) + 0.0722f * blue(c)) / 255f

/** Linear blend of the RGB channels, keeping the alpha of [from]. */
internal fun mix(from: Int, to: Int, t: Float): Int {
    val k = t.coerceIn(0f, 1f)
    fun ch(a: Int, b: Int) = (a + (b - a) * k).roundToInt()
    return argb(alpha(from), ch(red(from), red(to)), ch(green(from), green(to)), ch(blue(from), blue(to)))
}

// endregion
