package com.hoisly.launcher.controlcenter

import com.hoisly.launcher.ui.aurora.AuroraSlider
import com.hoisly.launcher.ui.aurora.AuroraSwitch
import androidx.compose.foundation.shape.CornerSize
import com.hoisly.launcher.ui.shape.IosShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.border
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.heightIn
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import com.hoisly.launcher.ui.settings.GlassSwitch
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.hoisly.launcher.ui.glass.GlassProfile
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.layout.ContentScale
import android.media.session.PlaybackState
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** What a tile hands to the zoom panel when it is long-pressed. */
class TileZoomSpec(
    val tile: TileUi,
    val onToggle: () -> Unit,
    val onSystem: () -> Unit,
)

/** Everything that can zoom: a normal tile, the two sliders, or the media player. */
enum class ZoomKind { Tile, Brightness, Volume, Media }

/** One open zoom: what it shows, where it sits on screen (to grow from) and its actions. */
class TileZoomRequest(
    val kind: ZoomKind,
    val origin: Rect,
    val spec: TileZoomSpec? = null,
    val media: MediaItem? = null,
    val host: ShadeService? = null,
)

/** Shared by the shade: tiles, sliders and the player call [open]..., [TileZoomOverlay] draws it. */
class TileZoomState {
    var request by mutableStateOf<TileZoomRequest?>(null)
    fun open(spec: TileZoomSpec, origin: Rect) { request = TileZoomRequest(ZoomKind.Tile, origin, spec = spec) }
    fun openBrightness(origin: Rect) { request = TileZoomRequest(ZoomKind.Brightness, origin) }
    fun openVolume(origin: Rect) { request = TileZoomRequest(ZoomKind.Volume, origin) }
    fun openMedia(item: MediaItem?, host: ShadeService?, origin: Rect) { request = TileZoomRequest(ZoomKind.Media, origin, media = item, host = host) }
    fun close() { request = null }
}

val LocalTileZoom = staticCompositionLocalOf<TileZoomState?> { null }

/**
 * The zoom panel: it grows out of the long-pressed control into its own card, with a glass that follows the
 * Hoisly setting (Liquid -> liquid glass, Frosted -> frosted blur) because it uses the shared [glass] modifier.
 * Every control gets one: tiles (Bluetooth lists paired devices, the torch has strength, the rest a big switch and
 * a link to their settings), the brightness and volume sliders (a big vertical slider) and the media player.
 */
