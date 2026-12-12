package com.hoisly.launcher.ui.widgets

import android.content.Context
import android.provider.Settings
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.os.Build
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.hoisly.launcher.R
import com.hoisly.launcher.island.IslandAccess
import com.hoisly.launcher.panels.control.NowPlaying
import com.hoisly.launcher.panels.control.readNowPlaying
import com.hoisly.launcher.panels.control.startQuietly
import com.hoisly.launcher.ui.icon.IosIconPack
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

/** What the Music widget shows: the current media session, and whether we may read sessions at all. */
internal data class MusicState(val playing: NowPlaying? = null, val access: Boolean = false)

internal enum class MusicControl { Previous, PlayPause, Next }

/** A press on one of the three buttons; [stamp] makes two presses of the same button differ, so the bounce replays. */
internal data class MusicPulse(val control: MusicControl, val stamp: Long)

/**
 * Shared between the Music widget (which polls), its name under the widget and the home-screen
 * tap handler. Only the widget on screen refreshes it; nothing polls while no Music widget is shown.
 */
internal object MediaWidgetBridge {
    private val mutable = MutableStateFlow(MusicState())
    val state: StateFlow<MusicState> = mutable

    /** Last button pressed: the widget bounces that button. */
    val pulse = MutableStateFlow<MusicPulse?>(null)

    /** The play/pause state we expect right after a press (until the player confirms), so the icon flips at once. */
    val expectPlaying = MutableStateFlow<Pair<Boolean, Long>?>(null)

    /** Asks the poll loop to read the session NOW instead of waiting for its next turn. */
    private val kick = Channel<Unit>(Channel.CONFLATED)
    suspend fun awaitKick(timeoutMs: Long) { withTimeoutOrNull(timeoutMs) { kick.receive() } }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var appContext: Context? = null

    fun publish(context: Context, next: MusicState) {
        appContext = context.applicationContext
        val old = mutable.value
        // The player answered: the real state replaces what we expected.
        if (old.playing?.playing != next.playing?.playing) expectPlaying.value = null
        // Keep the old object while nothing changed, so the widget does not recompose for nothing.
        mutable.value = if (next.access == old.access && (next.playing?.sameAs(old.playing) ?: (old.playing == null))) old else next
    }

    /** A tap at [x], [y] (0..1 over the widget): on the Pause / Play button it toggles, anywhere else opens the player. */
    fun onTap(x: Float, y: Float, wide: Boolean = false) {
        val context = appContext ?: return
        val current = mutable.value
        val playing = current.playing
        if (!current.access) { context.startQuietly(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); return }
        if (playing == null) return
        val onButton = when {
            wide -> x in 0.43f..0.75f && y in 0.62f..0.94f
            playing.packageName == SPOTIFY -> x > 0.64f && y > 0.66f
            else -> x < 0.66f && y > 0.70f
        }
        if (onButton) press(MusicControl.PlayPause, playing) else playing.openPlayer(context)
    }

    private fun press(control: MusicControl, playing: NowPlaying) {
        pulse.value = MusicPulse(control, SystemClock.uptimeMillis())
        when (control) {
            MusicControl.Previous -> playing.previous()
            MusicControl.Next -> playing.next()
            MusicControl.PlayPause -> {
                expectPlaying.value = !playing.playing to SystemClock.uptimeMillis()
                playing.playPause()
            }
        }
        // Read the session again right away and once more after the player had time to react: no waiting for the 1 s poll.
        scope.launch { kick.trySend(Unit); delay(220); kick.trySend(Unit); delay(500); kick.trySend(Unit) }
    }
}

@Composable
internal fun rememberMusicState(): MusicState {
    val context = LocalContext.current.applicationContext
    // Only the polling lives here; the shared bridge is observed, so every reader sees each update.
    LaunchedEffect(context) {
        while (true) {
            val access = IslandAccess.read(context).notifications
            val playing = if (access) withContext(Dispatchers.Default) { readNowPlaying(context) } else null
            MediaWidgetBridge.publish(context, MusicState(playing, access))
            MediaWidgetBridge.awaitKick(POLL_MS)
        }
    }
    val state by MediaWidgetBridge.state.collectAsState()
    return state
}

private const val POLL_MS = 700L

/** Name under the widget: the player's own name ("Spotify") while something plays, "Music" otherwise. */
@Composable
internal fun musicWidgetLabel(state: MusicState): String {
    val context = LocalContext.current
    val packageName = state.playing?.packageName
    val label = remember(packageName) {
        packageName?.let {
            runCatching { context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(it, 0)).toString() }.getOrNull()
        }
    }
    return label ?: stringResource(R.string.widget_music)
}

@Composable
private fun rememberPlayerIcon(packageName: String?): ImageBitmap? {
    val context = LocalContext.current
    val icon by produceState<ImageBitmap?>(null, packageName) {
        value = packageName?.let { pkg ->
            withContext(Dispatchers.Default) {
                IosIconPack.load(context.resources, pkg, 96)
                    ?: runCatching { context.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap() }.getOrNull()
            }
        }
    }
    return icon
}

internal const val SPOTIFY = "com.spotify.music"

