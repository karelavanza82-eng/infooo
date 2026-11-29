package com.hoisly.launcher.controlcenter

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Hoisly settings → Control Center layout: the built-in arrangements (Hiosly 1..4), each with a
 * miniature drawn from the very data the shade uses, so the user sees the layout before choosing.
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
            "Pilih tata letak. Hanya posisi tile yang berbeda, ikon tetap sama. Perubahan langsung dipakai.",
            color = Color.White.copy(alpha = 0.75f), fontSize = 14.sp,
        )
        CcPresets.all.chunked(2).forEach { rowPresets ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                rowPresets.forEach { preset ->
                    PresetCard(
                        preset, selected = prefs.layout == preset.layout, modifier = Modifier.weight(1f),
                    ) { ControlCenterPreferences.update(ctx) { it.copy(layout = preset.layout) } }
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
        PresetPreview(preset, Modifier.fillMaxWidth().aspectRatio(360f / CcPresets.DESIGN_HEIGHT))
        Text(preset.layout.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Text(preset.description, color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, lineHeight = 14.sp)
        Text(
            if (selected) "Dipakai" else "Ketuk untuk pakai",
            color = Color.White.copy(alpha = if (selected) 1f else 0.5f), fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

/** Miniature of a preset: blocks drawn at their reference-dp positions on a dark phone-shaped card. */
@Composable
private fun PresetPreview(preset: CcPreset, modifier: Modifier) {
    Canvas(modifier) {
        val k = size.width / 360f
        drawRoundRect(Color(0xFF2B2B30), size = size, cornerRadius = CornerRadius(14.dp.toPx()))
        val fill = Color.White.copy(alpha = 0.20f)
        val strong = Color.White.copy(alpha = 0.34f)
        preset.items.forEach { item ->
            val tl = Offset(item.x * k, item.y * k)
            val sz = Size(item.w * k, item.h * k)
            when (item.kind) {
                ItemKind.Pill -> drawRoundRect(fill, tl, sz, CornerRadius(sz.height * 0.42f))
                ItemKind.Round -> drawCircle(fill, sz.width / 2f, tl + Offset(sz.width / 2f, sz.height / 2f))
                ItemKind.Connectivity -> {
                    drawRoundRect(fill, tl, sz, CornerRadius(sz.width * 0.26f))
                    val d = sz.width * 0.34f
                    listOf(0.1f to 0.1f, 0.56f to 0.1f, 0.1f to 0.56f).forEach { (fx, fy) ->
                        drawCircle(strong, d / 2f, tl + Offset(sz.width * fx + d / 2f, sz.height * fy + d / 2f))
                    }
                }
                ItemKind.MediaWide, ItemKind.MediaCompact -> {
                    drawRoundRect(fill, tl, sz, CornerRadius(sz.height * 0.24f))
                    val art = sz.height * 0.42f
                    drawRoundRect(strong, tl + Offset(sz.height * 0.1f, sz.height * 0.1f), Size(art, art), CornerRadius(art * 0.18f))
                }
                ItemKind.Brightness, ItemKind.Volume -> {
                    drawRoundRect(fill, tl, sz, CornerRadius(sz.width / 2f))
                    drawRoundRect(
                        Color.White.copy(alpha = 0.75f), tl + Offset(0f, sz.height * 0.55f),
                        Size(sz.width, sz.height * 0.45f), CornerRadius(sz.width / 2f),
                    )
                }
            }
        }
    }
}
