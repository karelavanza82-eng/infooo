package com.hoisly.launcher.lockscreen

import com.hoisly.launcher.ui.shape.iosCorner
import com.hoisly.launcher.ui.widgets.lockInk
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Airplay
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material3.Icon
import com.hoisly.launcher.ui.theme.Text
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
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
import com.hoisly.launcher.ui.widgets.LOCK_SHORTCUT_COLOR_ID
import com.hoisly.launcher.ui.widgets.LOCK_WIDGET_COLOR_ID
import com.hoisly.launcher.ui.widgets.WidgetColors
import kotlinx.coroutines.delay

/** Inter Bold — the music widget font of the KLCK preset. */
private val InterBold = FontFamily(Font(R.font.sfui_text_bold, FontWeight.Bold))

/** SF (San Francisco) text faces: the lock-screen accessory widgets on iOS are set in SF, not in Roboto/Inter. */
internal val LockSfBold = FontFamily(Font(R.font.sfui_text_bold, FontWeight.Bold))
internal val LockSfMedium = FontFamily(Font(R.font.sfui_text_bold, FontWeight.Bold))
private val LockSfRegular = FontFamily(Font(R.font.sfui_text_bold, FontWeight.Bold))

/** The iPhone silhouette used by the iOS "Batteries" widget (rounded body + Dynamic Island), drawn as vectors. */
@Composable
internal fun IPhoneGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width * 0.58f
        val h = size.height * 0.94f
        val left = (size.width - w) / 2f
        val top = (size.height - h) / 2f
        val stroke = size.width * 0.085f
        drawRoundRect(
            color, Offset(left + stroke / 2, top + stroke / 2), Size(w - stroke, h - stroke),
            androidx.compose.ui.geometry.CornerRadius(w * 0.26f), style = Stroke(stroke),
        )
        val iw = w * 0.36f
        drawRoundRect(
            color, Offset(left + (w - iw) / 2f, top + h * 0.075f), Size(iw, h * 0.05f),
            androidx.compose.ui.geometry.CornerRadius(h * 0.03f),
        )
    }
}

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
            else -> com.hoisly.launcher.ui.icon.LockInk.color
        }
        Box(Modifier.size(50.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(50.dp)) {
                val w = 5.5.dp.toPx()
                val inset = w / 2f
                val arcSize = Size(size.width - w, size.height - w)
                drawArc(com.hoisly.launcher.ui.icon.LockInk.color.copy(alpha = 0.22f), 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(w))
                drawArc(ringColor, -90f, 360f * fraction, false, Offset(inset, inset), arcSize, style = Stroke(w, cap = StrokeCap.Round))
            }
            IPhoneGlyph(com.hoisly.launcher.ui.icon.LockInk.color, Modifier.size(30.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                name, color = com.hoisly.launcher.ui.icon.LockInk.color.copy(alpha = 0.78f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = LockSfMedium, fontSize = 17.sp),
            )
            Text(
                if (level < 0) "—" else "$level%", color = com.hoisly.launcher.ui.icon.LockInk.color, maxLines = 1,
                style = TextStyle(fontFamily = LockSfBold, fontSize = 27.sp, lineHeight = 28.sp),
            )
        }
    }
}

// ---------------------------------------------------------------- music ("WG Music2")

