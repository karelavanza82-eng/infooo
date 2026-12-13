package com.hoisly.launcher.ui.onboarding

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.R
import com.hoisly.launcher.ui.settings.IconAppearanceRows
import com.hoisly.launcher.ui.settings.IconPreviewRow
import com.hoisly.launcher.ui.settings.SectionFooter
import com.hoisly.launcher.ui.settings.SettingsCard
import com.hoisly.launcher.ui.settings.SettingsViewModel
import com.hoisly.launcher.ui.settings.sampleApps

/** Apps in the live icon preview of the Appearance step. */
private const val PREVIEW_APPS = 4

/**
 * Asks for the home role. The flow moves on by itself once Hoisly is the home app (checked when
 * the activity resumes); after a refusal it stays here and can be skipped.
 */
@Composable
internal fun DefaultHomeStep(onRequest: () -> Unit, onSkip: () -> Unit, onBack: (() -> Unit)? = null) {
    StepScaffold(
        onBack = onBack,
        title = stringResource(R.string.onboarding_home_title),
        subtitle = stringResource(R.string.onboarding_home_body),
        primaryText = stringResource(R.string.onboarding_home_action),
        onPrimary = onRequest,
        secondaryText = stringResource(R.string.onboarding_not_now),
        onSecondary = onSkip,
        header = { StepGlyph(Icons.Rounded.Home) },
    )
}

/**
 * "Data & Privacy", the iPhone setup's second screen: what Hoisly keeps and when it goes online. Plain
 * information with one button; nothing is asked and nothing is changed here.
 */
@Composable
internal fun PrivacyStep(onContinue: () -> Unit, onBack: (() -> Unit)? = null) {
    StepScaffold(
        onBack = onBack,
        title = stringResource(R.string.onboarding_privacy_title),
        subtitle = stringResource(R.string.onboarding_privacy_body),
        primaryText = stringResource(R.string.onboarding_continue),
        onPrimary = onContinue,
        header = { StepGlyph(Icons.Rounded.Lock) },
    )
}

/** Opens the system "All files access" screen; without it the glass keeps its flat fallback. */
@Composable
internal fun WallpaperAccessStep(onRequest: () -> Unit, onSkip: () -> Unit, onBack: (() -> Unit)? = null) {
    StepScaffold(
        onBack = onBack,
        title = stringResource(R.string.onboarding_wallpaper_title),
        subtitle = stringResource(R.string.onboarding_wallpaper_body),
        primaryText = stringResource(R.string.onboarding_wallpaper_action),
        onPrimary = onRequest,
        secondaryText = stringResource(R.string.onboarding_not_now),
        onSecondary = onSkip,
        header = { StepGlyph(Icons.Rounded.BlurOn) },
    )
}

/**
 * Icon look with a live row of the user's own icons. The choice is saved on tap (the same setting as
 * Settings › Icons), so Continue is the only button.
 */
@Composable
internal fun AppearanceStep(vm: SettingsViewModel, onNext: () -> Unit, onBack: (() -> Unit)? = null) {
    val settings by vm.settings.state.collectAsStateWithLifecycle()
    val apps = sampleApps(vm, PREVIEW_APPS)
    StepScaffold(
        onBack = onBack,
        title = stringResource(R.string.onboarding_appearance_title),
        subtitle = stringResource(R.string.onboarding_appearance_body),
        primaryText = stringResource(R.string.onboarding_continue),
        onPrimary = onNext,
        header = { SettingsCard { IconPreviewRow(apps, settings) } },
    ) {
        SettingsCard {
            IconAppearanceRows(settings.iconAppearance) { appearance ->
                vm.settings.update { it.copy(iconAppearance = appearance) }
            }
        }
    }
}
