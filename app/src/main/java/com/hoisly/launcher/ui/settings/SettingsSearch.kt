package com.hoisly.launcher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Entries matching every word of [query] in their title, subtitle or keywords; title hits first. */
internal fun filterSettingsEntries(entries: List<SettingsEntry>, query: String): List<SettingsEntry> {
    val tokens = query.lowercase().split(' ', '\n').map { it.trim() }.filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return emptyList()
    return entries
        .filter { e ->
            val hay = "${e.title} ${e.subtitle} ${e.keywords}".lowercase()
            tokens.all { hay.contains(it) }
        }
        .sortedBy { e -> if (tokens.all { e.title.lowercase().contains(it) }) 0 else 1 }
}

/** Search box of the settings home, focused as soon as it appears. */
@Composable
internal fun SettingsSearchField(query: String, indo: Boolean, onChange: (String) -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 14.dp)
            .clip(shape)
            .background(SettingsStyle.SolidCard)
            .border(0.8.dp, SettingsStyle.CardStroke, shape)
            .padding(horizontal = 18.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, contentDescription = null, tint = SettingsStyle.Accent, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(pick(indo, "Cari pengaturan…", "Search settings…"), color = Color.White.copy(alpha = .5f), fontSize = 17.sp, maxLines = 1)
            }
            BasicTextField(
                value = query,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 17.sp),
                cursorBrush = SolidColor(Color.White),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        }
        if (query.isNotEmpty()) {
            Icon(
                Icons.Rounded.Close, contentDescription = pick(indo, "Hapus", "Clear"), tint = Color.White.copy(alpha = .7f),
                modifier = Modifier.size(24.dp).clip(CircleShape).clickable { onChange("") },
            )
        }
    }
}
