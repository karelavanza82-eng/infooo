package com.hoisly.launcher.ui.widgets

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akira.island.core.LyricLine
import com.akira.island.lyrics.LyricsRepo
import com.hoisly.launcher.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * The long (4×2) Now Playing card: artwork, title and artist, a play/pause button and, under them, the lyrics of the
 * song. Synced lyrics follow the playback position (current line large, the next ones dimmer); lyrics without
 * timing show their first lines; while nothing is found only the song info is shown.
 */
@Composable
internal fun MusicLyricsWidget() {
    val music = rememberMusicState()
    val playing = music.playing
    val foreground = LocalWidgetForeground.current

    // Lyrics are looked up once per song (cached by LyricsRepo), never on the main thread.
    val lyrics by produceState<com.akira.island.lyrics.FoundLyrics?>(null, playing?.title, playing?.artist) {
        value = null
        val now = playing ?: return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching { LyricsRepo.find(now.title, now.artist.orEmpty(), null, now.durationMs) }.getOrNull()
        }
    }

    // Playback position, sampled a few times a second only while synced lyrics are on screen.
    var position by remember { mutableStateOf(0L) }
    val synced = lyrics?.synced == true
    LaunchedEffect(playing?.title, synced, playing?.playing) {
        while (synced) {
            position = playing?.positionMs() ?: 0L
            delay(350)
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center,
            ) {
                val art = playing?.artwork
                if (art != null) Image(art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Icon(Icons.Rounded.MusicNote, null, tint = foreground.copy(alpha = 0.55f), modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    playing?.title ?: stringResource(if (music.access) R.string.widget_music_idle else R.string.widget_music_allow),
                    color = foreground, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                playing?.artist?.let {
                    Text(it, color = foreground.copy(alpha = 0.62f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Box(
                Modifier.padding(start = 8.dp).size(40.dp).clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.13f))
                    .border(1.dp, Color.White.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (playing?.playing == true) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    null, tint = foreground, modifier = Modifier.size(24.dp),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        val found = lyrics
        Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.Center) {
            val lines: List<Pair<String, Boolean>> = when {
                playing == null || found == null || found.lines.isEmpty() -> emptyList()
                found.synced -> syncedWindow(found.lines, position)
                else -> found.lines.map { it.text }.filter { it.isNotBlank() }.take(3).mapIndexed { i, t -> t to (i == 0) }
            }
            if (lines.isEmpty()) {
                Text(
                    if (playing == null) "" else "♪",
                    color = foreground.copy(alpha = 0.5f), fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                )
            }
            lines.forEach { (text, current) ->
                Text(
                    text,
                    color = if (current) foreground else foreground.copy(alpha = 0.45f),
                    fontSize = if (current) 17.sp else 14.sp,
                    fontWeight = if (current) FontWeight.Bold else FontWeight.SemiBold,
                    lineHeight = if (current) 21.sp else 18.sp,
                    maxLines = if (current) 2 else 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** The line being sung and the next two (blank instrumental lines skipped); `true` marks the current one. */
private fun syncedWindow(lines: List<LyricLine>, positionMs: Long): List<Pair<String, Boolean>> {
    val index = lines.indexOfLast { it.timeMs <= positionMs + 150 }.coerceAtLeast(0)
    val current = lines.getOrNull(index)?.text.orEmpty().ifBlank { "♪" }
    val next = lines.drop(index + 1).map { it.text }.filter { it.isNotBlank() }.take(2)
    return listOf(current to true) + next.map { it to false }
}
