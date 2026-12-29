package com.hoisly.launcher.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import com.hoisly.launcher.ui.theme.LocalAccent
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.LocalGlassAppearance
import io.github.neoruaa.glasmio.core.glasmioColorScheme
import io.github.neoruaa.glasmio.core.glasmioTypography

/** Glasmio's light iOS theme, tinted with the launcher's accent. Every settings screen sits inside it. */
@Composable
fun GlasmioSettingsTheme(content: @Composable () -> Unit) {
    val accent = LocalAccent.current.primary
    val scheme = remember(accent) { glasmioColorScheme(isDark = false, accent = accent) }
    GlasmioTheme(
        isDark = false,
        colorScheme = scheme,
        // v139: Settings text uses the Hoisly font (SF UI Text Bold), not the phone's system font.
        typography = glasmioTypography(com.hoisly.launcher.ui.theme.HoislyFonts.Body),
    ) {
        // Light scrolling + reduceTransparency: every pane, card and the back button is solid, nothing shows the wallpaper or the text behind it.
        val appearance = LocalGlassAppearance.current
        val light = remember(appearance) { appearance.copy(lightScroll = true, reduceTransparency = true) }
        CompositionLocalProvider(
            LocalGlassAppearance provides light,
            com.hoisly.launcher.ui.theme.LocalLightBackdrop provides true,
            content = content,
        )
    }
}