@Composable
fun TileZoomOverlay(state: TileZoomState) {
    val req = state.request ?: return
    val spec = req.spec
    val tile = spec?.tile
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val progress = remember(req) { Animatable(0f) }
    LaunchedEffect(req) { progress.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 380f)) }
    var activeOverride by remember(req) { mutableStateOf<Boolean?>(null) }
    val active = activeOverride ?: tile?.active ?: false

    // Wi-Fi dan Bluetooth: menu daftar kecil di dekat kapsulnya, seperti video referensi.
    if (spec != null && tile != null && (tile.id == "wifi" || tile.id == "bt")) {
        RadioMenu(state, req.origin, spec, tile)
        return
    }

    val scope = rememberCoroutineScope()
    var closing by remember(req) { mutableStateOf(false) }
    // Menetes balik ke tombol asalnya dulu, baru ditutup.
    fun dismiss(then: () -> Unit = {}) {
        if (closing) return
        closing = true
        scope.launch {
            progress.animateTo(0f, spring(dampingRatio = 1f, stiffness = 500f))
            then()
            state.close()
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val screenW = with(density) { maxWidth.toPx() }
        val screenH = with(density) { maxHeight.toPx() }
        val torch = req.kind == ZoomKind.Tile && tile?.id == "flashlight"
        val narrow = req.kind == ZoomKind.Brightness || req.kind == ZoomKind.Volume || torch
        val menu = req.kind == ZoomKind.Tile && !torch
        val wide = req.kind == ZoomKind.Media && screenW > screenH
        val cardW = if (wide) minOf(screenW * 0.8f, with(density) { 620.dp.toPx() }) else minOf(screenW * if (narrow) 0.72f else if (menu) 0.72f else 0.88f, with(density) { (if (narrow) 320.dp else if (menu) 280.dp else 360.dp).toPx() })
        val wantedH = when (req.kind) {
            ZoomKind.Brightness, ZoomKind.Volume -> 430.dp
            ZoomKind.Media -> 580.dp   // the big (tall) music tile: artwork, title, seek bar, transport, volume
            ZoomKind.Tile -> if (torch) 430.dp else if (tile?.stateless == true) 176.dp else 140.dp
        }
        val cardH = with(density) { wantedH.toPx() }.coerceAtMost(screenH * if (wide) 0.78f else 0.85f)
        val left = (screenW - cardW) / 2f
        val top = (screenH - cardH) / 2f
        val o = req.origin
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }
                .background(Color.Black.copy(alpha = 0.42f))
                .pointerInput(req) { detectTapGestures { dismiss() } },
        )
        // Tetesan air: mulai sebesar tombol, melar jadi panel dan sedikit membal. Kacanya sama dengan tombol CC.
        val cardShape = IosShape(34.dp)
        Box(
            Modifier
                .layout { measurable, constraints ->
                    val p = progress.value
                    val w = lerpF(o.width, cardW, p).roundToInt().coerceAtLeast(1)
                    val h = lerpF(o.height, cardH, p).roundToInt().coerceAtLeast(1)
                    val child = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(w, h))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        child.place(lerpF(o.left, left, p).roundToInt(), lerpF(o.top, top, p).roundToInt())
                    }
                }
                .then(
                    if (narrow) Modifier
                    else Modifier
                        .graphicsLayer {
                            val p = progress.value.coerceIn(0f, 1f)
                            shape = IosShape(CornerSize(lerpF(minOf(size.width, size.height) / 2f, 34.dp.toPx(), p)))
                            clip = true
                        }
                        .glass(cardShape, G.fill, GlassProfile.Button)
                        .glassShine(cardShape, 1f),
                )
                .pointerInput(Unit) { detectTapGestures { } },
        ) {
            Column(
                Modifier.fillMaxSize().padding(if (narrow) 0.dp else if (menu) 16.dp else 22.dp).graphicsLayer {
                    val p = progress.value.coerceIn(0f, 1f)
                    alpha = ((p - 0.25f) / 0.75f).coerceIn(0f, 1f)
                    scaleY = 1f + (1f - p) * 0.22f
                    scaleX = 1f - (1f - p) * 0.08f
                    val blur = (1f - p) * 14.dp.toPx()
                    renderEffect = if (blur > 0.5f) androidx.compose.ui.graphics.BlurEffect(blur, blur) else null
                },
                verticalArrangement = Arrangement.spacedBy(if (menu) 4.dp else 14.dp),
            ) {
                when (req.kind) {
                    ZoomKind.Brightness -> BrightnessBody(ctx)
                    ZoomKind.Volume -> VolumeBody(ctx)
                    ZoomKind.Media -> {
                        // The big music tile (the one the old music page used to show). Works with nothing playing too.
                        // Provided null so a long-press inside cannot open another zoom.
                        // The player is LIVE: req.media is only the item at the moment of the long press, so it is looked up
                        // again in the repo on every change. Without this play/pause, the seek position and the lyrics froze at
                        // that moment and only caught up after leaving the zoom.
                        val liveItems by MediaRepo.items.collectAsState()
                        val opened = req.media
                        val live = liveItems.firstOrNull { opened != null && it.key == opened.key }
                            ?: liveItems.firstOrNull { opened != null && it.token == opened.token }
                            ?: liveItems.firstOrNull()
                            ?: opened
                        androidx.compose.runtime.CompositionLocalProvider(LocalTileZoom provides null) {
                            if (wide) WideMediaContent(live, req.host, false, Modifier.fillMaxSize())
                            else TallMediaContent(live, Modifier.fillMaxSize())
                        }
                    }
                    ZoomKind.Tile -> if (spec != null && tile != null) {
                        if (torch) {
                            TorchBody(ctx, active)
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier.size(44.dp).glass(CircleShape, G.fillDeep, GlassProfile.Button),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(tileIcon(tile), null, tint = if (active && !tile.stateless) connAccent(tile.id) else Color.White, modifier = Modifier.size(24.dp))
                                }
                                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                    Text(tile.label, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Text(
                                        if (tile.stateless) "Pintasan" else if (active) "Aktif" else "Nonaktif",
                                        color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp,
                                    )
                                }
                                if (!tile.stateless) {
                                    AuroraSwitch(checked = active, onCheckedChange = { if (it != active) { spec.onToggle(); activeOverride = it } })
                                }
                            }
                            if (tile.stateless) {
                                ListRow(tileActionLabel(tile, active)) { dismiss(spec.onToggle) }
                            }
                            ListRow("Pengaturan") { dismiss(spec.onSystem) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoomPillButton(label: String, on: Boolean, onClick: () -> Unit) {
    Text(
        label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium,
        modifier = Modifier.fillMaxWidth()
            .glass(IosShape(22.dp), if (on) Color.White.copy(alpha = 0.24f) else G.fillDeep, GlassProfile.Button)
            .clickable(remember { MutableInteractionSource() }, null, onClick = onClick)
            .padding(vertical = 13.dp),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
}

/** Round switch with a label under it (and a small state line): the toggles under the big sliders in the reference video. */
@Composable
private fun ZoomToggle(label: String, on: Boolean, icon: ImageVector, sub: String? = null, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(52.dp).glass(CircleShape, G.fillDeep, GlassProfile.Button)
                .clickable(remember { MutableInteractionSource() }, null, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = if (on) G.blue else Color.White, modifier = Modifier.size(26.dp))
        }
        Text(
            label, color = Color.White, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium, maxLines = 2,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            sub ?: if (on) "On" else "Off", color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp, maxLines = 1,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

/** Big vertical brightness slider with the auto-brightness switch, like the reference video. */
@Composable
private fun ColumnScope.BrightnessBody(ctx: Context) {
    var bright by remember { mutableFloatStateOf(Brightness.read(ctx)) }
    var auto by remember { mutableStateOf(Brightness.isAuto(ctx)) }
    val canWrite = remember { Brightness.canWrite(ctx) }
    VerticalSlider(
        value = bright,
        onValueChange = { bright = it; Brightness.write(ctx, it) },
        icon = Icons.Rounded.WbSunny,
        iconTint = G.yellow,
        onIconClick = { auto = !auto; Brightness.setAuto(ctx, auto) },
        modifier = Modifier.align(Alignment.CenterHorizontally).width(120.dp).weight(1f)
            .glass(IosShape(50), G.fill, GlassProfile.Button),
        fillColor = Color.White.copy(alpha = 0.7f), idleTint = Color.White.copy(alpha = 0.8f),
        heightU = 230f, iconDp = 30f,
    )
    // Like the reference video: three round switches under the big slider.
    val scope = rememberCoroutineScope()
    val darkTile = remember { DarkModeTile() }
    val eyeTile = remember { EyeComfortTile() }
    var dark by remember { mutableStateOf(darkTile.read(ctx).active) }
    var eye by remember { mutableStateOf(eyeTile.read(ctx).active) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        ZoomToggle("Dark Mode", dark, Icons.Rounded.Contrast, modifier = Modifier.weight(1f)) {
            val host = ShadeService.running ?: return@ZoomToggle
            scope.launch { darkTile.click(host); dark = darkTile.read(ctx).active }
        }
        ZoomToggle("Eye Comfort", eye, Icons.Rounded.Visibility, modifier = Modifier.weight(1f)) {
            val host = ShadeService.running ?: return@ZoomToggle
            scope.launch { eyeTile.click(host); eye = eyeTile.read(ctx).active }
        }
        ZoomToggle("Adaptive Brightness", auto, Icons.Rounded.BrightnessAuto, modifier = Modifier.weight(1f)) {
            auto = !auto; Brightness.setAuto(ctx, auto)
        }
    }
    if (!canWrite) {
        Text("Izin ubah pengaturan sistem belum diberikan, slider tidak bisa mengubah kecerahan.", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, lineHeight = 16.sp)
    }
}

/** Big vertical media-volume slider with a mute switch. */
@Composable
private fun ColumnScope.VolumeBody(ctx: Context) {
    var vol by remember { mutableFloatStateOf(MediaVolume.read(ctx)) }
    var muted by remember { mutableStateOf(MediaVolume.isMuted(ctx)) }
    VerticalSlider(
        value = if (muted) 0f else vol,
        onValueChange = { vol = it; muted = false; MediaVolume.write(ctx, it) },
        icon = if (muted || vol == 0f) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
        iconTint = G.cyan,
        onIconClick = { MediaVolume.toggleMute(ctx); muted = MediaVolume.isMuted(ctx) },
        steps = MediaVolume.steps(ctx),
        modifier = Modifier.align(Alignment.CenterHorizontally).width(120.dp).weight(1f)
            .glass(IosShape(50), G.fill, GlassProfile.Button),
        fillColor = Color.White.copy(alpha = 0.7f), idleTint = Color.White.copy(alpha = 0.8f),
        heightU = 230f, iconDp = 30f,
    )
    // Like the reference video: Media Output (opens the system output picker) and Sound Mode (sound -> vibrate -> silent).
    val am = remember { ctx.getSystemService(android.media.AudioManager::class.java) }
    var ringer by remember { mutableStateOf(am.ringerMode) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        ZoomToggle("Media Output", false, Icons.Rounded.Cast, sub = "This Phone", modifier = Modifier.weight(1f)) {
            ShadeService.running?.launch(settingsIntent(android.provider.Settings.Panel.ACTION_VOLUME))
        }
        ZoomToggle(
            modifier = Modifier.weight(1f),
            label = "Sound Mode", on = ringer != android.media.AudioManager.RINGER_MODE_NORMAL,
            icon = when (ringer) {
                android.media.AudioManager.RINGER_MODE_VIBRATE -> Icons.Rounded.Vibration
                android.media.AudioManager.RINGER_MODE_SILENT -> Icons.Rounded.NotificationsOff
                else -> Icons.Rounded.NotificationsActive
            },
            sub = when (ringer) {
                android.media.AudioManager.RINGER_MODE_VIBRATE -> "Vibrate"
                android.media.AudioManager.RINGER_MODE_SILENT -> "Silent"
                else -> "Sound"
            },
        ) {
            val next = when (ringer) {
                android.media.AudioManager.RINGER_MODE_NORMAL -> android.media.AudioManager.RINGER_MODE_VIBRATE
                android.media.AudioManager.RINGER_MODE_VIBRATE -> android.media.AudioManager.RINGER_MODE_SILENT
                else -> android.media.AudioManager.RINGER_MODE_NORMAL
            }
            runCatching { am.ringerMode = next }
            ringer = am.ringerMode
        }
    }
}

/** Large player: artwork, title, seek bar, previous / play / next and the output switcher. */
@Composable
private fun ColumnScope.MediaBody(first: MediaItem, host: ShadeService?) {
    val items by MediaRepo.items.collectAsState()
    val item = items.firstOrNull { it.key == first.key } ?: first
    Box(
        Modifier.align(Alignment.CenterHorizontally).size(190.dp)
            .glass(IosShape(24.dp), G.fillDeep, GlassProfile.Tile),
        contentAlignment = Alignment.Center,
    ) {
        val art = item.art
        if (art != null) Image(art, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Icon(Icons.Rounded.MusicNote, null, tint = G.dim, modifier = Modifier.size(56.dp))
    }
    Text(item.title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.align(Alignment.CenterHorizontally))
    if (item.artist.isNotBlank()) {
        Text(item.artist, color = Color.White.copy(alpha = 0.7f), fontSize = 15.sp, maxLines = 1, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
    SeekBar(item, Color.White, Modifier.fillMaxWidth().height(28.dp)) { ms ->
        MediaRepo.controller(item.token)?.transportControls?.seekTo(ms)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        TransportButton(IosIcons.Backward, 56.dp, 40.dp, item.has(PlaybackState.ACTION_SKIP_TO_PREVIOUS)) {
            MediaRepo.command(item.token, MediaRepo.Cmd.PREV)
        }
        TransportButton(if (item.playing) IosIcons.Pause else IosIcons.Play, 64.dp, 48.dp, true) {
            MediaRepo.command(item.token, if (item.playing) MediaRepo.Cmd.PAUSE else MediaRepo.Cmd.PLAY)
        }
        TransportButton(IosIcons.Forward, 56.dp, 40.dp, item.has(PlaybackState.ACTION_SKIP_TO_NEXT)) {
            MediaRepo.command(item.token, MediaRepo.Cmd.NEXT)
        }
    }
    Box(Modifier.weight(1f))
    ZoomPillButton("Output media", false) { host?.openOutputSwitcher(item.pkg, item.token) }
}

private fun lerpF(a: Float, b: Float, t: Float) = a + (b - a) * t

@Composable
private fun GenericBody(tile: TileUi, active: Boolean, onAction: () -> Unit) {
    Text(tileDescription(tile), color = Color.White.copy(alpha = 0.78f), fontSize = 14.sp, lineHeight = 20.sp)
    Box(
        Modifier.fillMaxWidth()
            .glass(IosShape(22.dp), if (active && !tile.stateless) Color.White.copy(alpha = 0.24f) else G.fillDeep, GlassProfile.Button)
            .clickable(remember { MutableInteractionSource() }, null, onClick = onAction)
            .padding(vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            tileActionLabel(tile, active),
            color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
        )
    }
}

/** iOS-style inset list: one rounded glass block holding rows. */
@Composable
private fun ListPanel(content: @Composable ColumnScope.() -> Unit) {
    val shape = IosShape(22.dp)
    Column(
        Modifier.fillMaxWidth().glass(shape, G.fillDeep, GlassProfile.Tile).glassShine(shape, 0.7f).padding(vertical = 4.dp),
        content = content,
    )
}

@Composable
private fun ListRow(title: String, caption: String? = null, checked: Boolean = false, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(remember { MutableInteractionSource() }, null, onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 15.sp, maxLines = 1)
            if (caption != null) Text(caption, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, maxLines = 1)
        }
        if (checked) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun BluetoothBody(ctx: Context) {
    val devices = remember { pairedBluetoothNames(ctx) }
    ListPanel {
        if (devices.isEmpty()) {
            ListRow("Belum ada perangkat", "Pasangkan perangkat atau beri izin Bluetooth.")
        } else {
            devices.take(6).forEach { ListRow(it, "Tidak tersambung") }
        }
    }
}

@Composable
private fun WifiBody(ctx: Context, current: String?) {
    val networks = rememberWifiNetworks(ctx)
    ListPanel {
        if (!current.isNullOrBlank()) ListRow(current, "Tersambung", checked = true)
        networks.filter { it.first != current }.take(5).forEach { ListRow(it.first, it.second) }
        if (current.isNullOrBlank() && networks.isEmpty()) ListRow("Tidak tersambung", "Aktifkan Wi-Fi atau beri izin lokasi untuk melihat jaringan.")
    }
}

/** Jaringan sekitar sebagai (nama, keterangan). Scan diulang beberapa kali karena hasilnya datang belakangan. */
@Composable
private fun rememberWifiNetworks(ctx: Context): List<Pair<String, String>> {
    var list by remember { mutableStateOf(scanWifi(ctx)) }
    LaunchedEffect(Unit) {
        @Suppress("DEPRECATION")
        runCatching { ctx.applicationContext.getSystemService(android.net.wifi.WifiManager::class.java)?.startScan() }
        repeat(4) {
            kotlinx.coroutines.delay(1200)
            val found = scanWifi(ctx).ifEmpty { shellScanWifi() }
            if (found.isNotEmpty()) list = found
        }
    }
    return list
}

@Suppress("DEPRECATION", "MissingPermission")
private fun scanWifi(ctx: Context): List<Pair<String, String>> = try {
    val wm = ctx.applicationContext.getSystemService(android.net.wifi.WifiManager::class.java)
    wm?.scanResults.orEmpty().sortedByDescending { it.level }
        .filter { !it.SSID.isNullOrBlank() }.distinctBy { it.SSID }
        .map {
            val signal = when { it.level >= -55 -> "Sinyal kuat"; it.level >= -70 -> "Sinyal sedang"; else -> "Sinyal lemah" }
            val lock = if (listOf("WPA", "WEP", "SAE").any { k -> k in it.capabilities }) "Terkunci" else "Terbuka"
            it.SSID to "$signal \u00b7 $lock"
        }
} catch (_: Throwable) { emptyList() }

/** Cadangan lewat Shizuku bila Android menyembunyikan hasil scan dari aplikasi. */
private suspend fun shellScanWifi(): List<Pair<String, String>> {
    val out = Shell.output("cmd wifi list-scan-results") ?: return emptyList()
    val row = Regex("""^\s*[0-9a-fA-F:]{17}\s+\d+\s+\S+\s+\S+\s+(.*?)\s*(\[.*)$""")
    return out.lineSequence().mapNotNull { row.find(it) }
        .map { it.groupValues[1] to if ("WPA" in it.groupValues[2]) "Terkunci" else "Terbuka" }
        .filter { it.first.isNotBlank() }.distinctBy { it.first }.toList()
}

/** Senter ala iOS: ikon dan satu kapsul tegak. Digeser sampai bawah berarti mati. */
@Composable
private fun ColumnScope.TorchBody(ctx: Context, on: Boolean) {
    val maxLevel = remember { torchMaxLevel(ctx) }
    var level by remember { mutableFloatStateOf(if (on) 1f else 0f) }
    val set = { v: Float ->
        // HP tanpa pengatur terang: kapsul hanya penuh (nyala) atau kosong (mati).
        level = if (maxLevel > 1) v else if (v > 0.5f) 1f else 0f
        setTorch(ctx, level, maxLevel)
    }
    Icon(IosIcons.Flashlight, null, tint = Color.White, modifier = Modifier.align(Alignment.CenterHorizontally).size(36.dp))
    VerticalSlider(
        value = level,
        onValueChange = set,
        icon = IosIcons.Flashlight,
        iconTint = Color.Transparent,
        onIconClick = { set(if (level > 0f) 0f else 1f) },
        steps = if (maxLevel > 1) maxLevel else 1,
        modifier = Modifier.align(Alignment.CenterHorizontally).width(120.dp).weight(1f)
            .glass(IosShape(50), G.fill, GlassProfile.Button).glassShine(IosShape(50), 1f),
        fillColor = Color.White.copy(alpha = 0.9f), idleTint = Color.Transparent,
        heightU = 230f,
    )
}

private fun setTorch(ctx: Context, value: Float, maxLevel: Int) {
    try {
        val (cm, id) = torchCamera(ctx) ?: return
        if (value <= 0f) cm.setTorchMode(id, false)
        else if (Build.VERSION.SDK_INT >= 33 && maxLevel > 1) cm.turnOnTorchWithStrengthLevel(id, (value * maxLevel).roundToInt().coerceIn(1, maxLevel))
        else cm.setTorchMode(id, true)
    } catch (_: Throwable) { }
}

internal fun tileDescription(tile: TileUi): String = when (tile.id) {
    "wifi" -> "Lihat jaringan Wi-Fi dan kelola koneksimu."
    "cell" -> "Periksa koneksi seluler dan pengaturan SIM. Beberapa perubahan mungkin dibatasi sistem."
    "airplane" -> "Mode pesawat mengatur radio nirkabel. Perubahan langsung mungkin dibatasi sistem."
    "hotspot" -> "Buka pengaturan hotspot untuk mengelola nama jaringan dan keamanan."
    "dnd" -> "Atur Jangan Ganggu dan akses kebijakan notifikasi."
    "location" -> "Kelola akses lokasi perangkat dan izin lokasi."
    "rotlock", "rotation" -> "Kunci orientasi layar atau aktifkan rotasi otomatis."
    "battery" -> "Kelola mode hemat daya dan penggunaan baterai."
    "night" -> "Atur kenyamanan mata dan jadwal filter cahaya malam."
    "silent" -> "Kelola mode dering, getar, dan senyap."
    "screenrecord" -> "Ketuk untuk mulai merekam layar, ketuk lagi untuk berhenti."
    "screenshot" -> "Ambil tangkapan layar setelah panel ditutup."
    "extradim" -> "Atur peredupan ekstra jika didukung oleh versi Android."
    "datasaver" -> "Batasi penggunaan data latar belakang melalui Data Saver."
    else -> if (tile.stateless) "Buka fitur atau aplikasi terkait." else "Kontrol ini terhubung ke pengaturan Android."
}

internal fun tileActionLabel(tile: TileUi, active: Boolean): String = when (tile.id) {
    "screenrecord" -> "Buka perekam layar"
    "screenshot" -> "Ambil tangkapan layar"
    else -> if (tile.stateless) "Buka" else if (active) "Matikan" else "Aktifkan"
}

@Suppress("DEPRECATION", "MissingPermission")
private fun pairedBluetoothNames(ctx: Context): List<String> = try {
    val adapter: BluetoothAdapter? = ctx.getSystemService(BluetoothManager::class.java)?.adapter
    adapter?.bondedDevices?.mapNotNull { it.name?.takeIf { n -> n.isNotBlank() } }.orEmpty()
} catch (_: Throwable) { emptyList() }

private fun torchCamera(ctx: Context): Pair<CameraManager, String>? = try {
    val cm = ctx.getSystemService(CameraManager::class.java)
    cm.cameraIdList.firstOrNull { cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
        ?.let { cm to it }
} catch (_: Throwable) { null }

/** Flashlight strength steps (Android 13+ on devices that support it); 1 means no strength control. */
private fun torchMaxLevel(ctx: Context): Int = try {
    if (Build.VERSION.SDK_INT < 33) 1
    else torchCamera(ctx)?.let { (cm, id) -> cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1 } ?: 1
} catch (_: Throwable) { 1 }

@Composable
private fun RadioMenu(state: TileZoomState, origin: Rect, spec: TileZoomSpec, tile: TileUi) {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val wifi = tile.id == "wifi"
    // Pasangan (nama, tersambung); yang tersambung di paling atas.
    val scanned = if (wifi) rememberWifiNetworks(ctx) else emptyList()
    val rows = remember(tile, scanned) {
        if (wifi) {
            val current = tile.detail?.takeIf { it != "Off" && it != "Not Connected" }
            val name = if (current == "Connected") "Wi-Fi saat ini" else current
            listOfNotNull(name?.let { it to true }) +
                scanned.filter { it.first != current }.map { it.first to false }
        } else {
            bluetoothDevices(ctx).sortedByDescending { it.second }
        }
    }
    val progress = remember(tile.id) { Animatable(0f) }
    LaunchedEffect(tile.id) { progress.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 260f)) }
    val scope = rememberCoroutineScope()
    var closing by remember(tile.id) { mutableStateOf(false) }
    // Menyusut kembali ke kapsulnya dulu, baru ditutup.
    fun dismiss(then: () -> Unit = {}) {
        if (closing) return
        closing = true
        scope.launch {
            progress.animateTo(0f, spring(dampingRatio = 1f, stiffness = 500f))
            then()
            state.close()
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().pointerInput(tile.id) { detectTapGestures { dismiss() } }) {
        val screenW = with(density) { maxWidth.toPx() }
        val screenH = with(density) { maxHeight.toPx() }
        val width = with(density) { 240.dp.toPx() }
        val height = with(density) { (rows.size.coerceAtLeast(1) * 52 + 56).dp.toPx() }
            .coerceAtMost(minOf(with(density) { 380.dp.toPx() }, screenH * 0.7f))
        val gap = with(density) { 8.dp.toPx() }
        val left = origin.left.coerceIn(gap, (screenW - width - gap).coerceAtLeast(gap))
        val top = origin.top.coerceAtMost((screenH - height - gap).coerceAtLeast(gap))
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }.background(Color.Black.copy(alpha = 0.22f)))
        // Bentuk "cair": mulai persis sebesar kapsul, lalu melar jadi menu dan sedikit membal.
        Box(
            Modifier
                .layout { measurable, constraints ->
                    val p = progress.value
                    val w = lerpF(origin.width, width, p).roundToInt().coerceAtLeast(1)
                    val h = lerpF(origin.height, height, p).roundToInt().coerceAtLeast(1)
                    val child = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(w, h))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        child.place(lerpF(origin.left, left, p).roundToInt(), lerpF(origin.top, top, p).roundToInt())
                    }
                }
                .graphicsLayer {
                    val p = progress.value.coerceIn(0f, 1f)
                    shape = IosShape(CornerSize(lerpF(minOf(size.width, size.height) / 2f, 28.dp.toPx(), p)))
                    clip = true
                    alpha = if (p > 0.001f) 1f else 0f
                }
                .glass(IosShape(28.dp), G.fill, GlassProfile.Button)
                .glassShine(IosShape(28.dp), 1f)
                .pointerInput(Unit) { detectTapGestures { } },
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = progress.value.coerceIn(0f, 1f)
                        alpha = ((p - 0.25f) / 0.75f).coerceIn(0f, 1f)
                        // Isinya ikut tertarik seperti terlihat lewat tetesan.
                        scaleY = 1f + (1f - p) * 0.22f
                        scaleX = 1f - (1f - p) * 0.08f
                        val blur = (1f - p) * 14.dp.toPx()
                        renderEffect = if (blur > 0.5f) androidx.compose.ui.graphics.BlurEffect(blur, blur) else null
                    }
                    .padding(vertical = 8.dp),
            ) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    if (rows.isEmpty()) {
                        MenuRow(if (wifi) "Belum ada jaringan" else "Belum ada perangkat", if (wifi) "Nyalakan Lokasi & izin lokasi presisi" else "Cek izin dan sakelarnya") {}
                    }
                    rows.forEach { (name, connected) ->
                        MenuRow(name, if (connected) "Tersambung" else scanned.firstOrNull { it.first == name }?.second ?: "Tidak tersambung", connected) { dismiss(spec.onSystem) }
                    }
                }
                MenuRow(if (wifi) "Wi-Fi Settings..." else "Bluetooth Settings...", null) { dismiss(spec.onSystem) }
            }
        }
    }
}

@Composable
private fun MenuRow(title: String, caption: String?, checked: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clickable(remember { MutableInteractionSource() }, null, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 15.sp, maxLines = 1)
            if (caption != null) Text(caption, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, maxLines = 1)
        }
        if (checked) Icon(Icons.Rounded.Check, null, tint = G.blue, modifier = Modifier.size(18.dp))
    }
}

@Suppress("MissingPermission")
private fun bluetoothDevices(ctx: Context): List<Pair<String, Boolean>> = try {
    ctx.getSystemService(BluetoothManager::class.java)?.adapter?.bondedDevices.orEmpty().mapNotNull { d ->
        d.name?.takeIf { it.isNotBlank() }?.let { name ->
            name to runCatching { d.javaClass.getMethod("isConnected").invoke(d) as Boolean }.getOrDefault(false)
        }
    }
} catch (_: Throwable) { emptyList() }
