package com.hoisly.launcher.lockscreen

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import kotlin.math.min

/** Jam lockscreen warna solid, tanpa kaca. */
@Composable
internal fun HoislySolidClock(
    text: String,
    color: Color,
    modifier: Modifier,
    fontRes: Int,
    weight: Float,
    stretch: Boolean,
    /** Kalau diisi, angka digambar oleh ini (mis. kaca bening) sebagai ganti warna solid. */
    paintGlyph: (androidx.compose.ui.graphics.drawscope.DrawScope.(Path) -> Unit)? = null,
    squash: () -> Float,
) {
    val context = LocalContext.current
    val typeface = rememberClockTypeface(fontRes)
    val variable = isVariableClockFont(fontRes)
    val latestSquash by rememberUpdatedState(squash)
    val squashStep = remember { derivedStateOf { Math.round(latestSquash() * 100f) / 100f } }
    val base = remember(text, typeface, weight, ClockGlassParams.gap) {
        if (variable) SfVar.outline(context, text, weight, 0f, 0f, isTallClockFont(fontRes)) else clockOutline(typeface, text, weight, false)
    }
    val barUnits = remember(typeface) { barThickness(typeface) }

    Spacer(
        modifier
            .drawWithCache {
                val q = if (variable && stretch) squashStep.value.coerceIn(0f, 1f) else 0f
                val minH = minOf(size.height, size.width * SfVar.minHeight(isTallClockFont(fontRes)) / SfVar.BOX_W)
                val outline = if (variable && stretch && size.width > 0f && size.height > 0f) {
                    SfVar.outline(context, text, weight, size.width, size.height - (size.height - minH) * q, isTallClockFont(fontRes))
                } else base
                val bounds = outline.second
                if (bounds.width() <= 0f || bounds.height() <= 0f || size.width <= 0f || size.height <= 0f) {
                    return@drawWithCache onDrawBehind {}
                }
                var sx = size.width / bounds.width()
                var sy = size.height / bounds.height()
                val free = stretch && !variable
                if (!free) { sx = min(sx, sy); sy = sx }
                val dx = if (free) -bounds.left * sx else (size.width - bounds.width() * sx) / 2f - bounds.left * sx
                val dy = -bounds.top * sy
                var glyph = Path(outline.first).apply {
                    transform(Matrix().apply { setScale(sx, sy); postTranslate(dx, dy) })
                }
                if (stretch && isUniformStrokeFont(fontRes)) glyph = keepBarThickness(glyph, barUnits, sx, sy, weight)

                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color.toArgb() }

                onDrawBehind {
                    if (paintGlyph != null) paintGlyph(glyph) else drawIntoCanvas { c ->
                        val canvas = c.nativeCanvas
                        canvas.drawPath(glyph, paint)
                    }
                }
            },
    )
}

