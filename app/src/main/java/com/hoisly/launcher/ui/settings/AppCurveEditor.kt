package com.hoisly.launcher.ui.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoisly.launcher.ui.home.AppCurve
import com.hoisly.launcher.ui.shape.iosCorner
import kotlinx.coroutines.delay

/** Curve editor with a graph and a moving window, for app open / close only. */
@Composable
internal fun AppCurveEditor() {
    var closing by remember { mutableStateOf(false) }
    val points = if (closing) AppCurve.close else AppCurve.open
    val easing = CubicBezierEasing(points[0], points[1], points[2], points[3])
    val progress = remember { Animatable(0f) }
    LaunchedEffect(points, closing) {
        while (true) {
            progress.snapTo(if (closing) 1f else 0f)
            delay(350)
            progress.animateTo(if (closing) 0f else 1f, tween(550, easing = easing))
            delay(500)
        }
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Kurva sendiri", color = Color.White, fontSize = 17.sp, modifier = Modifier.weight(1f))
            IosSwitch(AppCurve.enabled, { AppCurve.enable(it) })
        }
        Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Buka", "Tutup").forEachIndexed { i, label ->
                Text(
                    label, color = Color.White, fontSize = 14.sp,
                    modifier = Modifier
                        .background(if (closing == (i == 1)) Color(0xFF007AFF) else Color(0xFF2C2C2E), iosCorner(9.dp))
                        .clickable { closing = i == 1 }
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                )
            }
        }
        Canvas(Modifier.fillMaxWidth().height(180.dp)) {
            // Left: the curve. Right: a window growing out of its icon.
            val side = minOf(size.width * 0.55f, size.height)
            var last = Offset(0f, side)
            for (i in 1..40) {
                val x = i / 40f
                val next = Offset(x * side, side - easing.transform(x) * side * 0.75f)
                drawLine(Color(0xFF0A84FF), last, next, strokeWidth = 3.dp.toPx())
                last = next
            }
            val t = progress.value
            val icon = 36.dp.toPx()
            val area = Size(size.width * 0.38f, size.height)
            val box = Size(icon + (area.width - icon) * t, icon + (area.height - icon) * t)
            drawRoundRect(
                Color.White,
                topLeft = Offset(size.width - area.width / 2 - box.width / 2, (size.height - box.height) / 2),
                size = box,
                cornerRadius = CornerRadius(10.dp.toPx() + 14.dp.toPx() * t),
            )
        }
        listOf("X1", "Y1", "X2", "Y2").forEachIndexed { i, name ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("$name ${"%.2f".format(points[i])}", color = Color.White, fontSize = 13.sp, modifier = Modifier.width(64.dp))
                Slider(
                    value = points[i],
                    onValueChange = { v -> AppCurve.set(closing, points.toMutableList().also { it[i] = v }) },
                    valueRange = if (i % 2 == 0) 0f..1f else 0f..1.3f,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
