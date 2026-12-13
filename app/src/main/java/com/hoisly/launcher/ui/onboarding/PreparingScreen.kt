package com.hoisly.launcher.ui.onboarding

import android.os.SystemClock
import android.util.Log
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.R
import com.hoisly.launcher.ui.settings.SettingsStyle
import kotlinx.coroutines.delay

/** The screen is shown at least this long, so "Setting Up" can be read even when the work is instant. */
private const val MIN_SHOWN_MS = 1800L
private const val TAG = "OnboardingPreparing"

/**
 * "Setting Up", the screen an iPhone shows while it gets ready: here it really installs the factory Home
 * Screen (wallpaper, settings, layout) by running [work], then calls [onDone] once. A failure is logged and
 * the setup moves on; the launcher still works with its normal first-launch layout.
 */
@Composable
internal fun PreparingScreen(work: suspend () -> Unit, onDone: () -> Unit) {
    val finish = rememberUpdatedState(onDone)
    val job = rememberUpdatedState(work)
    val pop = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        val started = SystemClock.uptimeMillis()
        runCatching { pop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 150f, visibilityThreshold = 0.002f)) }
        runCatching { job.value() }.onFailure { Log.w(TAG, "Factory setup failed", it) }
        val left = MIN_SHOWN_MS - (SystemClock.uptimeMillis() - started)
        if (left > 0) delay(left)
        finish.value()
    }
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        AppLogo(
            Modifier.graphicsLayer {
                val p = pop.value
                alpha = (p * 2f).coerceIn(0f, 1f)
                scaleX = 0.5f + 0.5f * p
                scaleY = 0.5f + 0.5f * p
            },
        )
        Spacer(Modifier.height(30.dp))
        StepTitle(
            stringResource(R.string.onboarding_preparing_title),
            modifier = Modifier
                .reveal(1)
                .fillMaxWidth()
                .padding(horizontal = OnboardingStyle.SideMargin),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(R.string.onboarding_preparing_body),
            color = SettingsStyle.SecondaryText,
            fontSize = OnboardingStyle.BodySize,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .reveal(2)
                .fillMaxWidth()
                .padding(horizontal = OnboardingStyle.SideMargin),
        )
        Spacer(Modifier.height(36.dp))
        CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp, modifier = Modifier.size(34.dp).reveal(3))
        Spacer(Modifier.weight(1.4f))
    }
}
