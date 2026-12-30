package com.hoisly.launcher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.hoisly.launcher.settings.LauncherSettings
import com.hoisly.launcher.settings.LocalSettingsState
import com.hoisly.launcher.ui.glass.LocalGlassStyle
import com.hoisly.launcher.ui.glass.glassStyle

/** Gives a screen outside SettingsActivity the same look: theme, glass style, text size, black page. */
@Composable
fun IosStandalone(content: @Composable () -> Unit) {
    val settings by LauncherSettings.get(LocalContext.current).state.collectAsState()
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalSettingsState provides settings,
        LocalGlassStyle provides settings.glassStyle(),
        LocalDensity provides Density(density.density, density.fontScale * settings.settingsTextScale),
    ) {
        GlasmioSettingsTheme {
            Box(Modifier.fillMaxSize().background(Color(0xFFF2F2F7))) { content() }
        }
    }
}