/** The player's own one-colour icon (Android 13+ themed icon), or null when the app has none. */
@Composable
private fun rememberMonochromeIcon(packageName: String?): ImageBitmap? {
    val context = LocalContext.current
    val icon by produceState<ImageBitmap?>(null, packageName) {
        value = if (packageName == null || Build.VERSION.SDK_INT < 33) null else withContext(Dispatchers.Default) {
            runCatching {
                val adaptive = context.packageManager.getApplicationIcon(packageName) as? AdaptiveIconDrawable
                adaptive?.monochrome?.mutate()?.let { layer ->
                    val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
                    // Adaptive layers carry a margin: draw larger than the bitmap so the glyph fills it.
                    layer.setBounds(-24, -24, 120, 120)
                    layer.draw(Canvas(bitmap))
                    bitmap.asImageBitmap()
                }
            }.getOrNull()
        }
    }
    return icon
}

@Composable
private fun PlayerMark(packageName: String?, ink: Color, modifier: Modifier) {
    val mono = rememberMonochromeIcon(packageName)
    val color = if (packageName == SPOTIFY) rememberPlayerIcon(packageName) else null
    when {
        mono != null -> Image(mono, null, modifier.size(22.dp), colorFilter = ColorFilter.tint(ink))
        color != null -> Image(color, null, modifier.size(20.dp).clip(CircleShape))
        else -> Icon(Icons.Rounded.MusicNote, null, tint = ink, modifier = modifier.size(22.dp))
    }
}

@Composable
private fun Cover(art: ImageBitmap?, size: Dp, corner: Dp, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(corner)
    Box(modifier.size(size).clip(shape).background(Color.White.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
        Crossfade(targetState = art, animationSpec = tween(250), label = "cover") { image ->
            if (image != null) Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.MusicNote, null, tint = Color.White.copy(alpha = 0.55f), modifier = Modifier.size(size * 0.4f))
            }
        }
    }
}

/** The "II Pause" capsule of the iOS Music widget. */
@Composable
private fun PausePill(playing: Boolean, ink: Color, width: Dp, height: Dp) {
    Row(
        Modifier.size(width, height).background(ink.copy(alpha = 0.14f), CircleShape),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = ink, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(3.dp))
        Text(if (playing) "Pause" else "Play", color = ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun SongText(music: MusicState, ink: Color, titleSize: TextUnit, artistSize: TextUnit, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            music.playing?.title ?: stringResource(if (music.access) R.string.widget_music_idle else R.string.widget_music_allow),
            color = ink, fontSize = titleSize, lineHeight = titleSize * 1.18f, fontWeight = FontWeight.Bold,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Text(
            music.playing?.artist.orEmpty(), color = ink.copy(alpha = 0.62f), fontSize = artistSize, lineHeight = artistSize * 1.18f,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Square Now Playing widget, two iOS layouts. Spotify: big cover, its mark top right, song bottom left, round white
 * play button bottom right. Every other player (Apple Music style): small cover, note top right, song, Pause capsule.
 */
@Composable
internal fun MusicWidget() {
    val music = rememberMusicState()
    val playing = music.playing
    val ink = LocalWidgetForeground.current
    val isPlaying = rememberEffectivePlaying(playing)

    if (playing?.packageName == SPOTIFY) {
        Box(Modifier.fillMaxSize().padding(15.dp)) {
            Cover(playing.artwork, 95.dp, 7.dp)
            PlayerMark(playing.packageName, ink, Modifier.align(Alignment.TopEnd))
            SongText(music, ink, 14.sp, 13.sp, Modifier.align(Alignment.BottomStart).padding(end = 46.dp))
            Box(
                Modifier.align(Alignment.BottomEnd).size(38.dp).background(ink, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null,
                    tint = if (ink.luminance() > 0.5f) Color(0xFF55565C) else Color.White, modifier = Modifier.size(26.dp),
                )
            }
        }
    } else {
        Box(Modifier.fillMaxSize().padding(17.dp)) {
            Cover(playing?.artwork, 64.dp, 6.dp)
            PlayerMark(playing?.packageName, ink, Modifier.align(Alignment.TopEnd))
            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth()) {
                SongText(music, ink, 14.sp, 14.sp)
                Spacer(Modifier.height(7.dp))
                PausePill(isPlaying, ink, 88.dp, 27.dp)
            }
        }
    }
}

/** Wide iOS Music widget: large cover on the left; "NOW PLAYING", song, artist and Pause capsule on the right. */
@Composable
internal fun MusicWideWidget() {
    val music = rememberMusicState()
    val playing = music.playing
    val ink = LocalWidgetForeground.current
    val isPlaying = rememberEffectivePlaying(playing)

    Box(Modifier.fillMaxSize().padding(18.dp)) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Cover(playing?.artwork, 134.dp, 8.dp)
            Spacer(Modifier.width(17.dp))
            Column(Modifier.weight(1f).padding(top = 16.dp)) {
                Text("NOW PLAYING", color = ink, fontSize = 11.sp, fontWeight = FontWeight.Bold, lineHeight = 14.sp, maxLines = 1)
                Spacer(Modifier.height(5.dp))
                SongText(music, ink, 17.sp, 17.sp)
                Spacer(Modifier.height(10.dp))
                PausePill(isPlaying, ink, 92.dp, 31.dp)
            }
        }
        PlayerMark(playing?.packageName, ink, Modifier.align(Alignment.TopEnd))
    }
}
