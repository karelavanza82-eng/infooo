package com.hoisly.launcher.controlcenter

import com.hoisly.launcher.ui.shape.IosShape
import com.hoisly.launcher.ui.shape.iosCorner
import com.hoisly.launcher.ui.theme.rememberIosFling
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.interaction.MutableInteractionSource
import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.util.Locale

/** Music page adapts to portrait and landscape; landscape uses a two-column player. */
@Composable
internal fun MusicPageLarge(media: List<MediaItem>, host: ShadeService) {
    val landscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    if (!landscape) {
        Column(Modifier.offset(LEFT_PAD.u, 68.u).width(CONTENT_WIDTH.u)) {
            TallMediaCard(media.firstOrNull(), host, Modifier.fillMaxWidth().height(520.u))
        }
        return
    }
    val safe = landscapeSafeArea(LocalConfiguration.current.screenHeightDp.toFloat())
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val h = minOf(maxHeight.value, safe.third)
        WideMediaContent(
            media.firstOrNull(), host, true,
            Modifier.fillMaxWidth().height(h.dp).padding(start = 30.dp, end = 34.dp, top = 14.dp, bottom = (h * 0.11f).dp),
        )
    }
}

/** Pemutar dua kolom untuk landscape: gambar di kiri, kontrol di kanan. */
@Composable
internal fun WideMediaContent(item: MediaItem?, host: ShadeService?, framed: Boolean, modifier: Modifier) {
    val ctx = LocalContext.current
    val enabled = item != null
    BoxWithConstraints(modifier) {
        val artSize = minOf(maxHeight - 4.u, maxWidth * 0.43f).coerceAtLeast(120.u)
        val zoomHost = LocalTileZoom.current
        var bounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
        Row(
            Modifier.fillMaxSize().onGloballyPositioned { bounds = it.boundsInRoot() }
                .then(
                    if (!framed) Modifier else Modifier.glass(IosShape(30.u), G.fill).combinedClickable(
                        enabled = enabled, indication = null, interactionSource = remember { MutableInteractionSource() },
                        onClick = {}, onLongClick = { item?.let { zoomHost?.openMedia(it, host, bounds) } },
                    ),
                )
                .padding(16.u),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(artSize).clip(iosCorner(22.u)).background(Color.White.copy(alpha = 0.035f)),
                contentAlignment = Alignment.Center,
            ) {
                if (item?.art != null) Image(item.art, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                else Icon(Icons.Rounded.MusicNote, null, tint = Color.White.copy(alpha = 0.22f), modifier = Modifier.size(72.u))
                item?.appIcon?.let { Image(it, null, modifier = Modifier.align(Alignment.BottomEnd).padding(8.u).size(28.u).clip(iosCorner(8.u))) }
            }
            Column(
                Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState(), flingBehavior = rememberIosFling()).swipeExempt().padding(start = 18.u, top = 8.u, bottom = 8.u),
                verticalArrangement = Arrangement.Center,
            ) {
                Text("Hiosly Control Center", color = Color.White.copy(alpha = 0.55f), fontSize = 12.us, fontFamily = Op.Body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(item?.title ?: "Not Playing", color = Color.White, fontSize = 19.us, fontFamily = Op.Display, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(item?.artist.orEmpty(), color = Color.White.copy(alpha = 0.65f), fontSize = 14.us, fontFamily = Op.Body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                // HOISLY-MUSIC-PAGE-NO-LYRICS: the lyrics live on the lock screen and in the long-press big tile, not on this page.
                Spacer(Modifier.height(14.u))
                SeekRow(item)
                Spacer(Modifier.height(8.u))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    TallButton(IosIcons.Backward, enabled && item!!.has(android.media.session.PlaybackState.ACTION_SKIP_TO_PREVIOUS)) { item?.let { MediaRepo.command(it.token, MediaRepo.Cmd.PREV) } }
                    TallButton(if (item?.playing == true) IosIcons.Pause else IosIcons.Play, enabled, big = true) { item?.let { MediaRepo.command(it.token, if (it.playing) MediaRepo.Cmd.PAUSE else MediaRepo.Cmd.PLAY) } }
                    TallButton(IosIcons.Forward, enabled && item!!.has(android.media.session.PlaybackState.ACTION_SKIP_TO_NEXT)) { item?.let { MediaRepo.command(it.token, MediaRepo.Cmd.NEXT) } }
                }
                var vol by remember { mutableFloatStateOf(MediaVolume.read(ctx)) }
                Row(Modifier.fillMaxWidth().padding(top = 8.u), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.VolumeDown, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(18.u))
                    Bar(vol, Modifier.weight(1f).padding(horizontal = 8.u), onChange = { vol = it }, onDone = { MediaVolume.write(ctx, it) })
                    Icon(Icons.Rounded.VolumeUp, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(18.u))
                }
            }
        }
    }
}

