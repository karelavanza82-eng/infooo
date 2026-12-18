package com.hoisly.launcher.lockscreen

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch

/** Atur gerak wallpaper di sini: makin besar START makin terasa, DURATION dalam milidetik. */
private const val WAKE_ZOOM_START = 1.3f
private const val WAKE_ZOOM_DURATION_MS = 1600

/** Jeda supaya gerak baru mulai setelah panel layar benar-benar terang. */
private const val WAKE_ZOOM_DELAY_MS = 250

/** Wallpaper foto mulai sedikit diperbesar lalu "mundur" halus setiap layar dinyalakan. */
@Composable
internal fun rememberWakeZoom(): Animatable<Float, AnimationVector1D> {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val zoom = remember { Animatable(WAKE_ZOOM_START) }
    DisposableEffect(Unit) {
        fun play() {
            scope.launch {
                zoom.snapTo(WAKE_ZOOM_START)
                zoom.animateTo(1f, tween(WAKE_ZOOM_DURATION_MS, delayMillis = WAKE_ZOOM_DELAY_MS, easing = CubicBezierEasing(0.33f, 0f, 0.2f, 1f)))
            }
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                if (intent.action == Intent.ACTION_SCREEN_ON) play()
                else scope.launch { zoom.snapTo(WAKE_ZOOM_START) }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        val registered = runCatching { ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED) }.isSuccess
        if (context.getSystemService(PowerManager::class.java)?.isInteractive == true) play()
        onDispose { if (registered) runCatching { context.unregisterReceiver(receiver) } }
    }
    return zoom
}
