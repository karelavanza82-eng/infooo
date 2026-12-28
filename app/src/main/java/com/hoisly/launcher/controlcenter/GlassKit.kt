package com.hoisly.launcher.controlcenter

import com.hoisly.launcher.ui.shape.IosShape
import android.content.Context
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.settings.LauncherSettings
import com.hoisly.launcher.ui.glass.GlassProfile
import com.hoisly.launcher.ui.glass.GlassSource
import com.hoisly.launcher.ui.glass.LocalGlassSource
import com.hoisly.launcher.ui.glass.LocalGlassStyle
import com.hoisly.launcher.ui.glass.WallpaperBlur
import com.hoisly.launcher.ui.glass.glassStyle
import androidx.compose.runtime.collectAsState

/**
 * Shared pieces for the Control Center screens (setup, tile editor, add shortcut): a transparent
 * window that shows the user's wallpaper, liquid-glass surfaces drawn from the same blurred
 * wallpaper as the shade, and a liquid-glass On/Off switch.
 */

/** White-on-glass palette: no dynamic colours, so every screen reads the same on any wallpaper. */
fun glassPalette(): ShadePalette = ShadePalette(
    dark = true,
    active = Color(0xF2FFFFFF),
    onActive = Color.White,
    inactive = Color(0x2EFFFFFF),
    onInactive = Color.White,
    card = Color(0x26FFFFFF),
    chip = Color(0x33FFFFFF),
    sliderTrack = Color(0x33FFFFFF),
    text = Color.White,
    textSecondary = Color(0xD9FFFFFF),
    handle = Color(0x66FFFFFF),
    clearAll = Color(0x33FFFFFF),
    scrimTop = Color.Transparent,
    scrimBottom = Color.Transparent,
    danger = Color(0xFFFF6B6B),
    onDanger = Color.White,
)

/** The blurred wallpaper the glass samples; null (flat tint) if it can't be read. */
@Composable
fun rememberGlassSource(): GlassSource? {
    val ctx = LocalContext.current
    val wallpaperVersion = com.hoisly.launcher.ui.glass.rememberWallpaperVersion()
    val source by produceState<GlassSource?>(initialValue = null, ctx, wallpaperVersion) {
        value = try {
            WallpaperBlur.load(ctx, WallpaperBlur.loadPreview(ctx))
        } catch (_: Throwable) {
            null
        }
    }
    return source
}

/** Root of a Control Center screen: solid black like iOS Settings. */
@Composable
fun GlassScreen(content: @Composable () -> Unit) {
    // Same glass look as the launcher: Liquid / Frosted, edge, refraction and blur on/off all follow the settings.
    val settings by LauncherSettings.get(LocalContext.current).state.collectAsState()
    // HOISLY-GLASS-EVERYWHERE: the editor screens now sample the blurred wallpaper (Hiosly liquid glass) instead of a solid
    // black page with flat cards: the blurred wallpaper is also the backdrop, under a dark veil so white text stays readable.
    val source = rememberGlassSource()
    CompositionLocalProvider(
        LocalPalette provides glassPalette(),
        LocalGlassSource provides source,
        LocalGlassStyle provides settings.glassStyle(),
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            val bmp = source?.image
            if (bmp != null) {
                androidx.compose.foundation.Image(
                    bitmap = bmp, contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                )
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.38f)))
            }
            content()
        }
    }
}

fun Modifier.glassCard(radius: Dp = 28.dp, fill: Color = G.fill): Modifier =
    this.glass(IosShape(radius), fill, GlassProfile.Panel)

fun Modifier.glassPill(fill: Color = G.fill): Modifier =
    this.glass(IosShape(50), fill, GlassProfile.Button)

/** A glass circle with the tile's icon, no click handling (so a parent can drag it). */
@Composable
fun GlassCircle(tile: TileUi, size: Dp, modifier: Modifier = Modifier) {
    val on = tile.active && !tile.stateless
    Box(
        modifier.size(size).glass(CircleShape, G.fill, GlassProfile.Tile),
        contentAlignment = Alignment.Center,
    ) {
        val bmp = tile.bitmap
        if (bmp != null) {
            Image(bmp, null, modifier = Modifier.size(size * 0.55f).clip(CircleShape))
        } else {
            Icon(tileIcon(tile), null, tint = if (on) connAccent(tile.id) else Color.White, modifier = Modifier.size(size * 0.46f))
        }
    }
}

/** Shorthand for activities that need the app's own context. */
internal fun Context.appContext(): Context = applicationContext
