package com.hoisly.launcher.controlcenter

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Hoisly settings → Control Center layout: the built-in arrangements (Hiosly 1..4). Every card is a
 * live miniature of the real shade, drawn by the same [PresetCanvas] with the same icons, colours,
 * sliders, music card and + / power buttons, so you see the full layout before choosing it.
 */
class CcLayoutPickerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ControlCenterPreferences.init(this)
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent { GlassScreen { Picker() } }
    }
}

@Composable
private fun Picker() {
    val ctx = LocalContext.current
    val prefs by ControlCenterPreferences.state.collectAsState()
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Layout Control Center", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
        Text(
            "Pilih tata letak. Hanya posisi tile yang berbeda, ikon dan warna aktif/nonaktif sama di semua layout. Perubahan langsung dipakai.",
            color = Color.White.copy(alpha = 0.75f), fontSize = 14.sp,
        )
        CcPresets.all.chunked(2).forEach { rowPresets ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                rowPresets.forEach { preset ->
                    PresetCard(
                        preset, selected = prefs.layout == preset.layout, modifier = Modifier.weight(1f),
                    ) {
                        ControlCenterPreferences.update(ctx) { it.copy(layout = preset.layout) }
                        // Each layout keeps its own Edit tiles lists: load the ones of the layout just picked.
                        TileLayoutStore.reload(ctx)
                    }
                }
                if (rowPresets.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PresetCard(preset: CcPreset, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .glassCard(22.dp)
            .border(if (selected) 2.dp else 0.dp, if (selected) Color.White else Color.Transparent, shape)
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PresetPreview(preset, onClick, Modifier.fillMaxWidth().aspectRatio(360f / CcPresets.DESIGN_HEIGHT))
        Text(preset.layout.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Text(preset.description, color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, lineHeight = 14.sp)
        Text(
            if (selected) "Dipakai" else "Ketuk untuk pakai",
            color = Color.White.copy(alpha = if (selected) 1f else 0.5f), fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

/**
 * The preset exactly as the shade draws it, scaled down. The backdrop is a mid-grey gradient so the
 * dark glass tiles and the white "on" tiles are visible, like over a wallpaper in the real shade.
 */
@Composable
private fun PresetPreview(preset: CcPreset, onClick: () -> Unit, modifier: Modifier) {
    BoxWithConstraints(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF6C6C72), Color(0xFF3A3A3F), Color(0xFF17171A)))),
    ) {
        val k = maxWidth.value / 360f
        val actions = remember { PresetActions() }
        CompositionLocalProvider(
            LocalUnit provides k,
            LocalCcFrost provides true,
            LocalTileSizes provides emptyMap(),
        ) {
            PresetCanvas(preset, PreviewTiles.states, media = null, host = null, actions = actions, liveSliders = false)
        }
        // Sits on top of the miniature: a tap anywhere on it picks the layout instead of pressing a fake tile.
        Box(
            Modifier.matchParentSize().clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick,
            ),
        )
    }
}
