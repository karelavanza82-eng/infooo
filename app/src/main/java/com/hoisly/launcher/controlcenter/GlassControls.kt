package com.hoisly.launcher.controlcenter

import com.hoisly.launcher.ui.aurora.AuroraSlider
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.ui.glass.GlassProfile
import com.hoisly.launcher.ui.glass.glass
import kotlin.math.roundToInt

/**
 * Slider drawn with the launcher's own glass, so it follows the chosen material instead of the Material purple:
 * Liquid glass makes the track and the filled part see-through lenses, Frosted makes them blurred slices of the
 * wallpaper. Nothing here is coloured; only white tints of different strength tell the parts apart.
 */
@Composable
internal fun GlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
) {
    AuroraSlider(value, onValueChange, modifier, valueRange = valueRange)
}

/** Option chip in the same glass: the selected one is a stronger, brighter glass; no colour. */
@Composable
internal fun GlassChip(text: String, selected: Boolean, fontSize: Float, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .glass(CircleShape, tint = Color.White.copy(alpha = if (selected) 0.34f else 0.06f), profile = GlassProfile.Tile)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        Text(
            text,
            color = if (selected) Color.White else Color.White.copy(alpha = 0.66f),
            fontSize = fontSize.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}
