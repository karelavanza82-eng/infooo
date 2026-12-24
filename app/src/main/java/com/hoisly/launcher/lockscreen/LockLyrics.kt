package com.hoisly.launcher.lockscreen

import com.hoisly.launcher.ui.theme.rememberIosFling
import android.net.Uri
import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.controlcenter.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/** [timeMs] is -1 when the lyrics are not time-synced. */
internal data class LyricLine(val timeMs: Long, val text: String)

private val cache = ConcurrentHashMap<String, List<LyricLine>>()
internal val noise = Regex("""\s*[(\[][^)\]]*(official|video|audio|lyric|visualizer|remaster|hd|mv)[^)\]]*[)\]]""", RegexOption.IGNORE_CASE)
private val stamp = Regex("""\[(\d+):(\d+(?:\.\d+)?)](.*)""")

/** Lyrics from lrclib.net. null = network failure (not cached), empty = none found. */
private fun fetchLyrics(title: String, artist: String, durationMs: Long): List<LyricLine>? = runCatching {
    var track = title.replace(noise, "").trim()
    val singer = artist.removeSuffix(" - Topic").removeSuffix("VEVO").trim()
    if (singer.isNotBlank()) track = track.removePrefix("$singer - ").trim()
    val url = "https://lrclib.net/api/search?track_name=${Uri.encode(track)}&artist_name=${Uri.encode(singer)}"
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout = 8000
    connection.readTimeout = 8000
    connection.setRequestProperty("User-Agent", "Hoisly Launcher")
    val results = JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
    val all = (0 until results.length()).map { results.getJSONObject(it) }
        .sortedBy { abs(it.optDouble("duration", 0.0) * 1000 - durationMs) }
    fun field(name: String) = all.firstOrNull { !it.isNull(name) && it.optString(name).isNotBlank() }?.optString(name)
    // Synced timing is only trusted when the track length matches (within 12 s).
    val synced = all.firstOrNull {
        !it.isNull("syncedLyrics") && (durationMs <= 0 || abs(it.optDouble("duration", 0.0) * 1000 - durationMs) < 12_000)
    }?.optString("syncedLyrics")
    if (!synced.isNullOrBlank()) {
        synced.lines().mapNotNull { line ->
            stamp.find(line)?.let { m ->
                val (min, sec, words) = m.destructured
                LyricLine(min.toLong() * 60_000 + (sec.toDouble() * 1000).toLong(), words.trim().ifBlank { "♪" })
            }
        }
    } else {
        field("plainLyrics")?.lines()?.filter { it.isNotBlank() }?.map { LyricLine(-1L, it) }.orEmpty()
    }
}.getOrNull()

/** Lyrics under the full player: the current line is bright and the list follows the song, also after a seek. */
@Composable
internal fun LockLyrics(item: MediaItem, modifier: Modifier = Modifier) {
    val id = "${item.title}|${item.artist}|${item.duration / 1000}"
    val lines by produceState<List<LyricLine>?>(initialValue = cache[id], key1 = id) {
        value = cache[id]
        if (value == null) {
            val found = withContext(Dispatchers.IO) { fetchLyrics(item.title, item.artist, item.duration) }
            if (found != null) cache[id] = found
            value = found ?: emptyList()
        }
    }
    val list = lines
    if (list.isNullOrEmpty()) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Text(if (list == null) "Mencari lirik…" else "Lirik tidak ditemukan", color = Color.White.copy(alpha = 0.55f), fontSize = 15.sp)
        }
        return
    }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(item.playing, item.positionTime) {
        do {
            now = SystemClock.elapsedRealtime()
            delay(200L)
        } while (item.playing)
    }
    val position = item.positionAt(now)
    val synced = list.first().timeMs >= 0
    val current = if (synced) list.indexOfLast { it.timeMs <= position + 250 } else -1
    val state = remember(id) { androidx.compose.foundation.lazy.LazyListState() }
    LaunchedEffect(current, id) { if (current >= 0) state.animateScrollToItem((current - 1).coerceAtLeast(0)) }
    LazyColumn(
        modifier.padding(top = 14.dp, start = 4.dp, end = 4.dp)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(
                    Brush.verticalGradient(0f to Color.Transparent, 0.08f to Color.Black, 0.78f to Color.Black, 1f to Color.Transparent),
                    blendMode = BlendMode.DstIn,
                )
            },
        state = state, contentPadding = PaddingValues(top = 8.dp, bottom = 90.dp), flingBehavior = rememberIosFling()
    ) {
        itemsIndexed(list) { index, line ->
            val color by animateColorAsState(
                Color.White.copy(alpha = if (!synced) 0.85f else if (index == current) 1f else 0.38f), label = "lyric",
            )
            Text(
                line.text, color = color, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                style = TextStyle(fontFamily = LockSfBold, fontSize = 25.sp, lineHeight = 31.sp, textAlign = TextAlign.Start),
            )
        }
    }
}
