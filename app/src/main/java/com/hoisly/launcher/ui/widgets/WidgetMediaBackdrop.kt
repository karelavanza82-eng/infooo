package com.hoisly.launcher.ui.widgets

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.hoisly.launcher.data.WidgetEntry
import com.hoisly.launcher.data.WidgetKind
import com.hoisly.launcher.data.WidgetPhotos

/** Widgets that can take the person's own photo or video as the background (Photo, Countdown and AlbumArt already have their own art). */
internal val WidgetKind.supportsMediaBackground: Boolean
    get() = this !in setOf(WidgetKind.Photo, WidgetKind.AlbumArt, WidgetKind.BoldClock, WidgetKind.Countdown, WidgetKind.CountdownList)

/**
 * Photo or looping video behind a widget's own content. The photo (or the video's first frame) stays underneath, so
 * there is never a blank card while the video starts; a light dark veil keeps the text readable on any picture.
 */
@Composable
internal fun WidgetMediaBackdrop(entry: WidgetEntry) {
    val context = LocalContext.current
    val generation = WidgetPhotos.generation
    val image: ImageBitmap? by produceState<ImageBitmap?>(
        WidgetPhotos.cached(entry.id)?.asImageBitmap(), entry.id, entry.photo, generation,
    ) {
        val loaded = WidgetPhotos.load(context, entry.id)?.asImageBitmap()
        if (loaded != null || generation > 0) value = loaded
    }
    val video = remember(entry.id, entry.photo, generation) { WidgetPhotos.video(context, entry.id).takeIf { it.isFile } }
    Box(Modifier.fillMaxSize().background(Color(0xFF1C1C1E))) {
        image?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        if (video != null) WidgetVideo(video, entry.photo)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.18f)))
    }
}
