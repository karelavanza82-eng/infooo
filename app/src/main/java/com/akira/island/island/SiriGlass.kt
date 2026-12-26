package com.akira.island.island

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.os.Build
import android.view.Display
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.hoisly.launcher.ui.glass.WallpaperBlur
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val DOWN = 8

private fun Context.accessibility(): AccessibilityService? {
    var c: Context? = this
    while (c != null) {
        if (c is AccessibilityService) return c
        c = (c as? ContextWrapper)?.baseContext
    }
    return null
}

/** Satu potret layar kecil yang di-blur di CPU, supaya tetap blur walau window blur HP mati. */
private fun shoot(service: AccessibilityService, done: (ImageBitmap) -> Unit) {
    if (Build.VERSION.SDK_INT < 30) return
    runCatching {
        service.takeScreenshot(Display.DEFAULT_DISPLAY, service.mainExecutor,
            object : AccessibilityService.TakeScreenshotCallback {
                override fun onSuccess(result: AccessibilityService.ScreenshotResult) {
                    val buffer = result.hardwareBuffer
                    runCatching {
                        val hw = Bitmap.wrapHardwareBuffer(buffer, result.colorSpace) ?: return@runCatching
                        val soft = hw.copy(Bitmap.Config.ARGB_8888, false)
                        val small = Bitmap.createScaledBitmap(soft, soft.width / DOWN, soft.height / DOWN, true)
                        done(WallpaperBlur.blurCopy(small, 4).asImageBitmap())
                    }
                    buffer.close()
                }
                override fun onFailure(errorCode: Int) = Unit
            })
    }
}

/** Kartu island: latar blur, hitam di atas, warna ala Siri yang bergerak di bawah. */
internal fun Modifier.siriGlass(base: Color, animate: Boolean): Modifier = composed {
    val context = LocalContext.current
    val view = LocalView.current
    var picture by remember { mutableStateOf<ImageBitmap?>(null) }
    val origin = remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(Unit) { context.accessibility()?.let { s -> shoot(s) { picture = it } } }
    val phase = if (animate) rememberInfiniteTransition(label = "siri").animateFloat(
        0f, (2 * PI).toFloat(),
        infiniteRepeatable(tween(2250, easing = LinearEasing), RepeatMode.Restart), label = "phase")
    else null
    onGloballyPositioned {
        val screen = IntArray(2)
        view.getLocationOnScreen(screen)
        origin.value = it.positionInRoot() + Offset(screen[0].toFloat(), screen[1].toFloat())
    }.drawBehind {
        picture?.let { p ->
            drawImage(p,
                srcOffset = IntOffset((origin.value.x / DOWN).roundToInt(), (origin.value.y / DOWN).roundToInt()),
                srcSize = IntSize((size.width / DOWN).roundToInt(), (size.height / DOWN).roundToInt()),
                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
        }
        drawRect(Brush.verticalGradient(
            0f to base.copy(alpha = 1f),
            0.6f to base.copy(alpha = 0.96f),
            0.82f to base.copy(alpha = 0.72f),
            1f to base.copy(alpha = 0.3f)))
        val t = phase?.value ?: 0f
        siriEdge(t, minOf(size.height * 0.28f, 32.dp.toPx()))
    }
}

/** Satu keadaan cahaya, diambil dari video referensi tiap 0,25 detik. */
private class Light(val core: Long, val side: Long, val power: Float, val x: Float)

private val lights = arrayOf(
    Light(0xFFF3E9C4, 0xFF7FD0FF, 0.90f, 0.50f), Light(0xFFF0BE94, 0xFF5FA8E0, 0.65f, 0.50f),
    Light(0xFFB98D80, 0xFF5C86B8, 0.45f, 0.47f), Light(0xFF9A9AC0, 0xFF4A7FBF, 0.45f, 0.42f),
    Light(0xFF8FC0F0, 0xFF2F7FC8, 0.65f, 0.45f), Light(0xFFA8E4FF, 0xFF2A9BE0, 0.90f, 0.40f),
    Light(0xFFD8F6FF, 0xFF35A8E8, 1.00f, 0.45f), Light(0xFFEDF8E8, 0xFF4AB4E8, 1.00f, 0.52f),
    Light(0xFFF6E8C8, 0xFF6CC4F0, 0.95f, 0.52f),
)

/** Pendar lembut yang pipih di bibir bawah. [t] berputar 0..2π. */
internal fun DrawScope.siriEdge(t: Float, band: Float) {
    val w = size.width
    if (w <= 0f || band <= 0f) return
    val at = (t / (2f * PI.toFloat())).coerceIn(0f, 1f) * lights.size
    val i = at.toInt() % lights.size
    val a = lights[i]
    val b = lights[(i + 1) % lights.size]
    val f = at - at.toInt()
    val core = lerp(Color(a.core), Color(b.core), f)
    val side = lerp(Color(a.side), Color(b.side), f)
    val power = a.power + (b.power - a.power) * f
    val x = a.x + (b.x - a.x) * f
    fun glow(cx: Float, rx: Float, ry: Float, color: Color, alpha: Float) {
        val center = Offset(w * cx, size.height)
        scale(1f, ry / rx, center) {
            drawCircle(Brush.radialGradient(
                0f to color.copy(alpha = alpha), 0.5f to color.copy(alpha = alpha * 0.45f), 1f to Color.Transparent,
                center = center, radius = rx), rx, center, blendMode = BlendMode.Screen)
        }
    }
    glow(x, w * 0.55f, band, side, 0.55f * power)
    glow(x - 0.22f, w * 0.30f, band * 0.75f, side, 0.60f * power)
    glow(x + 0.06f, w * 0.32f, band * 0.65f, core, 0.80f * power)
    glow(x + 0.04f, w * 0.26f, band * 0.22f, Color.White, 0.75f * power)
}
