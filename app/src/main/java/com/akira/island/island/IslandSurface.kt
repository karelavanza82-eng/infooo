package com.akira.island.island

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.ui.notifLight
import com.akira.island.core.GlassTilt
import com.akira.island.core.glassBodyDensity
import com.akira.island.data.IslandSettings
import com.akira.island.data.resolveOutline

/** Shared by the overlay and local previews: fill, glass, gradient, border and shadow. */
fun Modifier.islandSurface(
    s: IslandSettings,
    card: Boolean,
    shape: Shape,
    accent: Color? = null,
    tilt: () -> GlassTilt = { GlassTilt.Zero },
    sheen: () -> Float = { -1f },
): Modifier {
    val outline = s.resolveOutline(card)
    val base = Color(if (card && s.expandedColorEnabled) s.expandedColor else s.color)
    val fill = base.copy(alpha = base.alpha * s.islandOpacity.coerceIn(20, 100) / 100f)
    val color = (if (outline.fromActivity) accent ?: Color(outline.color) else Color(outline.color)).let {
        it.copy(alpha = it.alpha * outline.opacity / 100f)
    }
    val shadow = if ((s.shadow || s.liquidGlass) && !s.reduceEffects) {
        val elevation = if (s.liquidGlass) 6.dp else 10.dp
        val alpha = 0.22f
        if (alpha < 1f) Modifier.outsideSurfaceShadow(shape, elevation)
        else Modifier.shadow(elevation, shape, clip = false)
    } else Modifier
    return this
        .then(shadow)
        .clip(shape)
        .then(if (card) Modifier.background(com.hoisly.launcher.ui.NotifFadeBrush).notifLight(!s.reduceEffects)
            else Modifier.background(Color.Black))
        .then(if (outline.visible) Modifier.islandEdgeOutline(shape, color, outline.edges[0].dp, outline.edges[1].dp, outline.edges[2].dp, outline.edges[3].dp) else Modifier)
}
