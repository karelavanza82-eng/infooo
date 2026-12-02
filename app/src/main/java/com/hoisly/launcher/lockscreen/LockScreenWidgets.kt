package com.hoisly.launcher.lockscreen

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Lens
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.R
import com.hoisly.launcher.controlcenter.MediaItem
import com.hoisly.launcher.controlcenter.MediaRepo
import kotlinx.coroutines.delay

/** Inter Bold — the music widget font of the KLCK preset. */
private val InterBold = FontFamily(Font(R.font.inter_bold, FontWeight.Bold))

// ---------------------------------------------------------------- battery + device name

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

/**
 * The phone's own type name, used where iOS writes "iPhone": the device name set in Android
 * settings (e.g. "TECNO SPARK 20"), else manufacturer + model.
 */
fun deviceTypeName(context: Context): String {
    val named = runCatching { Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME) }.getOrNull()
    if (!named.isNullOrBlank()) return named.trim()
    val maker = Build.MANUFACTURER.orEmpty().trim()
    val model = Build.MODEL.orEmpty().trim()
    val full = if (model.startsWith(maker, ignoreCase = true)) model else "$maker $model"
    return full.trim().replaceFirstChar { it.titlecase() }.ifBlank { "Android" }
}

/**
 * iOS "Batteries" lock-screen widget (the "31 % iPhone" one), with "iPhone" replaced by the
 * phone's real type name. No alarm widget.
 */
@Composable
fun DeviceBatteryWidget(level: Int, charging: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val name = remember { deviceTypeName(context) }
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier.widthIn(max = 300.dp).wallpaperGlass(shape, tint = Color.White.copy(alpha = 0.08f)).padding(start = 9.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val fraction = if (level < 0) 0f else level / 100f
        val ringColor = when {
            charging -> Color(0xFF4CD964)
            level in 0..19 -> Color(0xFFFF453A)
            else -> Color.White
        }
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(40.dp)) {
                val w = 3.6.dp.toPx()
                val inset = w / 2f
                val arcSize = Size(size.width - w, size.height - w)
                drawArc(Color.White.copy(alpha = 0.22f), 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(w))
                drawArc(ringColor, -90f, 360f * fraction, false, Offset(inset, inset), arcSize, style = Stroke(w, cap = StrokeCap.Round))
            }
            Icon(Icons.Rounded.Smartphone, null, tint = Color.White, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                name, color = Color.White.copy(alpha = 0.78f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = LockRoundedFont, fontSize = 13.sp),
            )
            Text(
                if (level < 0) "—" else "$level%", color = Color.White, maxLines = 1,
                style = TextStyle(fontFamily = LockRoundedFont, fontSize = 21.sp, lineHeight = 22.sp),
            )
        }
    }
}

// ---------------------------------------------------------------- music ("WG Music2")

