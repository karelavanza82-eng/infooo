package com.hoisly.launcher.lockscreen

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
private val InterBold = FontFamily(Font(R.font.inter_bold, FontWeight.Bold))

/** SF (San Francisco) text faces: the lock-screen accessory widgets on iOS are set in SF, not in Roboto/Inter. */
internal val LockSfBold = FontFamily(Font(R.font.ios_sf_bold, FontWeight.Bold))
internal val LockSfMedium = FontFamily(Font(R.font.ios_sf_medium, FontWeight.Medium))
private val LockSfRegular = FontFamily(Font(R.font.ios_sf_regular, FontWeight.Normal))

/** The iPhone silhouette used by the iOS "Batteries" widget (rounded body + Dynamic Island), drawn as vectors. */
@Composable
private fun IPhoneGlyph(color: Color, modifier: Modifier = Modifier) {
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
            IPhoneGlyph(Color.White, Modifier.size(20.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                name, color = Color.White.copy(alpha = 0.78f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = LockSfMedium, fontSize = 13.sp),
            )
            Text(
                if (level < 0) "—" else "$level%", color = Color.White, maxLines = 1,
                style = TextStyle(fontFamily = LockSfBold, fontSize = 21.sp, lineHeight = 22.sp),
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
                    .graphicsLayer { alpha = artAlpha }.clip(RoundedCornerShape(14.dp))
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
                Text(item.title.ifBlank { "Now Playing" }, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = LockSfBold, fontSize = 20.sp, fontWeight = FontWeight.SemiBold))
                Spacer(Modifier.height(2.dp))
                Text(item.artist.ifBlank { item.pkg }, color = Color.White.copy(alpha = 0.62f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = LockSfRegular, fontSize = 17.sp))
            }
            Spacer(Modifier.width(8.dp))
            // Level bars at the right edge of row 1, like the reference.
            Row(Modifier.height(18.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                val bars = if (item.playing) listOf(6, 14, 18, 10, 15) else listOf(4, 4, 4, 4, 4)
                bars.forEach { h -> Box(Modifier.width(3.dp).height(h.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.92f))) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(mediaTime(position), color = Color.White.copy(alpha = 0.72f), fontSize = 15.sp)
            Box(Modifier.weight(1f).padding(horizontal = 12.dp).height(6.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.26f))) {
                Box(Modifier.fillMaxWidth(fraction).height(6.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.96f)))
            }
            Text("-" + mediaTime((duration - position).coerceAtLeast(0L)), color = Color.White.copy(alpha = 0.72f), fontSize = 15.sp)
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
        Icon(icon, null, tint = Color.White.copy(alpha = if (dim) 0.6f else 1f), modifier = Modifier.size(size))
    }
}

// ---------------------------------------------------------------- bottom widgets (iOS lock-screen widgets)

/** Packages of the app shortcuts above the camera; the first one that is installed is opened. */
private val SPOTIFY_PACKAGES = listOf("com.spotify.music")
private val TIKTOK_PACKAGES = listOf("com.ss.android.ugc.trill", "com.zhiliaoapp.musically")

/**
 * The iOS "33 % / Anita's iPhone" lock-screen widget: battery icon and percent, the phone's name and a
 * thin bar that fills with the charge. Text only, no card, like the iOS lock-screen accessory widgets.
 */
@Composable
fun LockBatteryStrip(
    level: Int,
    charging: Boolean,
    modifier: Modifier = Modifier,
    colorId: String = LOCK_WIDGET_COLOR_ID,
    defaultInk: Color = Color.White,
) {
    val context = LocalContext.current
    val ink = lockInk(colorId) ?: defaultInk
    val name = remember { deviceTypeName(context) }
    val fraction = if (level < 0) 0f else (level / 100f).coerceIn(0f, 1f)
    val fill = when {
        charging -> Color(0xFF4CD964)
        level in 0..19 -> Color(0xFFFF453A)
        else -> ink
    }
    Column(modifier.width(112.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IPhoneGlyph(ink, Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                if (level < 0) "—" else "$level%", color = ink, maxLines = 1,
                style = TextStyle(fontFamily = LockSfMedium, fontSize = 20.sp, lineHeight = 22.sp, letterSpacing = (-0.3).sp),
            )
        }
        Text(
            name, color = ink.copy(alpha = 0.92f), maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = LockSfMedium, fontSize = 17.sp, lineHeight = 21.sp, letterSpacing = (-0.3).sp),
        )
        Spacer(Modifier.height(7.dp))
        Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(ink.copy(alpha = 0.28f))) {
            Box(Modifier.fillMaxWidth(fraction).height(6.dp).clip(CircleShape).background(fill))
        }
    }
}


/**
 * Round lock-screen widgets (iOS "circular" accessory style): a ring with a value in the middle.
 * [kind]: ring_battery (charge), ring_storage (used internal storage), ring_day (how much of today has passed).
 */
