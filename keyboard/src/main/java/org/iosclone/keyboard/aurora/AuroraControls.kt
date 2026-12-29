// Slider and switch from Aurora (Kyant0/AndroidLiquidGlass, Apache 2.0).
package org.iosclone.keyboard.aurora

import androidx.compose.foundation.layout.*
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SwitchColors
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import org.iosclone.keyboard.aurora.backdrops.emptyBackdrop
import org.iosclone.keyboard.aurora.catalog.components.LiquidSlider
import org.iosclone.keyboard.aurora.catalog.components.LiquidToggle
import kotlin.math.roundToInt

@Composable
fun AuroraSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors? = null,
) {
    val current by rememberUpdatedState(value)
    val change by rememberUpdatedState(onValueChange)
    val finished by rememberUpdatedState(onValueChangeFinished)
    fun snap(v: Float): Float {
        if (steps <= 0) return v
        val step = (valueRange.endInclusive - valueRange.start) / (steps + 1)
        return (valueRange.start + ((v - valueRange.start) / step).roundToInt() * step).coerceIn(valueRange.start, valueRange.endInclusive)
    }
    key(valueRange, steps) {
        Box(modifier.fillMaxWidth().heightIn(min = 40.dp).alpha(if (enabled) 1f else 0.4f), contentAlignment = Alignment.Center) {
            LiquidSlider(
                value = { current.coerceIn(valueRange.start, valueRange.endInclusive) },
                onValueChange = { if (enabled) change(snap(it)) },
                valueRange = valueRange,
                visibilityThreshold = (valueRange.endInclusive - valueRange.start) / 1000f,
                backdrop = emptyBackdrop(),
                onFinished = { if (enabled) finished?.invoke() },
            )
        }
    }
}

@Composable
fun AuroraSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: SwitchColors? = null,
    thumbContent: (@Composable () -> Unit)? = null,
) {
    val current by rememberUpdatedState(checked)
    val change by rememberUpdatedState(onCheckedChange)
    Box(modifier.alpha(if (enabled) 1f else 0.4f)) {
        LiquidToggle(
            selected = { current },
            onSelect = { if (enabled) change?.invoke(it) },
            backdrop = emptyBackdrop(),
            interactive = enabled && onCheckedChange != null,
        )
    }
}
