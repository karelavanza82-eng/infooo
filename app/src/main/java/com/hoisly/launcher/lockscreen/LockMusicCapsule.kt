package com.hoisly.launcher.lockscreen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.controlcenter.MediaItem
import com.hoisly.launcher.controlcenter.MediaRepo
import kotlinx.coroutines.launch

class MusicCardState {
    val t = Animatable(0f)
}

/** Kapsul musik di antara senter dan kamera. Usap ke atas = kartu, ke bawah = kapsul, ketuk = tile besar + lirik. */
@Composable
internal fun LockMusicCapsule(
    item: MediaItem,
    state: MusicCardState,
    artAlpha: Float,
    onArtBounds: (Rect) -> Unit,
    onOpenFull: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val media by rememberUpdatedState(item)
    val shape = RoundedCornerShape(50)
    fun settle(to: Float) {
        scope.launch { state.t.animateTo(to, spring(dampingRatio = 0.85f, stiffness = 260f)) }
    }
    Box(
        Modifier.fillMaxWidth().height(52.dp).pointerInput(Unit) {
            var delta = 0f
            detectVerticalDragGestures(
                onDragStart = { delta = 0f },
                onDragEnd = { settle(if (delta < -4f) 1f else if (delta > 4f) 0f else if (state.t.value > 0.5f) 1f else 0f) },
                onDragCancel = { settle(if (state.t.value > 0.5f) 1f else 0f) },
                onVerticalDrag = { change, d ->
                    change.consume()
                    delta = d
                    scope.launch { state.t.snapTo((state.t.value - d / 160.dp.toPx()).coerceIn(0f, 1f)) }
                },
            )
        },
    ) {
        Row(
            Modifier.fillMaxSize()
                .graphicsLayer { alpha = 1f - state.t.value.coerceIn(0f, 1f) }
                // Blur / kaca mengikuti setelan Hoisly.
                .wallpaperGlass(shape, tint = Color.Black.copy(alpha = 0.10f), border = Color.White.copy(alpha = 0.34f))
                .clickable { if (state.t.value < 0.5f) onOpenFull() }
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(40.dp).onGloballyPositioned { onArtBounds(it.boundsInRoot()) }
                    .graphicsLayer { alpha = artAlpha }.clip(CircleShape).background(Color.White.copy(alpha = 0.16f)),
            ) {
                val art = media.art
                if (art != null) Image(art, null, Modifier.size(40.dp), contentScale = ContentScale.Crop)
            }
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(media.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(media.artist, color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f))
                    .clickable { if (state.t.value < 0.5f) MediaRepo.command(media.token, if (media.playing) MediaRepo.Cmd.PAUSE else MediaRepo.Cmd.PLAY) },
                contentAlignment = Alignment.Center,
            ) {
                Text(if (media.playing) "❚❚" else "▶", color = Color.White, fontSize = 14.sp)
            }
        }
    }
}
