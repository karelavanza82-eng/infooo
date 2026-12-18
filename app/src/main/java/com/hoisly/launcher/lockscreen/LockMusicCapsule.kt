package com.hoisly.launcher.lockscreen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
    /** 0 = capsule in place, 1 = capsule slid away to the left (notifications are spread open, its area is empty). */
    val away = Animatable(0f)
}

/**
 * Kapsul musik di antara senter dan kamera.
 *  - Geser kapsul ke KIRI: kapsul bergeser keluar dan notifikasi naik (terbuka); area kapsul jadi kosong.
 *  - Geser ke KANAN di area kosong itu: kapsul kembali kecil seperti semula dan notifikasi menutup.
 *  - Ketuk = pemutar besar + lirik.
 */
@Composable
internal fun LockMusicCapsule(
    item: MediaItem,
    state: MusicCardState,
    artAlpha: Float,
    onArtBounds: (Rect) -> Unit,
    onOpenFull: () -> Unit,
    expanded: Boolean = false,
    canExpand: Boolean = false,
    onExpandedChange: (Boolean) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val media by rememberUpdatedState(item)
    val canOpen by rememberUpdatedState(canExpand)
    val shape = RoundedCornerShape(50)
    // iOS-like spring: soft, slightly damped, no bounce overshoot at the end.
    val spec = spring<Float>(dampingRatio = 0.82f, stiffness = 330f)
    fun settle(to: Float) {
        val target = if (to >= 1f && !canOpen) 0f else to
        scope.launch { state.away.animateTo(target, spec) }
        onExpandedChange(target >= 1f)
    }
    // Follows the notification spread when it is opened / closed some other way (tap on the stack, swipe on the list).
    LaunchedEffect(expanded) { state.away.animateTo(if (expanded) 1f else 0f, spec) }
    Box(
        Modifier.fillMaxWidth().height(52.dp).pointerInput(Unit) {
            var last = 0f
            detectHorizontalDragGestures(
                onDragStart = { last = 0f },
                onDragEnd = { settle(if (last < -3f) 1f else if (last > 3f) 0f else if (state.away.value > 0.5f) 1f else 0f) },
                onDragCancel = { settle(if (state.away.value > 0.5f) 1f else 0f) },
                onHorizontalDrag = { change, d ->
                    change.consume()
                    last = d
                    // Finger left = capsule leaves, finger right = capsule comes back (resistance when nothing can open).
                    val k = if (!canOpen && d < 0f) 0.25f else 1f
                    scope.launch { state.away.snapTo((state.away.value - d * k / size.width.toFloat()).coerceIn(0f, 1f)) }
                },
            )
        },
    ) {
        Row(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    val a = state.away.value.coerceIn(0f, 1f)
                    // Slides out to the left while it shrinks and fades; comes back the same way.
                    translationX = -a * size.width * 0.55f
                    val sc = 1f - 0.12f * a
                    scaleX = sc; scaleY = sc
                    alpha = (1f - a * 1.25f).coerceIn(0f, 1f)
                }
                // Blur / kaca mengikuti setelan Hoisly.
                .wallpaperGlass(shape, tint = Color.Black.copy(alpha = 0.10f), border = Color.White.copy(alpha = 0.34f))
                .clickable(enabled = state.away.value < 0.05f) { onOpenFull() }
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
            // Same transport buttons as the big music card: plain white glyphs, no extra disc.
            CapsuleTransport(if (media.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, 30.dp) {
                MediaRepo.command(media.token, if (media.playing) MediaRepo.Cmd.PAUSE else MediaRepo.Cmd.PLAY)
            }
            CapsuleTransport(Icons.Rounded.FastForward, 28.dp) { MediaRepo.command(media.token, MediaRepo.Cmd.NEXT) }
        }
    }
}

@Composable
private fun CapsuleTransport(icon: androidx.compose.ui.graphics.vector.ImageVector, size: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    Box(Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(size))
    }
}