private const val LEFT_PAD = 34f
private const val CONTENT_WIDTH = 291f

@Composable
fun TallMediaCard(item: MediaItem?, host: ShadeService?, modifier: Modifier) {
    val zoomHost = LocalTileZoom.current
    var bounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    Box(
        modifier.onGloballyPositioned { bounds = it.boundsInRoot() }.glass(IosShape(34.u), G.fill)
            .combinedClickable(
                enabled = true, indication = null, interactionSource = remember { MutableInteractionSource() },
                onClick = {}, onLongClick = { zoomHost?.openMedia(item, host, bounds) },
            ),
    ) {
        TallMediaContent(item, Modifier.fillMaxSize().padding(16.u), showLyrics = false)
    }
}

/**
 * The big music tile WITHOUT its own glass: artwork, title, seek bar, transport and volume.
 * Used as the body of the long-press zoom of the front-page music tile (the card draws the glass around it).
 */
@Composable
fun TallMediaContent(item: MediaItem?, modifier: Modifier, showLyrics: Boolean = true) {
    val ctx = LocalContext.current
    val enabled = item != null
    // Play/pause answers at once (optimistic) and then follows the real player state. The command is decided from what
    // is SHOWN, so a second tap always does the opposite of the first, even before the app reports back.
    var optimisticPlaying by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(item?.key, item?.state) { optimisticPlaying = null }
    LaunchedEffect(optimisticPlaying) { if (optimisticPlaying != null) { delay(1500); optimisticPlaying = null } }
    val shownPlaying = optimisticPlaying ?: (item?.playing == true)
    run {
        Column(modifier) {
            // Artwork. Tanpa cover selalu tampil gambar watermark (not musik besar), jadi tidak pernah kosong.
            Box(
                Modifier.fillMaxWidth().aspectRatio(1f).clip(iosCorner(22.u)).background(Color.White.copy(alpha = 0.035f)),
                contentAlignment = Alignment.Center,
            ) {
                val art = item?.art
                if (art != null) {
                    Image(art, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().fillMaxHeight())
                } else {
                    // Keep the empty artwork area visually continuous with the wallpaper glass behind it.
                    // A low-alpha glyph preserves the media identity without creating a dark tile.
                    Icon(Icons.Rounded.MusicNote, null, tint = Color.White.copy(alpha = 0.20f), modifier = Modifier.size(120.u))
                }
                // Watermark kecil di pojok kanan bawah: ikon aplikasi pemutar, atau not musik.
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(10.u).size(30.u).clip(iosCorner(9.u))
                        .background(Color.Black.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center,
                ) {
                    val icon = item?.appIcon
                    if (icon != null) Image(icon, null, modifier = Modifier.size(24.u).clip(iosCorner(7.u)))
                    else Icon(Icons.Rounded.MusicNote, null, tint = Color.White, modifier = Modifier.size(18.u))
                }
            }
            Spacer(Modifier.height(12.u))
            Text(
                "Hiosly Control Center", color = Color.White.copy(alpha = 0.55f), fontSize = 13.us, fontFamily = Op.Body,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                item?.title ?: "Not Playing", color = Color.White, fontSize = 20.us, fontFamily = Op.Display,
                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                item?.artist.orEmpty(), color = Color.White.copy(alpha = 0.6f), fontSize = 15.us, fontFamily = Op.Body,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            // Animated lyrics under the artist name, filling the free space above the seek bar (big-tile zoom only).
            // The music PAGE passes showLyrics = false: an empty spacer keeps seek bar, transport and volume at the bottom.
            if (showLyrics) CcLyricsPane(item, Modifier.weight(1f).fillMaxWidth().padding(top = 8.u, bottom = 4.u))
            else Spacer(Modifier.weight(1f).fillMaxWidth())
            SeekRow(item)
            Spacer(Modifier.height(6.u))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                TallButton(IosIcons.Backward, enabled && item!!.has(android.media.session.PlaybackState.ACTION_SKIP_TO_PREVIOUS)) {
                    item?.let { MediaRepo.command(it.token, MediaRepo.Cmd.PREV) }
                }
                TallButton(if (shownPlaying) IosIcons.Pause else IosIcons.Play, enabled, big = true) {
                    item?.let {
                        val wantPlay = !shownPlaying
                        optimisticPlaying = wantPlay
                        MediaRepo.command(it.token, if (wantPlay) MediaRepo.Cmd.PLAY else MediaRepo.Cmd.PAUSE)
                    }
                }
                TallButton(IosIcons.Forward, enabled && item!!.has(android.media.session.PlaybackState.ACTION_SKIP_TO_NEXT)) {
                    item?.let { MediaRepo.command(it.token, MediaRepo.Cmd.NEXT) }
                }
            }
            Spacer(Modifier.height(10.u))
            var vol by remember { mutableFloatStateOf(MediaVolume.read(ctx)) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.VolumeDown, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(18.u))
                Bar(vol, Modifier.weight(1f).padding(horizontal = 8.u), onChange = { vol = it }, onDone = { MediaVolume.write(ctx, it) })
                Icon(Icons.Rounded.VolumeUp, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(18.u))
            }
        }
    }
}

