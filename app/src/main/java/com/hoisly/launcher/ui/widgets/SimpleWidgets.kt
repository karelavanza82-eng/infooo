package com.hoisly.launcher.ui.widgets

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.Icon
import com.hoisly.launcher.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.R
import com.hoisly.launcher.data.WidgetEntry
import com.hoisly.launcher.data.WidgetPhotos
import com.hoisly.launcher.data.WidgetSize
import com.hoisly.launcher.ui.icon.AppIconImage

// region Battery

private val BatteryGreen = Color(0xFF30D158)
private val BatteryRed = Color(0xFFFF453A)
private val RingTrack = Color(0xFF8E8E93)

/** Battery level (0..100) and charging state, from the sticky battery broadcast. */
private data class BatteryStatus(val level: Int, val charging: Boolean)

@Composable
private fun rememberBattery(): BatteryStatus {
    val context = LocalContext.current
    var status by remember { mutableStateOf(BatteryStatus(0, false)) }
    DisposableEffect(context) {
        fun update(intent: Intent?) {
            intent ?: return
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, 0)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
            val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
            status = BatteryStatus(level * 100 / scale, plugged)
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = update(intent)
        }
        update(context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED)))
        onDispose { context.unregisterReceiver(receiver) }
    }
    return status
}

/** Small "Status": a ring around a phone glyph and the charge in big digits, as in iOS27L. */
@Composable
internal fun BatteryWidget() {
    val battery = rememberBattery()
    val color = if (battery.level <= LOW_BATTERY && !battery.charging) BatteryRed else BatteryGreen
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Box(Modifier.size(68.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 7.dp.toPx()
                val inset = stroke / 2
                val arcSize = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
                val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
                drawArc(RingTrack, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
                drawArc(color, -90f, 360f * battery.level / 100f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            }
            Icon(Icons.Rounded.Smartphone, null, tint = Color.White.copy(alpha = 0.5f), modifier = Modifier.size(28.dp))
            if (battery.charging) {
                Icon(
                    Icons.Rounded.Bolt,
                    null,
                    tint = LocalWidgetForeground.current,
                    modifier = Modifier
                        .size(16.dp)
                        .align(Alignment.TopCenter)
                        .offset(y = (-6).dp)
                        .background(Color(0xFF1C1C1D), CircleShape),
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Text("${battery.level}%", color = LocalWidgetForeground.current, fontSize = 40.sp, fontWeight = FontWeight.Light)
    }
}

/** Tall pill (1x2): the ring with the phone glyph on top, the charge below, like the blue reference home screen. */
@Composable
internal fun TallBatteryWidget() {
    val battery = rememberBattery()
    val color = if (battery.level <= LOW_BATTERY && !battery.charging) BatteryRed else BatteryGreen
    Column(Modifier.fillMaxSize().padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
        Box(Modifier.size(54.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 6.dp.toPx()
                val arcSize = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
                val topLeft = androidx.compose.ui.geometry.Offset(stroke / 2, stroke / 2)
                drawArc(RingTrack, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
                drawArc(color, -90f, 360f * battery.level / 100f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            }
            Icon(Icons.Rounded.Smartphone, null, tint = LocalWidgetForeground.current.copy(alpha = 0.85f), modifier = Modifier.size(24.dp))
        }
        Text("${battery.level}%", color = LocalWidgetForeground.current, fontSize = 20.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

private const val LOW_BATTERY = 20

// endregion

// region Photo

/** The photo chosen for this widget, filling the card; a prompt to pick one otherwise. */
@Composable
internal fun PhotoWidget(entry: WidgetEntry) {
    val context = LocalContext.current
    // Starts from the in-memory copy so a card that just slid into a Smart Stack draws the photo on its very first
    // frame instead of flashing the placeholder (that flash looked like glitching while swiping).
    // The generation changes when a preset replaced the photo files: the same widget id and stamp can then hold another picture.
    val generation = WidgetPhotos.generation
    val image: ImageBitmap? by produceState<ImageBitmap?>(
        if (entry.photo == null) null else WidgetPhotos.cached(entry.id)?.asImageBitmap(), entry.id, entry.photo, generation,
    ) {
        val loaded = if (entry.photo == null) null else WidgetPhotos.load(context, entry.id)?.asImageBitmap()
        if (loaded != null || entry.photo == null || generation > 0) value = loaded
    }
    val photo = image
    if (photo != null) {
        // The photo (or a video's first frame) stays underneath, so there is never a blank card while the video starts.
        Box(Modifier.fillMaxSize()) {
            // Transparent pictures are fitted whole (never cropped) on nothing: no card, no edges.
            val video = remember(entry.id, entry.photo, generation) { WidgetPhotos.video(context, entry.id).takeIf { it.isFile } }
            // A video is never a cut-out: it fills the rounded card edge to edge (centre crop).
            val transparent = remember(photo, video) { video == null && photo.asAndroidBitmap().hasAlpha() }
            Image(photo, contentDescription = null, contentScale = if (transparent) ContentScale.Fit else ContentScale.Crop, modifier = Modifier.fillMaxSize())
            // Only real placed widgets play; the gallery previews have no photo stamp.
            if (video != null && entry.photo != null) WidgetVideo(video, entry.photo)
        }
        return
    }
    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(Color(0xFF3A3A3C), Color(0xFF1C1C1E)))),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val iconOnly = entry.size == WidgetSize.Tall || entry.size == WidgetSize.Pill || entry.size == WidgetSize.Strip
        Icon(Icons.Rounded.AddPhotoAlternate, null, tint = LocalWidgetForeground.current, modifier = Modifier.size(if (iconOnly) 30.dp else 34.dp))
        if (!iconOnly) {
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.widget_choose_photo), color = LocalWidgetForeground.current, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

// endregion

// region Suggestions

/** "App Suggestion": the most used apps, 2×2 (small) or 4×2 (medium). Tapping one opens it. */
@Composable
internal fun SuggestionsWidget(size: WidgetSize) {
    val apps = LocalWidgetEnvironment.current.suggestions.take(size.suggestionCount())
    val columns = if (size == WidgetSize.Small) 2 else 4
    Column(
        Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        apps.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                row.forEach { AppIconImage(it, size = 64.dp) }
                repeat(columns - row.size) { Spacer(Modifier.size(64.dp)) }
            }
        }
    }
}

// endregion
