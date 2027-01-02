package com.hoisly.launcher.ui.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Tab kapsul ringkas (Huruf / Warna / Kaca) untuk semua panel editor. */
@Composable
internal fun CompactTabs(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.10f)).padding(3.dp)) {
        tabs.forEachIndexed { index, label ->
            val on = index == selected
            Text(
                label, color = Color.White.copy(alpha = if (on) 1f else 0.6f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = if (on) 0.24f else 0f))
                    .clickable { onSelect(index) }
                    .padding(horizontal = 20.dp, vertical = 6.dp),
            )
        }
    }
}

/** Tile pilihan kecil berbentuk kotak membulat. */
@Composable
internal fun CompactChip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(38.dp).clip(RoundedCornerShape(9.dp))
            .background(Color.White.copy(alpha = if (selected) 0.18f else 0.09f))
            .border(1.5.dp, Color.White.copy(alpha = if (selected) 0.95f else 0f), RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = Color.White, fontSize = 12.sp, maxLines = 1) }
}

/** Satu baris: nama di kiri, slider di kanan. */
@Composable
internal fun CompactRow(label: String, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(104.dp), color = Color.White, fontSize = 12.sp)
        Box(Modifier.weight(1f)) { content() }
    }
}
