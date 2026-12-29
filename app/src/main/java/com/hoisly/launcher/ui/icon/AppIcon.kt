package com.hoisly.launcher.ui.icon

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import com.hoisly.launcher.R
import com.hoisly.launcher.settings.BadgeStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import com.hoisly.launcher.data.AppInfo
import com.hoisly.launcher.settings.LocalSettingsState
import com.hoisly.launcher.ui.glass.GlassMode
import com.hoisly.launcher.ui.glass.GlassProfile
import com.hoisly.launcher.ui.glass.LocalGlassStyle
import com.hoisly.launcher.ui.glass.glass
import com.hoisly.launcher.ui.shape.IconShape
import com.hoisly.launcher.ui.theme.Tokens
import kotlin.math.roundToInt

val LocalIconLoader = staticCompositionLocalOf<IconLoader> { error("IconLoader not provided") }

/**
 * Just the icon image (the bitmap is already cut to a squircle and styled by [IconLoader]).
 * Loads asynchronously, rendered at the size it is drawn. [dimmed] darkens it the way iOS
 * does while the icon is pressed.
 *
 * @param renderSize size of the bitmap when [size] changes every frame (a slider preview):
 *   the saved size, so dragging doesn't render a bitmap per frame.
 * @param badge whether the app's notification badge is drawn (see [LocalBadges]); the count is
 *   also read out with the name.
 */
@Composable
fun AppIconImage(
    app: AppInfo,
    modifier: Modifier = Modifier,
    size: Dp = LocalSettingsState.current.iconSize,
    dimmed: Boolean = false,
    renderSize: Dp = size,
    badge: IconBadge = IconBadge.None,
    /** Tall / wide / big glass icon: one glass tile of this size, the glyph centred in it. */
    body: androidx.compose.ui.unit.DpSize? = null,
) {
    val loader = LocalIconLoader.current
    val sizePx = with(LocalDensity.current) { renderSize.roundToPx() }.coerceAtLeast(1)
    // Changes with a custom icon, an app update, the size, shape or appearance, which
    // triggers a reload. Reading it subscribes this scope only, not its parents.
    val cacheKey = loader.cacheKey(app, sizePx)
    val slot = remember(app.key) {
        val cached = loader.cached(app, sizePx)
        IconSlot(if (cached != null) cacheKey else null, cached)
    }
    // An icon already in the cache starts no effect: rows scrolling in stay cheap to compose.
    if (cacheKey != null && cacheKey != slot.key) {
        LaunchedEffect(cacheKey) {
            // The previous bitmap stays visible until the new one is ready: no blink on a restyle.
            slot.bitmap = loader.cached(app, sizePx) ?: loader.load(app, sizePx) ?: return@LaunchedEffect
            slot.key = cacheKey
        }
    }
    val badges = LocalBadges.current.takeIf { badge != IconBadge.None }
    val count = if (badges != null && badge == IconBadge.Shown) badgeCount(badges, app.badgeKey) else 0
    val label = if (count > 0) pluralStringResource(R.plurals.icon_badge_description, count.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(), app.label, count) else app.label
    // The White Glass pack draws icons as a see-through tile with a single white glyph: the
    // glass shader of the home screen is drawn under the bitmap, so the wallpaper refracts through.
    val packVariant = loader.packVariant?.takeUnless { loader.tileColor != null || IosIconPack.staysColored(app.packageName) }
    val liquid = packVariant == IosIconPack.Variant.White
    // Hoisly 2: frosted (blurred) tile tinted with the wallpaper's colour, the glyph stays one white colour.
    val frosted = packVariant == IosIconPack.Variant.Frosted
    val frostTint = loader.wallpaperColor?.let { Color(it).copy(alpha = FROSTED_TILE_TINT) } ?: Color.White.copy(alpha = 0.22f)
    val glassStyle = LocalGlassStyle.current
    val clear = loader.tileColor == CLEAR_TILE_COLOR
    val iconCorner = LocalSettingsState.current.iconCorner
    // Icon tiles keep the refraction of the lens low: at full strength the rim bends busy wallpapers (trees,
    // patterns) into wavy streaks that look like a rendering glitch. A small value gives the clean, smooth
    // iOS glass tile with a thin bright rim.
    CompositionLocalProvider(
        LocalGlassStyle provides when {
            // Mode Clear: Liquid Glass Hoisly tanpa blur, tepi berkilap dan pembiasan kuat (seperti iOS).
            clear -> glassStyle.copy(mode = GlassMode.Liquid, blurStrength = 0f, tintAlpha = 0.05f, edge = true, jewel = true,
                edgeStrength = CLEAR_EDGE_STRENGTH, shadow = false, refraction = CLEAR_REFRACTION)
            liquid -> glassStyle.copy(mode = GlassMode.Liquid, refraction = minOf(glassStyle.refraction, ICON_TILE_REFRACTION))
            frosted -> glassStyle.copy(mode = GlassMode.Frosted, edge = true)
            else -> glassStyle
        },
    ) {
    Spacer(
        modifier
            .size(body ?: androidx.compose.ui.unit.DpSize(size, size))
            .semantics {
                contentDescription = label
                role = Role.Image
            }
            .then(
                when {
                    clear -> Modifier.glass(IconShape(iconCorner), profile = GlassProfile.Panel)
                    liquid -> Modifier.glass(IconShape(iconCorner), profile = GlassProfile.Tile)
                    frosted -> Modifier.glass(IconShape(iconCorner), tint = frostTint, profile = GlassProfile.Tile)
                    else -> Modifier
                },
            )
            .then(if (badges != null) Modifier.notificationBadge(count, badges.style == BadgeStyle.Dot, badges.palette) else Modifier)
            // The bitmap is read in the draw phase: loading it only redraws, never recomposes.
            .drawBehind {
                val image = slot.bitmap ?: return@drawBehind
                val side = minOf(this.size.width, this.size.height, size.toPx()).roundToInt()
                drawImage(
                    image = image,
                    dstOffset = androidx.compose.ui.unit.IntOffset(
                        ((this.size.width - side) / 2f).roundToInt(), ((this.size.height - side) / 2f).roundToInt(),
                    ),
                    dstSize = IntSize(side, side),
                    // SrcAtop keeps the squircle's transparent corners untouched.
                    colorFilter = if (dimmed) PressedDim else null,
                )
            },
    )
    }
}

