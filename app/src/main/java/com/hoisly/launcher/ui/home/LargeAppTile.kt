package com.hoisly.launcher.ui.home

import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.*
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
    // Ikon kaca (Clear / White / Frosted): seluruh kotak panjang jadi satu kaca, tanpa latar gelap.
    val glassIcon = loader.tileColor == com.hoisly.launcher.ui.icon.CLEAR_TILE_COLOR ||
        (loader.tileColor == null && !com.hoisly.launcher.ui.icon.IosIconPack.staysColored(entry.app.packageName) &&
            loader.packVariant.let {
                it == com.hoisly.launcher.ui.icon.IosIconPack.Variant.White || it == com.hoisly.launcher.ui.icon.IosIconPack.Variant.Frosted
            })
    if (glassIcon) {
        Box(modifier.size(body)) {
            AppIconImage(entry.app, size = slot.iconSize, dimmed = dimmed, badge = badge, body = body)
        }
        return
    }
    val shades by produceState(listOf(Color(0xFF1C1C1E), Color(0xFF1C1C1E)), entry.app.key, loader.cacheKey(entry.app, px)) {
        val bitmap = (loader.cached(entry.app, px) ?: loader.load(entry.app, px))?.asAndroidBitmap() ?: return@produceState
        val readable = bitmap.copy(android.graphics.Bitmap.Config.ARGB_8888, false) ?: return@produceState
        val samples = listOf(1, 3, 6, 9, 11).map { readable.getPixel(readable.width / 10, readable.height * it / 12) }
        if (samples.all { android.graphics.Color.alpha(it) > 200 }) value = samples.map { Color(it) }
    }
    Box(
        modifier.size(body).drawBehind {
            // Gradasi disejajarkan dengan posisi ikon di tengah, supaya kotaknya menyatu.
            val icon = slot.iconSize.toPx()
            val top = (size.height - icon) / 2f
            drawRoundRect(
                Brush.verticalGradient(shades, startY = top + icon / 12f, endY = top + icon * 11f / 12f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(icon * 0.26f),
            )
        },
        contentAlignment = Alignment.Center,
    ) {
        AppIconImage(entry.app, size = slot.iconSize, dimmed = dimmed, badge = badge)
    }
}
