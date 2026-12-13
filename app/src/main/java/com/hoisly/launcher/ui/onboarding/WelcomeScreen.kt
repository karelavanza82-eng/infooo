package com.hoisly.launcher.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.R

/**
 * "Welcome to Hoisly Launcher", the last screen (like "Welcome to iPhone"). The factory wallpaper is already
 * behind it, so the Home Screen the user is about to get is the picture they see. The logo pops in with a
 * bounce, then the title and Get Started rise after it. [onContinue] ends the setup.
 */
@Composable
internal fun WelcomeScreen(onContinue: () -> Unit) {
    // One-shot spring; nothing keeps running once it settles.
    val pop = remember { Animatable(0f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = 0.46f, stiffness = 140f, visibilityThreshold = 0.002f)) }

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
                scaleX = 0.4f + 0.6f * p
                scaleY = 0.4f + 0.6f * p
            },
            size = OnboardingStyle.LogoSize + 16.dp,
        )
        Spacer(Modifier.height(32.dp))
        StepTitle(
            // The app name never breaks across lines.
            stringResource(R.string.onboarding_welcome_title, stringResource(R.string.app_name).replace(' ', '\u00A0')),
            size = OnboardingStyle.WelcomeTitleSize,
            modifier = Modifier
                .reveal(2)
                .fillMaxWidth()
                .padding(horizontal = OnboardingStyle.SideMargin),
        )
        Spacer(Modifier.weight(1.4f))
        BottomButtons(stringResource(R.string.onboarding_get_started), onContinue, modifier = Modifier.reveal(4))
    }
}
