package com.hoisly.launcher.lockscreen

import android.text.format.DateFormat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.R
import com.hoisly.launcher.controlcenter.MediaRepo
import com.hoisly.launcher.controlcenter.MediaItem
import com.hoisly.launcher.controlcenter.NotifItem
import com.hoisly.launcher.controlcenter.NotifListener
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.time.LocalDateTime
import java.util.Date
import java.util.Locale
import android.os.SystemClock

/** Actions stay in the Activity so system functions are isolated from screen presentation. */
class LockActions(
    val unlock: () -> Unit,
    val toggleTorch: () -> Unit,
    val openCamera: () -> Unit,
    val pickFont: () -> Unit,
    val pickWallpaper: () -> Unit,
    val pickDepthForeground: () -> Unit = {},
)

/** Fresh lock-screen presentation. Legacy editor wiring remains temporarily isolated for migration. */
@Composable
fun HoislyLockScreen(actions: LockActions, torchOn: Boolean, startEditing: Boolean, editSignal: Int) {
    val context = LocalContext.current
    val prefs by LockScreenPreferences.state.collectAsState()
    val mediaList by MediaRepo.items.collectAsState()
    val notifications by NotifListener.items.collectAsState()
    val wallpaper by rememberLockWallpaper(prefs.wallpaperUri)
    val battery = rememberBattery(context)
    var dragDistance by remember { mutableFloatStateOf(0f) }
    var currentTime by remember { mutableStateOf(LocalDateTime.now()) }
    var showCustomizer by remember { mutableStateOf(startEditing || editSignal > 0) }
    LaunchedEffect(Unit) {
        while (true) {
            currentTime = LocalDateTime.now()
            delay(1_000L)
        }
    }
    val clockParts = remember(currentTime, prefs.clock24Hour) {
        clockParts(currentTime.hour, currentTime.minute, prefs.clock24Hour)
    }
    val dateText = remember(currentTime) {
        val locale = Locale.getDefault()
        val pattern = DateFormat.getBestDateTimePattern(locale, "EEEEMMMMd")
        SimpleDateFormat(pattern, locale).format(Date()).replaceFirstChar { it.titlecase(locale) }
    }
    val fonts = ClockFont.entries.associateWith { rememberClockFamily(context, it, prefs.customFontStamp) }
    val font = fonts[prefs.font] ?: FontFamily.SansSerif
    val media = mediaList.firstOrNull { it.playing } ?: mediaList.firstOrNull()
    val unlockThreshold = 115.dp
    val unlockThresholdPx = with(androidx.compose.ui.platform.LocalDensity.current) { unlockThreshold.toPx() }

    Box(Modifier.fillMaxSize().background(Color.Black).combinedClickable(onClick = {}, onLongClick = { showCustomizer = true }).pointerInput(Unit) {
        detectVerticalDragGestures(
            onDragEnd = { if (dragDistance > unlockThresholdPx) actions.unlock(); dragDistance = 0f },
            onDragCancel = { dragDistance = 0f },
            onVerticalDrag = { _, delta -> dragDistance = (dragDistance - delta).coerceAtLeast(0f) },
        )
    }) {
        if (wallpaper != null) {
            Image(wallpaper!!, null, Modifier.fillMaxSize().then(if (prefs.wallpaperBlur > 0f) Modifier.blur(prefs.wallpaperBlur.dp) else Modifier), contentScale = ContentScale.Crop)
        } else {
            Image(androidx.compose.ui.res.painterResource(R.drawable.ios26_lock_wallpaper), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        // Stage 9: add subtle cinematic contrast gradients without altering the source wallpaper.
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = prefs.dim.coerceIn(0f, .6f))))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
            0f to Color.Black.copy(alpha = .22f), .34f to Color.Transparent, .70f to Color.Transparent, 1f to Color.Black.copy(alpha = .38f)
        )))
        Column(
            modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .graphicsLayer { translationY = -dragDistance * .35f; alpha = (1f - dragDistance / (unlockThresholdPx * 2.1f)).coerceIn(.3f, 1f) },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(if (prefs.clockVertical) 18.dp else 24.dp))
            if (prefs.showDate) LockDate(dateText, prefs, font, Modifier.fillMaxWidth())
            Spacer(Modifier.height(if (prefs.clockVertical) 2.dp else 5.dp))
            Box(Modifier.fillMaxWidth().offset(y = prefs.clockOffsetY.dp), contentAlignment = when (prefs.align) {
                ClockAlign.Start -> Alignment.CenterStart
                ClockAlign.Center -> Alignment.Center
                ClockAlign.End -> Alignment.CenterEnd
            }) {
                LockClock(clockParts, prefs, font)
            }
            Spacer(Modifier.height(if (prefs.clockVertical) 8.dp else 12.dp))
            when (prefs.belowClockWidget) {
                "WEATHER" -> WeatherPlaceholder()
                "BATTERY" -> if (prefs.showBattery) BatteryPill(battery.first, battery.second) else Unit
                else -> Unit
            }
            if (prefs.belowClockWidget != "NONE") Spacer(Modifier.height(10.dp))
            if (prefs.showMedia && media != null) {
                MediaPanel(media)
                Spacer(Modifier.height(10.dp))
            }
            if (prefs.showNotifications) {
                NotificationStack(notifications.take(prefs.notificationLimit.coerceIn(1, 6)))
            }
            Spacer(Modifier.weight(1f))
            if (prefs.showShortcuts) {
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    BottomShortcut(prefs.left, torchOn, actions)
                    if (prefs.showUnlockRing) UnlockHint() else Spacer(Modifier.width(90.dp))
                    BottomShortcut(prefs.right, torchOn, actions)
                }
            } else {
                if (prefs.showUnlockRing) UnlockHint()
                Spacer(Modifier.height(12.dp))
            }
        }
        Text("Customize", modifier = Modifier.align(Alignment.TopEnd).padding(top = 40.dp, end = 14.dp).background(Color.White.copy(.18f), RoundedCornerShape(18.dp)).clickable { showCustomizer = true }.padding(horizontal = 12.dp, vertical = 8.dp), color = Color.White, fontSize = 11.sp)
        if (showCustomizer) LockScreenCustomizerNew(onDismiss = { showCustomizer = false }, onWallpaper = actions.pickWallpaper)
    }
}

