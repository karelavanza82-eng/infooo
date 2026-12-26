package com.hoisly.launcher.controlcenter

/* Kaca CC memakai Kyant0/backdrop (Apache 2.0), disalin di ui/kyantbackdrop. */

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.hoisly.launcher.ui.kyantbackdrop.backdrops.LayerBackdrop
import com.hoisly.launcher.ui.kyantbackdrop.drawBackdrop
import com.hoisly.launcher.ui.kyantbackdrop.effects.blur
import com.hoisly.launcher.ui.kyantbackdrop.effects.lens
import com.hoisly.launcher.ui.kyantbackdrop.effects.vibrancy
import com.hoisly.launcher.ui.kyantbackdrop.highlight.Highlight

/** Non-null hanya saat gaya kaca "Cair" aktif di Android 13+. */
val LocalCcKyant = staticCompositionLocalOf<LayerBackdrop?> { null }

// Setelan tampilan: ubah di sini.
private val KYANT_BLUR = 4.dp
private val KYANT_LENS_HEIGHT = 14.dp
private val KYANT_LENS_AMOUNT = 28.dp

fun Modifier.kyantCcGlass(backdrop: LayerBackdrop, shape: CornerBasedShape, tint: Color): Modifier =
    this.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            blur(KYANT_BLUR.toPx())
            // Lensa tidak boleh melebihi setengah sisi terpendek (tombol kecil).
            val half = size.minDimension / 2f
            lens(
                refractionHeight = minOf(KYANT_LENS_HEIGHT.toPx(), half * 0.6f),
                refractionAmount = minOf(KYANT_LENS_AMOUNT.toPx(), half),
                depthEffect = true,
            )
        },
        highlight = { Highlight.Default },
        shadow = null,
        onDrawSurface = { drawRect(tint) },
    ).clip(shape)