/** The preset's glass music widget: cover, title/artist, app note icon, progress with times, transport. */
@Composable
fun LockMusicWidget(item: MediaItem, modifier: Modifier = Modifier) {
    var now by remember(item.key) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(item.key, item.playing) {
        while (item.playing) { now = SystemClock.elapsedRealtime(); delay(1000L) }
    }
    val duration = item.duration.coerceAtLeast(0L)
    val position = item.positionAt(now).coerceIn(0L, if (duration > 0) duration else Long.MAX_VALUE)
    val fraction = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val shape = RoundedCornerShape(26.dp)
    Column(
        modifier.fillMaxWidth().wallpaperGlass(shape, tint = Color.White.copy(alpha = 0.10f), border = Color.White.copy(alpha = 0.30f))
            .clickable { runCatching { item.openIntent?.send() } }
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(54.dp).clip(RoundedCornerShape(13.dp)).background(Color.White.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                val art = item.art
                if (art != null) Image(art, null, Modifier.size(54.dp), contentScale = ContentScale.Crop)
                else Image(painterResource(R.drawable.lock_ic_music), null, Modifier.size(26.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.title.ifBlank { "Now Playing" }, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = InterBold, fontSize = 15.sp))
                Text(item.artist.ifBlank { item.pkg }, color = Color(0x9DFAFAFA), maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = InterBold, fontSize = 13.sp))
            }
            Image(painterResource(R.drawable.lock_ic_music), null, Modifier.size(width = 20.dp, height = 23.dp).padding(start = 4.dp))
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(mediaTime(position), color = Color.White.copy(alpha = 0.75f), style = TextStyle(fontFamily = InterBold, fontSize = 10.sp))
            Box(Modifier.weight(1f).padding(horizontal = 9.dp).height(5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f))) {
                Box(Modifier.fillMaxWidth(fraction).height(5.dp).clip(CircleShape).background(Color.White))
            }
            Text("-" + mediaTime((duration - position).coerceAtLeast(0L)), color = Color.White.copy(alpha = 0.75f), style = TextStyle(fontFamily = InterBold, fontSize = 10.sp))
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(38.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            Transport(Icons.Rounded.FastRewind, 30.dp) { MediaRepo.command(item.token, MediaRepo.Cmd.PREV) }
            Transport(if (item.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, 38.dp) {
                MediaRepo.command(item.token, if (item.playing) MediaRepo.Cmd.PAUSE else MediaRepo.Cmd.PLAY)
            }
            Transport(Icons.Rounded.FastForward, 30.dp) { MediaRepo.command(item.token, MediaRepo.Cmd.NEXT) }
        }
    }
}

@Composable
private fun Transport(icon: androidx.compose.ui.graphics.vector.ImageVector, size: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    Box(Modifier.size(46.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(size))
    }
}

// ---------------------------------------------------------------- bottom controls

/**
 * Bottom of the preset: fingerprint ring (tap / long-press → Android unlock), then flashlight,
 * "● N Notification" and camera, then the home bar.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LockBottomControls(
    notificationCount: Int,
    torchOn: Boolean,
    onUnlock: () -> Unit,
    onTorch: () -> Unit,
    onCamera: () -> Unit,
    onNotifications: () -> Unit,
    fingerprintColor: Color = Color.White,
    fingerprintIcon: String = "fingerprint",
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(58.dp).clip(CircleShape).border(2.dp, fingerprintColor.copy(alpha = 0.92f), CircleShape)
                .combinedClickable(onClick = onUnlock, onLongClick = onUnlock),
            contentAlignment = Alignment.Center,
        ) {
            val glyph = when (fingerprintIcon) {
                "lock" -> Icons.Rounded.Lock
                "touch" -> Icons.Rounded.TouchApp
                "shield" -> Icons.Rounded.Shield
                "radio" -> Icons.Rounded.RadioButtonUnchecked
                "blur" -> Icons.Rounded.BlurOn
                "lens" -> Icons.Rounded.Lens
                "waves" -> Icons.Rounded.Waves
                else -> Icons.Rounded.Fingerprint
            }
            Icon(glyph, contentDescription = "Buka kunci", tint = fingerprintColor, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundGlassButton(R.drawable.lock_ic_flashlight, lit = torchOn, onClick = onTorch)
            Row(
                Modifier.weight(1f).clip(RoundedCornerShape(50)).clickable(onClick = onNotifications).padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(Color.White))
                Spacer(Modifier.width(6.dp))
                Text("$notificationCount Notification", color = Color.White, style = TextStyle(fontFamily = LockRoundedFont, fontSize = 15.sp))
            }
            RoundGlassButton(R.drawable.lock_ic_camera, lit = false, onClick = onCamera)
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.width(120.dp).height(5.dp).clip(CircleShape).background(Color.White))
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
internal fun RoundGlassButton(icon: Int, lit: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(52.dp)
            .wallpaperGlass(CircleShape, tint = if (lit) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.11f), border = Color.White.copy(alpha = 0.11f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painterResource(icon), null, Modifier.requiredSize(70.dp), // preset: icon bitmap 1.4× the circle, clipped by it
            colorFilter = if (lit) androidx.compose.ui.graphics.ColorFilter.tint(Color.Black) else null,
        )
    }
}
