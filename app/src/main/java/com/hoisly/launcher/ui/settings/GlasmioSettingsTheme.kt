package com.hoisly.launcher.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.hoisly.launcher.R
import com.hoisly.launcher.ui.theme.LocalAccent
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.LocalGlassAppearance
import io.github.neoruaa.glasmio.core.glasmioColorScheme
import io.github.neoruaa.glasmio.core.glasmioTypography

/** SF Pro variabel: Regular untuk baris, tebal hanya untuk judul, seperti iOS. */
@OptIn(ExperimentalTextApi::class)
private val IosSettingsFont = FontFamily(
    listOf(400, 500, 600, 700).map {
        Font(R.font.hoisly_lock_clock, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it)))
    },
)

/** Glasmio's dark iOS theme, tinted with the launcher's accent. Every settings screen sits inside it. */
@Composable
fun GlasmioSettingsTheme(content: @Composable () -> Unit) {
    val accent = LocalAccent.current.primary
    val scheme = remember(accent) { glasmioColorScheme(isDark = true, accent = accent) }
    GlasmioTheme(
        isDark = true,
        colorScheme = scheme,
        // v139: Settings text uses the Hoisly font (SF UI Text Bold), not the phone's system font.
        typography = glasmioTypography(IosSettingsFont),
    ) {
        // Light scrolling + reduceTransparency: every pane, card and the back button is solid, nothing shows the wallpaper or the text behind it.
        val appearance = LocalGlassAppearance.current
        val light = remember(appearance) { appearance.copy(lightScroll = true, reduceTransparency = true) }
        CompositionLocalProvider(LocalGlassAppearance provides light, content = content)
    }
}
