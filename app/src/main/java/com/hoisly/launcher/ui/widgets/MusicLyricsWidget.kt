package com.hoisly.launcher.ui.widgets

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.R

/**
 * The wide Now Playing card, after the "Vinyl Rolling Lyrics" widget: a big cover with a spinning record on the left; on the
 * right the song, the lyrics rolling line by line (current line big and bright, the next ones fainter, a spring glide
 * between them) and the `<`  play/pause  `>` row. Lyrics without timing show their first lines; with no lyrics the song
 * info fills the space. The whole widget is one tap target (see [MediaWidgetBridge.onTap]).
 */
@Composable
internal fun MusicLyricsWidget() {
    val music = rememberMusicState()
    val playing = music.playing
    val ink = LocalWidgetForeground.current
    val isPlaying = rememberEffectivePlaying(playing)
    val lyrics = rememberLyrics(playing)
    val index = rememberLineIndex(playing, lyrics, active = isPlaying)
    val player = rememberPlayerBadge(playing?.packageName)

    Row(Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        AlbumWithVinyl(
            art = playing?.artwork,
            trackKey = playing?.title,
            playing = isPlaying,
            coverSize = 108.dp,
            modifier = Modifier.align(Alignment.CenterVertically),
        )
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        playing?.title ?: stringResource(if (music.access) R.string.widget_music_idle else R.string.widget_music_allow),
                        color = ink, fontSize = 13.sp, fontWeight = FontWeight.Bold, lineHeight = 15.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    playing?.artist?.let {
                        Text(it, color = ink.copy(alpha = 0.6f), fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (player != null) {
                    Spacer(Modifier.width(6.dp))
                    Image(player, null, Modifier.size(20.dp).clip(CircleShape))
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                val found = lyrics
                if (playing != null && found != null && found.lines.isNotEmpty()) {
                    RollingLyrics(
                        lines = found.lines,
                        index = index,
                        ink = ink,
                        modifier = Modifier.fillMaxSize(),
                        fontSize = 16.sp,
                        slot = 36.dp,
                        anchor = 0.30f,
                    )
                } else {
                    Text(
                        if (playing == null) "" else "♪",
                        color = ink.copy(alpha = 0.5f), fontSize = 22.sp, fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            TransportRow(isPlaying, ink, enabled = playing != null, modifier = Modifier.fillMaxWidth().height(30.dp))
        }
    }
}