/** Bitmap shown by [AppIconImage] and the cache key it was loaded for; the bitmap is snapshot state. */
private class IconSlot(var key: String?, bitmap: ImageBitmap?) {
    var bitmap: ImageBitmap? by mutableStateOf(bitmap)
}

/** Alpha of the wallpaper colour laid over the blurred wallpaper on a Hoisly 2 (Frosted) tile. */
private const val FROSTED_TILE_TINT = 0.42f

/** Upper limit of the lens refraction on White Glass icon tiles (0..1). */
private const val ICON_TILE_REFRACTION = 0.3f
private const val CLEAR_REFRACTION = 1f
/** Setelan "Sorot tepi" 25%. */
private const val CLEAR_EDGE_STRENGTH = 0.25f

private val PressedDim = ColorFilter.tint(Color.Black.copy(alpha = 0.3f), BlendMode.SrcAtop)

/** Name under an icon at [scale] × the label size, in sp, so the system font size applies too. */
@Composable
fun IconLabel(text: String, scale: Float = LocalSettingsState.current.labelScale, onWallpaper: Boolean = false) {
    val style = iconLabelStyle(scale)
    val dark = LabelColor.mode == LabelColor.BLACK || (onWallpaper && LabelColor.dark)
    Text(
        text = text,
        style = if (dark) style.copy(color = Color.Black, shadow = Shadow(Color.White.copy(alpha = 0.35f), Offset(0f, 1f), 4f)) else style,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

fun iconLabelStyle(scale: Float): TextStyle = TextStyle(
    color = Tokens.TextPrimary,
    fontFamily = com.hoisly.launcher.ui.theme.HoislyFonts.SfUi,
    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
    fontSize = Tokens.LabelSize * scale,
    textAlign = TextAlign.Center,
    shadow = Shadow(Color.Black.copy(alpha = 0.4f), Offset(0f, 1f), 4f),
)

/** Height of one line of [IconLabel] at [scale], measured with the current density and font scale. */
@Composable
fun rememberLabelLineHeight(scale: Float): Dp {
    val measurer = rememberTextMeasurer(cacheSize = 4)
    val density = LocalDensity.current
    return remember(scale, density) {
        with(density) { measurer.measure(LABEL_SAMPLE, iconLabelStyle(scale), maxLines = 1).size.height.toDp() }
    }
}

/** Ascenders and descenders, so the line is as tall as any name. */
private const val LABEL_SAMPLE = "Ág"
