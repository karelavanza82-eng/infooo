package com.hoisly.launcher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import com.hoisly.launcher.data.AppEntry
import com.hoisly.launcher.ui.icon.AppIconImage
import com.hoisly.launcher.ui.icon.IconBadge
import com.hoisly.launcher.ui.icon.LocalIconLoader

/** Tall / wide / big icon: a tile in the icon's own background colour with the icon centred. */
@Composable
internal fun LargeAppTile(entry: AppEntry, body: DpSize, slot: IconSlot, modifier: Modifier, dimmed: Boolean, badge: IconBadge) {
    val loader = LocalIconLoader.current
    val px = with(LocalDensity.current) { slot.iconSize.roundToPx() }.coerceAtLeast(1)
    val tile by produceState(Color(0xFF1C1C1E), entry.app.key, loader.cacheKey(entry.app, px)) {
        val bitmap = (loader.cached(entry.app, px) ?: loader.load(entry.app, px))?.asAndroidBitmap() ?: return@produceState
        val readable = bitmap.copy(android.graphics.Bitmap.Config.ARGB_8888, false) ?: return@produceState
        val sample = readable.getPixel(readable.width / 2, readable.height / 12)
        if (android.graphics.Color.alpha(sample) > 200) value = Color(sample)
    }
    Box(
        modifier.size(body).background(tile, RoundedCornerShape(slot.iconSize * 0.26f)),
        contentAlignment = Alignment.Center,
    ) {
        AppIconImage(entry.app, size = slot.iconSize, dimmed = dimmed, badge = badge)
    }
}