/** The preset's glass music widget: cover, title/artist, app note icon, progress with times, transport. */
@Composable
fun LockMusicWidget(item: MediaItem, modifier: Modifier = Modifier, onArtClick: (() -> Unit)? = null, artAlpha: Float = 1f, onArtBounds: ((androidx.compose.ui.geometry.Rect) -> Unit)? = null) {
    var now by remember(item.key) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(item.key, item.playing) {
        while (item.playing) { now = SystemClock.elapsedRealtime(); delay(1000L) }
    }
    val duration = item.duration.coerceAtLeast(0L)
    val position = item.positionAt(now).coerceIn(0L, if (duration > 0) duration else Long.MAX_VALUE)
    val fraction = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val shape = RoundedCornerShape(32.dp)
    // Video layout, full width: row 1 = artwork + title/artist + level bars, row 2 = elapsed / seek bar /
    // total, row 3 = star, previous, play-pause, next, route. All transport buttons are real MediaSession actions.
    Column(
        modifier.fillMaxWidth()
            .wallpaperGlass(shape, tint = Color.Black.copy(alpha = 0.10f), border = Color.White.copy(alpha = 0.34f))
            .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(64.dp).onGloballyPositioned { onArtBounds?.invoke(it.boundsInRoot()) }
                    .graphicsLayer { alpha = artAlpha }.clip(iosCorner(14.dp))
                    .background(Color.White.copy(alpha = 0.16f))
                    .clickable(enabled = onArtClick != null) { onArtClick?.invoke() },
                contentAlignment = Alignment.Center,
            ) {
                val art = item.art
                if (art != null) Image(art, null, Modifier.size(64.dp), contentScale = ContentScale.Crop)
                else Image(painterResource(R.drawable.lock_ic_music), null, Modifier.size(28.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(item.title.ifBlank { "Now Playing" }, color = com.hoisly.launcher.ui.icon.LockInk.color, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = LockSfBold, fontSize = 20.sp, fontWeight = FontWeight.SemiBold))
                Spacer(Modifier.height(2.dp))
                Text(item.artist.ifBlank { item.pkg }, color = com.hoisly.launcher.ui.icon.LockInk.color.copy(alpha = 0.62f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = LockSfRegular, fontSize = 17.sp))
            }
            Spacer(Modifier.width(8.dp))
            // Level bars at the right edge of row 1, like the reference.
            Row(Modifier.height(18.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                val bars = if (item.playing) listOf(6, 14, 18, 10, 15) else listOf(4, 4, 4, 4, 4)
                bars.forEach { h -> Box(Modifier.width(3.dp).height(h.dp).clip(CircleShape).background(com.hoisly.launcher.ui.icon.LockInk.color.copy(alpha = 0.92f))) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(mediaTime(position), color = com.hoisly.launcher.ui.icon.LockInk.color.copy(alpha = 0.72f), fontSize = 15.sp)
            Box(Modifier.weight(1f).padding(horizontal = 12.dp).height(6.dp).clip(CircleShape).background(com.hoisly.launcher.ui.icon.LockInk.color.copy(alpha = 0.26f))) {
                Box(Modifier.fillMaxWidth(fraction).height(6.dp).clip(CircleShape).background(com.hoisly.launcher.ui.icon.LockInk.color.copy(alpha = 0.96f)))
            }
            Text("-" + mediaTime((duration - position).coerceAtLeast(0L)), color = com.hoisly.launcher.ui.icon.LockInk.color.copy(alpha = 0.72f), fontSize = 15.sp)
        }
        Spacer(Modifier.height(6.dp))
        // Same as the reference: transport centred (previous, play/pause, next), output route at the right edge.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.size(56.dp))
            Transport(Icons.Rounded.FastRewind, 38.dp, dim = true) { MediaRepo.command(item.token, MediaRepo.Cmd.PREV) }
            Transport(if (item.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, 52.dp) {
                MediaRepo.command(item.token, if (item.playing) MediaRepo.Cmd.PAUSE else MediaRepo.Cmd.PLAY)
            }
            Transport(Icons.Rounded.FastForward, 38.dp) { MediaRepo.command(item.token, MediaRepo.Cmd.NEXT) }
            Transport(Icons.Rounded.BluetoothAudio, 26.dp, dim = true) { }
        }
    }
}

@Composable
private fun Transport(icon: androidx.compose.ui.graphics.vector.ImageVector, size: androidx.compose.ui.unit.Dp, dim: Boolean = false, onClick: () -> Unit) {
    Box(Modifier.size(56.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = com.hoisly.launcher.ui.icon.LockInk.color.copy(alpha = if (dim) 0.6f else 1f), modifier = Modifier.size(size))
    }
}

// ---------------------------------------------------------------- bottom widgets (iOS lock-screen widgets)

// ---------------------------------------------------------------- bottom controls

/**
 * Bottom of the preset: the battery widget (above the flashlight) and the Spotify / TikTok shortcuts (above the
 * camera), then flashlight, "● N Notification" and camera, then the home bar. Unlock is by swiping up, as on iOS.
 */
@Composable
fun LockBottomControls(
    notificationCount: Int,
    torchOn: Boolean,
    batteryLevel: Int,
    charging: Boolean,
    onTorch: () -> Unit,
    onCamera: () -> Unit,
    onNotifications: () -> Unit,
    onOpenApp: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
    shortcutApp1: String = "",
    shortcutApp2: String = "",
    showBattery: Boolean = true,
    /** Spotify / TikTok (or custom) shortcut logos; false hides them (Notification Center while music plays). */
    showShortcuts: Boolean = true,
    /** info (default battery strip) or one of the round ring widgets, see [LockRingWidget]. */
    widgetKind: String = "info",
    /** True while the lock screen is being edited: an empty widget slot then shows a + so a widget can be put back. */
    editing: Boolean = false,
    /** Double tap on the home bar: opens the lock-screen edit mode. */
    onHomeBarDoubleTap: () -> Unit = {},
    /** Where the widget (left) and the shortcut / hello widget (right) are on screen, for the edit-mode frames. */
    onWidgetsBounds: (Rect) -> Unit = {},
    onShortcutsBounds: (Rect) -> Unit = {},
    /** Hoisly 1 only: the widget slots above the flashlight / camera row. Nothing is drawn until a slot was added in edit mode. */
    showWidgetSlots: Boolean = false,
    onSlotsBounds: (List<Rect>) -> Unit = {},
    center: @Composable () -> Unit = {},
    /** Lock screen only: flashlight / camera can be removed in the editor. */
    removable: Boolean = false,
    onShortcut: (android.content.Intent) -> Unit = {},
) {
    val context = LocalContext.current
    remember(context) { LockShortcutEdit.load(context) }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (showWidgetSlots) LockWidgetSlots(editing, onSlotsBounds, Modifier.padding(horizontal = 22.dp), onOpenApp = onOpenApp)
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 26.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(60.dp).onGloballyPositioned { if (removable) LockShortcutEdit.torchRect = it.boundsInRoot() }) {
                val custom = ShortcutIcons.firstOrNull { removable && it.first == LockShortcutEdit.torchIcon }
                if (removable && LockShortcutEdit.torchHidden) Unit
                else if (custom == null) RoundGlassButton(R.drawable.lock_ic_flashlight, lit = torchOn, onClick = onTorch, size = 60.dp)
                else RoundGlassButton(custom.second, lit = false, onClick = { onShortcut(shortcutIntent(custom.first)) }, size = 60.dp, glyph = 28.dp)
            }
            Box(Modifier.weight(1f).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) { center() }
            Box(Modifier.size(60.dp).onGloballyPositioned { if (removable) LockShortcutEdit.cameraRect = it.boundsInRoot() }) {
                val custom = ShortcutIcons.firstOrNull { removable && it.first == LockShortcutEdit.cameraIcon }
                if (removable && LockShortcutEdit.cameraHidden) Unit
                else if (custom == null) RoundGlassButton(R.drawable.lock_ic_camera, lit = false, onClick = onCamera, size = 60.dp)
                else RoundGlassButton(custom.second, lit = false, onClick = { onShortcut(shortcutIntent(custom.first)) }, size = 60.dp, glyph = 28.dp)
            }
        }
        Spacer(Modifier.height(5.dp))
        // The bar is only 5 dp thick, so the double tap is caught on a taller strip around it (same total height as before).
        Box(
            Modifier.width(220.dp).height(20.dp).pointerInput(Unit) { detectTapGestures(onDoubleTap = { onHomeBarDoubleTap() }) },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.width(120.dp).height(5.dp).clip(CircleShape).background(com.hoisly.launcher.ui.icon.LockInk.color))
        }
    }
}