@Composable
fun LockRingWidget(
    kind: String,
    level: Int,
    charging: Boolean,
    modifier: Modifier = Modifier,
    colorId: String = LOCK_WIDGET_COLOR_ID,
    defaultInk: Color = Color.White,
    /** False (gallery pictures): a plain translucent disc instead of the wallpaper glass. */
    glass: Boolean = true,
) {
    val ink = lockInk(colorId) ?: defaultInk
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(kind) { while (true) { now = System.currentTimeMillis(); delay(30_000L) } }
    val (fraction, label) = remember(kind, level, now) {
        when (kind) {
            "ring_storage" -> {
                val st = runCatching { android.os.StatFs(android.os.Environment.getDataDirectory().path) }.getOrNull()
                val f = if (st == null || st.blockCountLong <= 0L) 0f else 1f - st.availableBlocksLong.toFloat() / st.blockCountLong
                f.coerceIn(0f, 1f) to "Disk"
            }
            "ring_day" -> {
                val c = java.util.Calendar.getInstance().apply { timeInMillis = now }
                val minutes = c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE)
                (minutes / 1440f).coerceIn(0f, 1f) to "Hari"
            }
            else -> (if (level < 0) 0f else level / 100f) to (if (charging) "Cas" else "Baterai")
        }
    }
    val ringColor = if (kind == "ring_battery" && charging) Color(0xFF4CD964) else ink
    val disc = if (glass) Modifier.wallpaperGlass(CircleShape, tint = Color.Black.copy(alpha = 0.18f), border = Color.White.copy(alpha = 0.20f))
    else Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.16f))
    Box(modifier.size(64.dp).then(disc), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(58.dp)) {
            val w = 4.dp.toPx()
            val inset = w / 2f
            val arcSize = Size(size.width - w, size.height - w)
            drawArc(ink.copy(alpha = 0.22f), 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(w))
            drawArc(ringColor, -90f, 360f * fraction, false, Offset(inset, inset), arcSize, style = Stroke(w, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${(fraction * 100).toInt()}", color = ink, style = TextStyle(fontFamily = LockSfBold, fontSize = 19.sp, lineHeight = 20.sp))
            Text(label, color = ink.copy(alpha = 0.8f), style = TextStyle(fontFamily = LockSfMedium, fontSize = 9.sp, lineHeight = 10.sp))
        }
    }
}

/**
 * The Spotify and TikTok shortcuts (iOS "app" lock-screen controls). They sit on the same global glass as the
 * flashlight and camera buttons, so they are blurred in Frosted mode and a lens in Liquid mode.
 * Tapping one asks to unlock, then opens that app.
 */
@Composable
fun LockAppShortcuts(
    onOpen: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
    app1: String = "",
    app2: String = "",
    /** Space between the two logos. */
    gap: androidx.compose.ui.unit.Dp = 12.dp,
) {
    val ink = lockInk(LOCK_SHORTCUT_COLOR_ID)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
        if (app1.isBlank()) AppGlassButton(R.drawable.lock_ic_spotify, ink) { onOpen(SPOTIFY_PACKAGES) }
        else LockCustomAppButton(app1, 34.dp) { onOpen(listOf(app1)) }
        if (app2.isBlank()) AppGlassButton(R.drawable.lock_ic_tiktok, ink) { onOpen(TIKTOK_PACKAGES) }
        else LockCustomAppButton(app2, 34.dp) { onOpen(listOf(app2)) }
    }
}

/** App logo without a circle (see [LockAppLogo]): flat white in Frosted mode, a liquid-glass logo in Liquid mode. */
@Composable
private fun AppGlassButton(glyph: Int, ink: Color?, onClick: () -> Unit) {
    LockAppLogo(glyph, height = 34.dp, onClick = onClick, tintColor = ink)
}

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
    showHello: Boolean = false,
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
    center: @Composable () -> Unit = {},
) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 22.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom,
        ) {
            if (showBattery) LockSideWidget(
                widgetKind, batteryLevel, charging, editing,
                Modifier.onGloballyPositioned { onWidgetsBounds(it.boundsInRoot()) },
            ) else Spacer(Modifier)
            if (showHello) LockHelloWidget(
                Modifier.padding(end = 4.dp, bottom = 2.dp).onGloballyPositioned { onShortcutsBounds(it.boundsInRoot()) },
                color = lockInk(LOCK_SHORTCUT_COLOR_ID) ?: Color.White,
            )
            else if (showShortcuts) LockAppShortcuts(
                onOpenApp,
                modifier = Modifier.onGloballyPositioned { onShortcutsBounds(it.boundsInRoot()) },
                app1 = shortcutApp1, app2 = shortcutApp2,
            )
            else Spacer(Modifier)
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundGlassButton(R.drawable.lock_ic_flashlight, lit = torchOn, onClick = onTorch)
            Box(Modifier.weight(1f).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) { center() }
            RoundGlassButton(R.drawable.lock_ic_camera, lit = false, onClick = onCamera)
        }
        Spacer(Modifier.height(5.dp))
        // The bar is only 5 dp thick, so the double tap is caught on a taller strip around it (same total height as before).
        Box(
            Modifier.width(220.dp).height(20.dp).pointerInput(Unit) { detectTapGestures(onDoubleTap = { onHomeBarDoubleTap() }) },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.width(120.dp).height(5.dp).clip(CircleShape).background(Color.White))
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
internal fun RoundGlassButton(icon: Int, lit: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(52.dp)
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
            painterResource(icon), null, Modifier.requiredSize(70.dp), // preset: icon bitmap 1.4× the circle, clipped by it
            colorFilter = if (lit) androidx.compose.ui.graphics.ColorFilter.tint(Color(0xFFFFD76A)) else null,
        )
    }
}