@Composable
private fun WeatherPlaceholder() {
    // Weather data is not yet connected; this is a selectable placeholder slot, not a live forecast.
    Row(
        Modifier.background(Color.White.copy(alpha = .12f), RoundedCornerShape(18.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.WbSunny, null, tint = Color.White, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(7.dp))
        Text("Weather", color = Color.White.copy(alpha = .8f), fontSize = 12.sp)
    }
}

@Composable
private fun MediaPanel(item: MediaItem) {
    var now by remember(item.key) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(item.key, item.playing) {
        while (item.playing) { now = SystemClock.elapsedRealtime(); delay(1000L) }
    }
    val position = item.positionAt(now).coerceAtLeast(0L)
    val duration = item.duration.coerceAtLeast(0L)
    val fraction = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val elapsedText = mediaTime(position)
    val durationText = mediaTime(duration)
    Row(
        Modifier.fillMaxWidth().background(Color.White.copy(alpha = .19f), RoundedCornerShape(23.dp)).clickable { runCatching { item.openIntent?.send() } }.padding(13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (item.art != null) Image(item.art, null, Modifier.size(58.dp).background(Color.Black.copy(alpha = .2f), RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
        else Box(Modifier.size(58.dp).background(Color.White.copy(alpha = .15f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { Text("♫", color = Color.White, fontSize = 24.sp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(item.title.ifBlank { "Now playing" }, color = Color.White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(item.artist.ifBlank { item.pkg }, color = Color.White.copy(alpha = .75f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Box(Modifier.fillMaxWidth().height(3.dp).background(Color.White.copy(alpha = .25f), CircleShape)) {
                Box(Modifier.fillMaxWidth(fraction).height(3.dp).background(Color.White.copy(alpha = .9f), CircleShape))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(elapsedText, color = Color.White.copy(alpha = .62f), fontSize = 9.sp)
                Text(durationText, color = Color.White.copy(alpha = .62f), fontSize = 9.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(23.dp).clickable { MediaRepo.command(item.token, MediaRepo.Cmd.PREV) })
                Icon(if (item.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (item.playing) "Pause" else "Play", tint = Color.White, modifier = Modifier.size(28.dp).clickable { MediaRepo.command(item.token, if (item.playing) MediaRepo.Cmd.PAUSE else MediaRepo.Cmd.PLAY) })
                Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(23.dp).clickable { MediaRepo.command(item.token, MediaRepo.Cmd.NEXT) })
            }
        }
    }
}

private fun mediaTime(milliseconds: Long): String {
    val seconds = (milliseconds / 1000L).coerceAtLeast(0L)
    return String.format(Locale.getDefault(), "%d:%02d", seconds / 60L, seconds % 60L)
}

@Composable
private fun NotificationStack(items: List<NotifItem>) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        items.forEach { item ->
            Row(
                Modifier.fillMaxWidth().background(Color.White.copy(alpha = .18f), RoundedCornerShape(19.dp))
                    .clickable { runCatching { item.contentIntent?.send() } }.padding(horizontal = 13.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (item.appIcon != null) Image(item.appIcon, null, Modifier.size(28.dp))
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.header.ifBlank { "Notification" }, color = Color.White.copy(alpha = .68f), fontSize = 10.sp, maxLines = 1)
                    Text(item.title, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (item.text.isNotBlank()) Text(item.text, color = Color.White.copy(alpha = .83f), fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(item.time)), color = Color.White.copy(alpha = .6f), fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun BottomShortcut(shortcut: LockShortcut, torchOn: Boolean, actions: LockActions) {
    val enabled = shortcut != LockShortcut.None
    val icon = when (shortcut) { LockShortcut.Flashlight -> Icons.Rounded.FlashlightOn; LockShortcut.Camera -> Icons.Rounded.CameraAlt; LockShortcut.None -> Icons.Rounded.CameraAlt }
    Box(Modifier.size(52.dp).background(Color.White.copy(alpha = if (torchOn && shortcut == LockShortcut.Flashlight) .34f else .2f), RoundedCornerShape(50)).clickable(enabled = enabled) {
        when (shortcut) { LockShortcut.Flashlight -> actions.toggleTorch(); LockShortcut.Camera -> actions.openCamera(); LockShortcut.None -> Unit }
    }, contentAlignment = Alignment.Center) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(23.dp)) }
}

@Composable
private fun UnlockHint() {
    Text("Swipe up to unlock", color = Color.White.copy(alpha = .65f), fontSize = 11.sp)
}
