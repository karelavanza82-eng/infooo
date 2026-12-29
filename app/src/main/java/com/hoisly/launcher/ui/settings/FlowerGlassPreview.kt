package com.hoisly.launcher.ui.settings

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind as behind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.R
import com.hoisly.launcher.ui.glass.*

@Composable
internal fun FlowerGlassPreview(style: GlassStyle) {
    val resources = LocalContext.current.resources
    val photo = remember { BitmapFactory.decodeResource(resources, R.drawable.glass_preview_wallpaper) }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        val w = constraints.maxWidth.coerceAtLeast(1)
        val h = (w * 3 / 4).coerceAtLeast(1)
        val k = WallpaperBlur.PREVIEW_DOWNSCALE
        val source = remember(w, h) {
            val sharp = Bitmap.createScaledBitmap(photo, (w / k).coerceAtLeast(1), (h / k).coerceAtLeast(1), true)
            val small = Bitmap.createScaledBitmap(sharp, (w / 24).coerceAtLeast(1), (h / 24).coerceAtLeast(1), true)
            // Tanpa "body" (gambar blur) shader Liquid tidak bisa menggambar, jadi pratinjau diam.
            val body = WallpaperBlur.blurCopy(sharp, 7)
            GlassSource(small.asImageBitmap(), 24, sharp.asImageBitmap(), k, body = body.asImageBitmap())
        }
        var origin by remember { mutableStateOf(Offset.Zero) }
        CompositionLocalProvider(
            LocalGlassStyle provides style,
            LocalGlassSource provides source,
            // Koordinat kaca dihitung dari sudut kartu, jadi foto ikut bergeser saat di-scroll.
            LocalGlassWindowOrigin provides -origin,
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(28.dp))
                    .onGloballyPositioned { origin = it.positionInWindow() }
                    .behind {
                        drawImage(source.sharp!!, dstSize = IntSize(w, h))
                    },
            ) {
                Row(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.size(56.dp).glass(CircleShape, profile = GlassProfile.Button), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(22.dp, 16.dp, 10.dp).forEach {
                                Box(Modifier.size(it, 2.5.dp).background(Color.White, CircleShape))
                            }
                        }
                    }
                    Row(
                        Modifier.weight(1f).height(56.dp).glass(CircleShape, profile = GlassProfile.Button).padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.White)
                        Text("Search", color = Color.White.copy(alpha = 0.85f), fontSize = 17.sp)
                    }
                }
            }
        }
    }
}
