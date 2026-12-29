package com.hoisly.launcher.ui.settings

import com.hoisly.launcher.ui.shape.iosCorner
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.rotate
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.R

/**
 * "Traktir kopi" card at the top of Settings: a short invitation, the QRIS code exactly as supplied
 * (res/drawable-nodpi/qris_traktir.png, never redrawn or re-encoded) and a thin frame around the code only.
 *
 * The frame never touches the code: outline -> gap -> white quiet zone -> the untouched image. The image is not
 * clipped or tinted, so every module (and the finder squares in the corners) stays intact and scannable.
 * Colours are Hoisly's single settings accent ([SettingsStyle.Tile.Gray]) and white.
 */
@Composable
fun CoffeeCard(indo: Boolean, modifier: Modifier = Modifier) {
    val accent = SettingsStyle.Tile.Gray
    // Collapsed by default: only the header row shows; the arrow on the right reveals the invitation + QRIS.
    var expanded by rememberSaveable { mutableStateOf(false) }
    val arrowRotation by animateFloatAsState(if (expanded) 180f else 0f, tween(280), label = "coffeeArrow")
    SettingsCard(modifier) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                Modifier.fillMaxWidth().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(42.dp).clip(iosCorner(13.dp)).background(accent.copy(alpha = .12f)),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Coffee, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp)) }
                Spacer(Modifier.width(12.dp))
                Text(
                    if (indo) "Bantu Mimin Punya PC Impian!" else "Help the Admin Get a Dream PC!",
                    color = Color(0xFF111111), fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    Icons.Rounded.KeyboardArrowDown, contentDescription = null,
                    tint = Color.White.copy(alpha = .75f), modifier = Modifier.size(28.dp).rotate(arrowRotation),
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(300)) + fadeIn(tween(300)),
                exit = shrinkVertically(tween(240)) + fadeOut(tween(160)),
            ) {
              Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Spacer(Modifier.height(10.dp))
            val body = if (indo) listOf(
                "Di balik launcher ini ada mimin yang terus berusaha memberikan pengalaman terbaik buat kalian.",
                "Sampai sekarang mimin masih berjuang tanpa PC sendiri. Buat build, testing, dan semua keperluan pengembangan, mimin masih harus pergi ke warnet.",
                "Impian mimin sederhana: punya PC sendiri supaya pengembangan launcher ini lebih lancar, maksimal, dan nggak bergantung sama warnet lagi.",
                "Kalau kalian terbantu dan suka sama launcher ini, kalian bisa ikut mewujudkan impian itu lewat donasi seikhlasnya. Scan QRIS di bawah pakai e-wallet atau m-banking apa saja. Sekecil apa pun dukungan kalian sangat berarti buat mimin! ❤️",
                "Terima kasih sudah jadi bagian dari perjalanan ini. Semoga berkat dukungan kalian, launcher ini terus berkembang dan makin keren ke depannya!",
            ) else listOf(
                "Behind this launcher is an admin who keeps working to give you the best experience possible.",
                "Right now the admin still has no PC of their own. Building, testing and everything else development needs means a trip to an internet cafe.",
                "The dream is a simple one: a PC of their own, so the launcher can be developed more smoothly and fully, without depending on the cafe.",
                "If this launcher has helped you or you enjoy it, you can help make that dream real with a donation of any size. Scan the QRIS below with any e-wallet or banking app. Even the smallest support means a lot! ❤️",
                "Thank you for being part of this journey. With your support, this launcher can keep growing and get even better!",
            )
            body.forEachIndexed { i, para ->
                if (i > 0) Spacer(Modifier.height(10.dp))
                Text(
                    para,
                    color = Color(0xFF111111).copy(alpha = .72f), fontSize = 14.sp, lineHeight = 20.sp, textAlign = TextAlign.Start,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(16.dp))
            // Thin outline, only around the code.
            Box(
                Modifier
                    .widthIn(max = 280.dp)
                    .fillMaxWidth()
                    .border(1.5.dp, accent.copy(alpha = .6f), iosCorner(24.dp))
                    .padding(8.dp),
            ) {
                // White quiet zone: keeps the code scannable on the dark glass and keeps the frame off the code.
                Box(
                    Modifier.fillMaxWidth().clip(iosCorner(16.dp)).background(Color.White).padding(8.dp),
                ) {
                    Image(
                        bitmap = ImageBitmap.imageResource(R.drawable.qris_traktir),
                        contentDescription = "QRIS",
                        contentScale = ContentScale.Fit,
                        filterQuality = FilterQuality.High,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("QRIS", color = Color(0xFF111111), fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
              }
            }
        }
    }
}
