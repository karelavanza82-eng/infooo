package com.hoisly.launcher.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.hoisly.launcher.ui.aurora.AuroraSwitch

/** Satu-satunya saklar launcher: model Aurora. [onTintColor] diabaikan, warna mengikuti Aurora (hijau). */
@Composable
fun GlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onTintColor: Color = Color.Unspecified,
) {
    AuroraSwitch(checked, withToggleHaptic(onCheckedChange), modifier, enabled)
}
