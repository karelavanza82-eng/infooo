package com.hoisly.launcher.ui.glass

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * A number that goes up every time the user's wallpaper changes (also when it changed while this
 * screen was in the background). Use it as a key for anything built from the wallpaper (blurred
 * glass backdrop, brightness) so it is rebuilt instead of keeping the old wallpaper forever.
 */
@Composable
fun rememberWallpaperVersion(): Int {
    val context = LocalContext.current
    var version by remember { mutableIntStateOf(0) }
    var lastId by remember { mutableIntStateOf(WallpaperBlur.wallpaperId(context)) }

    DisposableEffect(context) {
        val manager = WallpaperManager.getInstance(context)
        val listener = WallpaperManager.OnColorsChangedListener { _: WallpaperColors?, _: Int ->
            lastId = WallpaperBlur.wallpaperId(context)
            version++
        }
        manager.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper()))
        onDispose { manager.removeOnColorsChangedListener(listener) }
    }
    LifecycleResumeEffect(context) {
        val id = WallpaperBlur.wallpaperId(context)
        if (id != lastId) {
            lastId = id
            version++
        }
        onPauseOrDispose { }
    }
    return version
}
