package com.hoisly.launcher.lockscreen

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.controlcenter.MediaItem
import com.hoisly.launcher.controlcenter.MediaRepo
import com.hoisly.launcher.controlcenter.NotifItem

private val Scrim = Color(0x59000000)

/** Battery percent and charging state, kept up to date while the lock screen is composed. */
@Composable
fun rememberBattery(context: Context): Pair<Int, Boolean> {
    var level by remember { mutableIntStateOf(-1) }
    var charging by remember { mutableStateOf(false) }
    DisposableEffect(context) {
        fun read(i: Intent?) {
            val l = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            level = if (l < 0 || scale <= 0) -1 else l * 100 / scale
            val status = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) = read(intent)
        }
        read(context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED)))
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    return level to charging
}

@Composable
fun BatteryPill(level: Int, charging: Boolean, modifier: Modifier = Modifier) {
    if (level < 0) return
    Row(
        modifier.clip(RoundedCornerShape(50)).background(Scrim).padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (charging) Icon(Icons.Rounded.BatteryChargingFull, null, tint = Color.White, modifier = Modifier.size(16.dp))
        Text("$level%", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

/** One round bottom button (flashlight / camera). [lit] fills it white, like the torch being on. */
@Composable
fun ShortcutButton(shortcut: LockShortcut, lit: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val icon: ImageVector = when (shortcut) {
        LockShortcut.Flashlight -> Icons.Rounded.FlashlightOn
        LockShortcut.Camera -> Icons.Rounded.CameraAlt
        LockShortcut.None -> return
    }
    Box(
        Modifier.size(54.dp).clip(CircleShape).background(if (lit) Color.White else Scrim)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = if (lit) Color.Black else Color.White, modifier = Modifier.size(24.dp)) }
}

/** The ring in the middle of the bottom row: tap to unlock. */
@Composable
fun UnlockRing(onClick: () -> Unit) {
    Box(
        Modifier.size(64.dp).clip(CircleShape).border(BorderStroke(2.dp, Color(0xB3FFFFFF)), CircleShape).clickable(onClick = onClick),
    )
}

/** Shown instead of the ring while editing: opens the Utilities sheet. */
@Composable
fun UtilitiesPlus(onClick: () -> Unit) {
    Box(
        Modifier.size(54.dp).clip(CircleShape).background(Color(0x40FFFFFF)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(26.dp)) }
}

/** Compact player: cover, title, artist and the three transport buttons, driven by the real media session. */
@Composable
fun LockMediaCard(item: MediaItem, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Scrim).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(Color(0x33FFFFFF)), contentAlignment = Alignment.Center) {
            val art = item.art
            if (art != null) Image(art, null, Modifier.size(48.dp), contentScale = ContentScale.Crop)
            else Icon(Icons.Rounded.MusicNote, null, tint = Color.White)
        }
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(item.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (item.artist.isNotBlank()) Text(item.artist, color = Color(0xCCFFFFFF), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        TransportButton(Icons.Rounded.SkipPrevious) { MediaRepo.command(item.token, MediaRepo.Cmd.PREV) }
        TransportButton(if (item.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow) {
            MediaRepo.command(item.token, if (item.playing) MediaRepo.Cmd.PAUSE else MediaRepo.Cmd.PLAY)
        }
        TransportButton(Icons.Rounded.SkipNext) { MediaRepo.command(item.token, MediaRepo.Cmd.NEXT) }
    }
}

@Composable
private fun TransportButton(icon: ImageVector, onClick: () -> Unit) {
    Box(Modifier.size(38.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(26.dp))
    }
}

/** The newest few notifications as small cards. Tapping one opens it; Android decides whether that needs the unlock first. */
@Composable
fun LockNotifications(items: List<NotifItem>, limit: Int, onOpen: (NotifItem) -> Unit, modifier: Modifier = Modifier) {
    if (items.isEmpty()) return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.take(limit).forEach { n ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Scrim).clickable { onOpen(n) }.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val icon = n.appIcon
                if (icon != null) Image(icon, null, Modifier.size(28.dp).clip(RoundedCornerShape(7.dp)))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(n.title.ifBlank { n.header }, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (n.text.isNotBlank()) Text(n.text, color = Color(0xD9FFFFFF), fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Cancel / Done bar shown at the top while editing. */
@Composable
fun EditTopBar(onCancel: () -> Unit, onDone: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        EditPill(LockText.Cancel, onCancel)
        EditPill(LockText.Done, onDone)
    }
}

@Composable
private fun EditPill(label: String, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(Color(0x663E7BFF)).clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = Color.White, fontSize = 14.sp) }
}

/** Light outline drawn around the part being edited, so it is clear what the sheet applies to. */
fun Modifier.editFrame(selected: Boolean, editing: Boolean): Modifier =
    if (!editing) this
    else this.border(BorderStroke(if (selected) 1.5.dp else 1.dp, Color.White.copy(alpha = if (selected) 0.85f else 0.35f)), RoundedCornerShape(18.dp))
