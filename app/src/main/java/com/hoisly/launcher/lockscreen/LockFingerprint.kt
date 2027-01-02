package com.hoisly.launcher.lockscreen

import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.R
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Lama tahan sebelum terbuka. */
private const val HOLD_MS = 220L

/** Logo sidik jari (gimik, bukan pembaca biometrik): tahan sebentar untuk membuka. */
@Composable
internal fun LockFingerprint(enabled: Boolean, onTouch: () -> Unit, modifier: Modifier = Modifier) {
    val open by rememberUpdatedState(onTouch)
    var held by remember { mutableStateOf(false) }
    Box(
        modifier.size(64.dp).pointerInput(enabled) {
            if (!enabled) return@pointerInput
            coroutineScope {
                val scope = this
                detectTapGestures(
                    onPress = {
                        held = true
                        val timer = scope.launch { delay(HOLD_MS); open() }
                        try {
                            tryAwaitRelease()
                        } finally {
                            timer.cancel()
                            held = false
                        }
                    },
                )
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painterResource(R.drawable.hoisly_fingerprint), "Sidik jari",
            Modifier.size(52.dp).graphicsLayer { scaleX = if (held) 0.9f else 1f; scaleY = scaleX },
            colorFilter = ColorFilter.tint(com.hoisly.launcher.ui.icon.LockInk.color),
        )
    }
}

/** Sakelar sidik jari (gimik). Aktif: notifikasi disembunyikan sampai digeser ke atas. */
internal object FingerprintPref {
    fun isOn(context: android.content.Context) =
        context.getSharedPreferences("hoisly_fingerprint", android.content.Context.MODE_PRIVATE).getBoolean("on", true)

    fun set(context: android.content.Context, on: Boolean) {
        context.getSharedPreferences("hoisly_fingerprint", android.content.Context.MODE_PRIVATE).edit().putBoolean("on", on).apply()
    }
}
