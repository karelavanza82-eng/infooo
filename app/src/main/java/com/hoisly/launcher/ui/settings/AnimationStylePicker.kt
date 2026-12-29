package com.hoisly.launcher.ui.settings

import com.hoisly.launcher.ui.shape.iosCorner
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A titled list of animation styles; the open and the close list are independent, so styles can be mixed freely. */
@Composable
fun AnimationStylePicker(
    title: String,
    description: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(title, color = Color(0xFF111111), fontSize = 16.sp)
        Text(
            description,
            color = Color(0xFF111111).copy(alpha = 0.65f), fontSize = 12.sp,
            modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
        )
        options.forEachIndexed { index, name ->
            val selected = index == selectedIndex
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
                    .clip(iosCorner(12.dp))
                    .background(if (selected) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                    .clickable { onSelect(index) }
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(if (selected) Color(0xFF8BC1FF) else Color.White.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) Box(Modifier.size(7.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.75f)))
                }
                Text(
                    name,
                    color = if (selected) Color(0xFF111111) else Color(0xFF111111).copy(alpha = 0.8f),
                    fontSize = 15.sp,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
        }
    }
}
