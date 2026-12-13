package com.hoisly.launcher.ui.widgets

import android.app.WallpaperManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/**
 * Main colour of the user's current wallpaper (a red wallpaper gives red). Needs no storage permission:
 * it comes from WallpaperManager's colour extraction and updates by itself when the wallpaper changes.
 */
@Composable
fun rememberWallpaperTint(): Color {
    val context = LocalContext.current
    var tint by remember { mutableStateOf(readWallpaperTint(context)) }
    DisposableEffect(context) {
        val manager = WallpaperManager.getInstance(context)
        val listener = WallpaperManager.OnColorsChangedListener { _, _ -> tint = readWallpaperTint(context) }
        runCatching { manager.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper())) }
        onDispose { runCatching { manager.removeOnColorsChangedListener(listener) } }
    }
    return tint
}

internal fun readWallpaperTint(context: Context): Color = runCatching {
    val colors = WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
    colors?.primaryColor?.toArgb()?.let { Color(it) }
}.getOrNull() ?: Color(0xFF3A3A44)
