package com.hoisly.launcher.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import io.github.neoruaa.glasmio.core.LocalGlassColors
import io.github.neoruaa.glasmio.core.defaultGlassColors
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.emptyBackdrop
import org.iosclone.keyboard.aurora.AuroraSwitch as GlasmioSwitch

/**
 * The one on/off switch of the whole launcher: Glasmio's iOS 27 liquid-glass switch.
 * Hoisly's screens are always dark, and the thumb only needs to refract its own track,
 * so the Glasmio locals are provided here instead of hosting a full backdrop.
 * Toggling by tap or by dragging the thumb gives the usual on/off haptic.
 */
@Composable
fun GlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onTintColor: Color = Color.Unspecified,
) {
    org.iosclone.keyboard.aurora.AuroraSwitch(checked, withToggleHaptic(onCheckedChange), modifier, enabled)
}
