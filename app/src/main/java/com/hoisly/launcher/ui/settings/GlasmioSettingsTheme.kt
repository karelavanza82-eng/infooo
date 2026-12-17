package com.hoisly.launcher.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import com.hoisly.launcher.ui.theme.LocalAccent
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.LocalGlassAppearance
import io.github.neoruaa.glasmio.core.glasmioColorScheme

/** Glasmio's dark iOS theme, tinted with the launcher's accent. Every settings screen sits inside it. */
@Composable
fun GlasmioSettingsTheme(content: @Composable () -> Unit) {
    val accent = LocalAccent.current.primary
    val scheme = remember(accent) { glasmioColorScheme(isDark = true, accent = accent) }
    GlasmioTheme(isDark = true, colorScheme = scheme) {
        // Light scrolling + reduceTransparency: every pane, card and the back button is solid, nothing shows the wallpaper or the text behind it.
        val appearance = LocalGlassAppearance.current
        val light = remember(appearance) { appearance.copy(lightScroll = true, reduceTransparency = true) }
        CompositionLocalProvider(LocalGlassAppearance provides light, content = content)
    }
}