@Composable
private fun TallButton(icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean, big: Boolean = false, onClick: () -> Unit) {
    val box: Dp = if (big) 58.u else 48.u
    Box(
        Modifier.size(box).clip(CircleShape).combinedClickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = Color.White.copy(alpha = if (enabled) 1f else 0.35f), modifier = Modifier.size(if (big) 40.u else 32.u))
    }
}

private fun mmss(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return String.format(Locale.US, "%d:%02d", s / 60, s % 60)
}

@Composable
private fun SeekRow(item: MediaItem?) {
    val canSeek = item != null && item.duration > 0 && item.has(android.media.session.PlaybackState.ACTION_SEEK_TO)
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(item?.playing, item?.positionTime) {
        while (item?.playing == true) { now = SystemClock.elapsedRealtime(); delay(250) }
        now = SystemClock.elapsedRealtime()
    }
    var drag by remember { mutableFloatStateOf(-1f) }
    val dur = item?.duration ?: 0L
    val pos = item?.positionAt(now) ?: 0L
    val fraction = if (drag >= 0f) drag else if (dur > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f
    Column(Modifier.fillMaxWidth()) {
        Bar(
            fraction, Modifier.fillMaxWidth(), enabled = canSeek,
            onChange = { drag = it },
            onDone = { f -> item?.let { MediaRepo.controller(it.token)?.transportControls?.seekTo((f * it.duration).toLong()) }; drag = -1f },
        )
        Row(Modifier.fillMaxWidth().padding(top = 4.u), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(mmss((fraction * dur).toLong()), color = Color.White.copy(alpha = 0.6f), fontSize = 12.us, fontFamily = Op.Body)
            Text("-" + mmss(dur - (fraction * dur).toLong()), color = Color.White.copy(alpha = 0.6f), fontSize = 12.us, fontFamily = Op.Body)
        }
    }
}

/** Bilah glass sederhana: tap atau geser untuk mengubah nilai 0..1. */
@Composable
private fun Bar(value: Float, modifier: Modifier, enabled: Boolean = true, onChange: (Float) -> Unit, onDone: (Float) -> Unit) {
    val change = rememberUpdatedState(onChange)
    val done = rememberUpdatedState(onDone)
    var last by remember { mutableFloatStateOf(value) }
    Box(
        modifier.height(22.u)
            .swipeExempt()
            .then(
                if (!enabled) Modifier else Modifier
                    .pointerInput(Unit) {
                        detectTapGestures { o -> val f = (o.x / size.width).coerceIn(0f, 1f); change.value(f); done.value(f) }
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragStart = { o -> last = (o.x / size.width).coerceIn(0f, 1f); change.value(last) },
                            onDragEnd = { done.value(last) },
                            onDragCancel = { done.value(last) },
                        ) { ch, _ -> ch.consume(); last = (ch.position.x / size.width).coerceIn(0f, 1f); change.value(last) }
                    },
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(8.u).clip(IosShape(50)).background(Color.White.copy(alpha = 0.28f)))
        Box(Modifier.fillMaxWidth(value.coerceIn(0f, 1f)).height(8.u).clip(IosShape(50)).background(Color.White))
    }
}

