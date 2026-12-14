package com.hoisly.launcher.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntSize

/**
 * LIVE OPEN ("instant" open). The app is started the moment the icon is tapped and loads WHILE the Hoisly animation
 * plays. The animation is drawn by a separate overlay window of the accessibility service ([com.hoisly.launcher.controlcenter.ShadeService])
 * that sits above the app window, so the app can never cover it:
 *
 *   overlay = picture of Home (taken at the tap, tapped icon hidden)  +  the normal Hoisly open card with the app's last picture.
 *
 * When the card has filled the screen the overlay fades away and the already running app is simply there.
 * Without the accessibility service (or if the screen picture fails) the launcher uses the old path.
 */
object LaunchFx {
    /**
     * Switch for the live open (now ON: the app loads together with the Hoisly animation, no waiting for it to finish). `false` = the old "animation first, app after" path: Home's own surface starts moving
     * in the very frame of the tap (no screenshot, no overlay window to build first), also for rapid repeated taps.
     * The live open needed ~0.3-0.5 s of preparation before the first moving frame, which felt like a freeze.
     */
    @Volatile var enabled: Boolean = true

    class Model(
        val style: Int,
        val bounds: Rect,
        val icon: ImageBitmap?,
        val color: Color,
        val snapshot: ImageBitmap?,
        val homeShot: ImageBitmap,
    )

    var model by mutableStateOf<Model?>(null)
    var fade by mutableStateOf(1f)
    val progress = Animatable(0f)

    /** Set by the overlay after it drew its first frame; the app is started only after that. */
    @Volatile var drawn: Boolean = false

    suspend fun play(m: Model, durationMs: Int, easing: Easing) {
        drawn = false
        fade = 1f
        progress.snapTo(0f)
        model = m
        progress.animateTo(1f, tween(durationMs, easing = easing))
    }

    suspend fun fadeOut(ms: Int) {
        val a = Animatable(1f)
        a.animateTo(0f, tween(ms)) { fade = value }
        fade = 0f
    }

    fun clear() {
        model = null
        fade = 1f
        drawn = false
    }
}

/** Content of the overlay window: Home's picture and the opening card on top of it. Draw only, no touches. */
@Composable
fun LaunchFxLayer() {
    val m = LaunchFx.model ?: return
    Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = LaunchFx.fade }) {
        drawImage(m.homeShot, dstSize = IntSize(size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1)))
        // The overlay window covers the whole display, like Home's window, so icon bounds need no offset.
        drawAppOpen(m.style, m.bounds, m.icon, m.color, LaunchFx.progress.value, Offset.Zero, m.snapshot)
        LaunchFx.drawn = true
    }
}
