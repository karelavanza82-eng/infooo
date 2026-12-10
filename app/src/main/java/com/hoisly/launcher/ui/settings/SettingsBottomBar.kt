package com.hoisly.launcher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Tabs of the settings home. */
internal enum class MainTab(val icon: ImageVector) {
    Home(Icons.Rounded.Home),
    All(Icons.Rounded.Layers),
    About(Icons.Rounded.Info),
}

private val BarHeight = 68.dp
private val BarFill = Color(0xFF2A2A2E).copy(alpha = 0.94f)
private val BarStroke = Color.White.copy(alpha = 0.12f)

/**
 * Floating bar of the settings home like the Glasmio sample: a pill with the tabs (the selected one
 * lit in blue) and a separate round search button.
 */
@Composable
internal fun BoxScope.SettingsBottomBar(
    tab: MainTab,
    searching: Boolean,
    indo: Boolean,
    onTab: (MainTab) -> Unit,
    onSearch: () -> Unit,
) {
    Row(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .height(BarHeight),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val pill = RoundedCornerShape(percent = 50)
        Row(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(pill)
                .background(BarFill)
                .border(0.8.dp, BarStroke, pill)
                .padding(6.dp),
        ) {
            MainTab.entries.forEach { item ->
                val label = when (item) {
                    MainTab.Home -> pick(indo, "Beranda", "Home")
                    MainTab.All -> pick(indo, "Semua", "All")
                    MainTab.About -> pick(indo, "Tentang", "About")
                }
                BarItem(item.icon, label, selected = item == tab && !searching, modifier = Modifier.weight(1f)) { onTab(item) }
            }
        }
        Box(
            Modifier
                .size(BarHeight)
                .clip(CircleShape)
                .background(if (searching) SettingsStyle.AccentSoft else BarFill)
                .border(0.8.dp, BarStroke, CircleShape)
                .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onSearch),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.Search,
                contentDescription = pick(indo, "Cari pengaturan", "Search settings"),
                tint = if (searching) SettingsStyle.Accent else Color.White,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

@Composable
private fun BarItem(icon: ImageVector, label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val tint = if (selected) SettingsStyle.Accent else Color.White.copy(alpha = 0.88f)
    Column(
        modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(percent = 50))
            .background(if (selected) Color.White.copy(alpha = 0.10f) else Color.Transparent)
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
        Text(label, color = tint, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}