private val CONNECTIVITY_IDS = listOf("airplane", "wifi", "cell", "bt", "hotspot", "nfc", "location", "datasaver")

/**
 * Connectivity page. Portrait: wide pills in one column. Landscape: a grid computed from the real screen
 * size so every pill is visible without scrolling (the portrait column is taller than a landscape screen).
 */
@Composable
internal fun ConnectivityPageList(states: Map<String, TileUi>, tiles: TileRepository, host: ShadeService) {
    val landscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
        android.content.res.Configuration.ORIENTATION_LANDSCAPE
    if (landscape) {
        ConnectivityGridLandscape(states, tiles, host)
        return
    }
    // Same layout as the reference photo: Airplane pill, Wi-Fi + Quick Share, Cellular Data + Bluetooth, Hotspot, VPN, NFC.
    ConnectivityBigColumn(states, tiles, host, Modifier.offset(LEFT_PAD.u, 70.u).width(CONTENT_WIDTH.u))
}

/** One wide pill; sized by [modifier]. Everything inside is in `u`, so a scoped [LocalUnit] scales it. */
@Composable
private fun ConnectivityRow(id: String, s: TileUi, tiles: TileRepository, host: ShadeService, modifier: Modifier) {
    val on = s.active && !s.stateless
    val zoomHost = LocalTileZoom.current
    var bounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    Row(
        modifier.onGloballyPositioned { bounds = it.boundsInRoot() }.glass(IosShape(29.u), G.fill)
            .combinedClickable(
                onClick = { tiles.byId(id)?.let { tiles.click(it, host) } },
                onLongClick = {
                    val spec = TileZoomSpec(s, { tiles.byId(id)?.let { tiles.click(it, host) } }, { tiles.byId(id)?.longClick(host) })
                    if (zoomHost != null) zoomHost.open(spec, bounds) else tiles.byId(id)?.longClick(host)
                },
            )
            .padding(horizontal = 6.u),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ConnectivityButton(
            s, 46.u, 24.u,
            onClick = { tiles.byId(id)?.let { tiles.click(it, host) } },
            onLongClick = { tiles.byId(id)?.longClick(host) },
        )
        Column(Modifier.padding(start = 12.u)) {
            Text(s.label, color = Color.White, fontSize = 16.us, fontFamily = Op.Display, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (s.stateless) "" else if (on) "On" else "Off", color = Color.White.copy(alpha = 0.6f), fontSize = 13.us, fontFamily = Op.Body)
        }
    }
}

/**
 * Landscape: fewest columns (2..4) that keep every pill at least 52dp tall, so all tiles fit in the visible
 * area. Margins match the landscape main page: room for the camera cut-out on the left and the page rail
 * on the right. Filled row by row, centred in the free area.
 */
@Composable
internal fun ConnectivityGridLandscape(states: Map<String, TileUi>, tiles: TileRepository, host: ShadeService) {
    val ids = CONNECTIVITY_IDS.filter { states.containsKey(it) }
    if (ids.isEmpty()) return
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sideL = 44f
        val sideR = 56f
        val (top, bottom, visibleH) = landscapeSafeArea(maxHeight.value)
        val gap = 10f
        val availW = maxWidth.value - sideL - sideR
        val availH = visibleH - top - bottom
        var cols = 4
        for (c in 2..4) {
            val r = (ids.size + c - 1) / c
            if ((availH - (r - 1) * gap) / r >= 44f) { cols = c; break }
        }
        val rows = (ids.size + cols - 1) / cols
        val h = ((availH - (rows - 1) * gap) / rows).coerceAtMost(68f)
        val w = ((availW - (cols - 1) * gap) / cols).coerceAtMost(340f)
        val gridW = cols * w + (cols - 1) * gap
        val gridH = rows * h + (rows - 1) * gap
        val x0 = sideL + (availW - gridW) / 2f
        val y0 = top + (availH - gridH) / 2f
        ids.forEachIndexed { i, id ->
            val s = states[id] ?: return@forEachIndexed
            Box(Modifier.offset((x0 + (i % cols) * (w + gap)).dp, (y0 + (i / cols) * (h + gap)).dp).size(w.dp, h.dp)) {
                androidx.compose.runtime.CompositionLocalProvider(LocalUnit provides h / 58f) {
                    ConnectivityRow(id, s, tiles, host, Modifier.fillMaxSize())
                }
            }
        }
    }
}
