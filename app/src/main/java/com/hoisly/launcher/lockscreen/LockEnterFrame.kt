package com.hoisly.launcher.lockscreen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.hypot

private const val ENTER_MS = 520

/** Sisi lockscreen dari [LockEnter]. Wallpaper, jam, dan depth tidak diubah bentuknya. */
@Composable
internal fun LockEnterFrame(request: Int, leaving: Boolean, onRelock: () -> Unit, content: @Composable () -> Unit) {
    val progress = remember { Animatable(if (request == 0) 1f else 0f) }
    val relock by rememberUpdatedState(onRelock)
    LaunchedEffect(request, leaving) {
        if (leaving) {
            progress.snapTo(1f)
            LockEnter.enter = 1f
            LockEnter.out = 0f
        } else if (request != 0) {
            progress.snapTo(0f)
            LockEnter.enter = 0f
            // Tunggu isi lockscreen tergambar dulu supaya awal animasi tidak meloncat.
            withFrameNanos { }
            progress.animateTo(1f, tween(ENTER_MS, easing = LinearEasing)) {
                LockEnter.enter = value
                LockEnter.out = value
            }
            // Home sudah tertutup penuh: kembalikan ikon ke tempatnya.
            LockEnter.out = 0f
        }
    }
    DisposableEffect(Unit) { onDispose { LockEnter.enter = 1f; LockEnter.out = 0f } }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    alpha = LockEnter.lockAlpha(progress.value)
                    // Layer terpisah hanya selama animasi, supaya masker pojok bisa diterapkan.
                    compositingStrategy = if (progress.value < 1f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                }
                .drawWithContent {
                    drawContent()
                    if (progress.value < 1f) revealFromTopRight(progress.value)
                },
        ) { content() }
        // Selama animasi buka, ketuk 2x langsung mengunci lagi.
        if (leaving) Box(
            Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures(onDoubleTap = { relock() }) },
        )
    }
}

/** Lockscreen mekar dari pojok kanan atas dengan tepi lembut. Di akhir menutup seluruh layar. */
private fun DrawScope.revealFromTopRight(p: Float) {
    val t = 1f - p.coerceIn(0f, 1f)
    // Titik terjauh = pojok kiri bawah; 0.65 = bagian lingkaran yang penuh.
    val radius = (hypot(size.width, size.height) / 0.65f * (1f - t * t)).coerceAtLeast(1f)
    drawRect(
        Brush.radialGradient(0f to Color.Black, 0.65f to Color.Black, 1f to Color.Transparent, center = Offset(size.width, 0f), radius = radius),
        blendMode = BlendMode.DstIn,
    )
}
