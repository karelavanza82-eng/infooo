package com.hoisly.launcher.ui.widgets

import android.content.Context
import android.provider.Settings
import android.content.Intent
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

    /**
     * A tap at [x], [y] (0..1 over the widget). The bottom row is `<`  play/pause  `>`; anywhere else opens the player.
     * Square widget: the row spans the whole width. Wide widget: it sits in the right part, under the lyrics.
     */
    fun onTap(x: Float, y: Float, wide: Boolean = false) {
        val context = appContext ?: return
        val current = mutable.value
        val playing = current.playing
        if (!current.access) { context.startQuietly(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); return }
        if (playing == null) return
        val inRow = if (wide) x >= WIDE_ROW_START && y > ROW_TOP else y > ROW_TOP
        if (!inRow) { playing.openPlayer(context); return }
        val from = if (wide) WIDE_ROW_START else SQUARE_ROW_START
        val to = if (wide) WIDE_ROW_END else SQUARE_ROW_END
        val third = ((x - from) / (to - from) * 3f).toInt().coerceIn(0, 2)
        press(MusicControl.entries[third], playing)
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

    private const val ROW_TOP = 0.74f
    private const val SQUARE_ROW_START = 0.07f
    private const val SQUARE_ROW_END = 0.93f
    private const val WIDE_ROW_START = 0.49f
    private const val WIDE_ROW_END = 0.965f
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

/** Icon of the player app, for the little badge in the corner. */
@Composable
internal fun rememberPlayerBadge(packageName: String?): ImageBitmap? = rememberPlayerIcon(packageName)

/**
 * Square Now Playing widget: a BIG album cover that bounces when playback starts / stops, a vinyl record sliding out
 * from behind it and spinning while the song plays, the song and artist, and a `<`  play/pause  `>` row.
 * Taps are handled by the home screen (see [MediaWidgetBridge.onTap]); the whole widget is one tap target.
 */
@Composable
internal fun MusicWidget() {
    val music = rememberMusicState()
    val playing = music.playing
    val ink = LocalWidgetForeground.current
    val isPlaying = rememberEffectivePlaying(playing)
    val player = rememberPlayerIcon(playing?.packageName)

    Box(Modifier.fillMaxSize()) {
        // Cover + vinyl, top-left. The record peeks out to the right while playing.
        AlbumWithVinyl(
            art = playing?.artwork,
            trackKey = playing?.title,
            playing = isPlaying,
            coverSize = 80.dp,
            modifier = Modifier.padding(start = 12.dp, top = 10.dp).align(Alignment.TopStart),
        )
        if (player != null) {
            Image(player, null, Modifier.padding(top = 12.dp, end = 12.dp).size(22.dp).clip(CircleShape).align(Alignment.TopEnd))
        }
        Column(Modifier.align(Alignment.BottomStart).padding(start = 12.dp, end = 12.dp, bottom = 8.dp)) {
            Text(
                text = playing?.title ?: stringResource(if (music.access) R.string.widget_music_idle else R.string.widget_music_allow),
                color = ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, lineHeight = 16.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                playing?.artist.orEmpty(),
                color = ink.copy(alpha = 0.62f), fontSize = 12.sp, lineHeight = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            TransportRow(isPlaying, ink, enabled = playing != null, modifier = Modifier.fillMaxWidth().height(30.dp))
        }
    }
}
