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
        val alpha = if (s.liquidGlass) base.alpha * glassBodyDensity(s.glassOpacity / 100f) else fill.alpha
        if (alpha < 1f) Modifier.outsideSurfaceShadow(shape, elevation)
        else Modifier.shadow(elevation, shape, clip = false)
    } else Modifier
    return this
        .then(shadow)
        .clip(shape)
        .then(if (s.liquidGlass && card) Modifier
            // Kaca datar: hitam di atas, makin tembus ke bawah. Tanpa shader, jadi murah.
            .background(Brush.verticalGradient(
                0f to base.copy(alpha = 0.97f),
                0.28f to base.copy(alpha = 0.82f),
                0.62f to base.copy(alpha = 0.46f),
                1f to base.copy(alpha = 0.24f)))
            .border(1.dp, Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.05f),
                0.6f to Color.White.copy(alpha = 0.16f),
                1f to Color.White.copy(alpha = 0.55f)), shape)
        else if (s.liquidGlass) Modifier.glassSurface(shape, base, s.glassOpacity / 100f,
            tilt = { if (s.reduceEffects) GlassTilt.Zero else tilt() },
            sheen = { if (s.reduceEffects) -1f else sheen() }) else Modifier.background(fill))
        .then(if (s.bottomGradient > 0) Modifier.background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = s.bottomGradient.coerceIn(0, 80) / 100f)))) else Modifier)
        .then(if (outline.visible) Modifier.islandEdgeOutline(shape, color, outline.edges[0].dp, outline.edges[1].dp, outline.edges[2].dp, outline.edges[3].dp) else Modifier)
}