/**
 * Glass of the bottom row (flashlight, music capsule, camera). Plain black at low alpha over the blurred wallpaper: it only
 * deepens the wallpaper's OWN colour (no foreign hue), so it never reads as white-on-white, and the edge is kept thin.
 */
internal val LockCapsuleTint = Color.Black.copy(alpha = 0.58f)
internal val LockCapsuleBorder = Color.White.copy(alpha = 0.07f)

@Composable
internal fun RoundGlassButton(icon: Int, lit: Boolean, onClick: () -> Unit, size: androidx.compose.ui.unit.Dp = 52.dp, glyph: androidx.compose.ui.unit.Dp = size * 1.35f) {
    Box(
        Modifier.size(size)
            // Keep the shortcut disc dark/translucent so the white camera/flashlight glyphs
            // remain clearly visible even on a pale wallpaper.
            .wallpaperGlass(
                CircleShape,
                tint = if (lit) Color.Black.copy(alpha = 0.48f) else LockCapsuleTint, // same glass tint as the music capsule
                border = LockCapsuleBorder,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painterResource(icon), null, Modifier.requiredSize(glyph), // preset: icon bitmap 1.4× the circle, clipped by it
            colorFilter = if (lit) androidx.compose.ui.graphics.ColorFilter.tint(Color(0xFFFFD76A)) else if (com.hoisly.launcher.ui.icon.LockInk.dark) androidx.compose.ui.graphics.ColorFilter.tint(Color.Black) else null,
        )
    }
}
