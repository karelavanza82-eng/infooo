package com.hoisly.launcher.lockscreen

import android.content.Context
import android.graphics.Bitmap
import android.hardware.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.awaitCancellation

/** Wallpaper 3D: parallax dari sensor. Sensor hanya hidup saat fitur ON dan layar terlihat. */
internal object Lock3d {
    const val SCALE = 1.14f
    var on by mutableStateOf(false)
        private set
    var tilt by mutableStateOf(Offset.Zero)
        private set
    private fun prefs(c: Context) = c.getSharedPreferences("lock3d", Context.MODE_PRIVATE)
    fun toggle(c: Context) { on = !on; prefs(c).edit().putBoolean("on", on).apply() }
    fun scale() = if (on) SCALE else 1f
    fun shift(w: Float, h: Float) = if (on) Offset(tilt.x * w * 0.06f, tilt.y * h * 0.025f) else Offset.Zero

    fun subjectScale() = if (on) SCALE * 1.04f else 1f
    fun subjectShift(w: Float, h: Float) = shift(w, h) * -0.8f

    /** Wallpaper dengan bekas objek ditambal, supaya objek bisa bergerak terpisah dari latar. */
    @Composable
    fun rememberFilled(wall: ImageBitmap?, subject: ImageBitmap?): ImageBitmap? {
        val out by produceState<ImageBitmap?>(null, wall, subject, on) {
            value = null
            if (on && wall != null && subject != null) value = withContext(Dispatchers.Default) {
                runCatching { fill(wall.asAndroidBitmap(), subject.asAndroidBitmap()) }.getOrNull()
            }
        }
        return out
    }

    private fun fill(wall: Bitmap, subject: Bitmap): ImageBitmap {
        val base = wall.copy(Bitmap.Config.ARGB_8888, true)
        val w = 120
        val h = (w * base.height / base.width).coerceAtLeast(1)
        fun small(b: Bitmap) = IntArray(w * h).also {
            Bitmap.createScaledBitmap(b.copy(Bitmap.Config.ARGB_8888, false), w, h, true).getPixels(it, 0, w, 0, 0, w, h)
        }
        val px = small(base)
        val mask = small(subject)
        fun near(i: Int) = intArrayOf(i - 1, i + 1, i - w, i + w).filter { it in px.indices }
        // Lebarkan lubang 2 piksel supaya pinggiran objek tidak tertinggal.
        var hole = BooleanArray(w * h) { (mask[it] ushr 24) > 24 }
        repeat(2) { val old = hole; hole = BooleanArray(w * h) { i -> old[i] || near(i).any { old[it] } } }
        val known = BooleanArray(w * h) { !hole[it] }
        repeat(w + h) {
            val ready = mutableListOf<Int>()
            for (i in px.indices) if (!known[i]) {
                val n = near(i).filter { known[it] }
                if (n.isNotEmpty()) {
                    px[i] = android.graphics.Color.rgb(
                        n.sumOf { (px[it] shr 16) and 255 } / n.size,
                        n.sumOf { (px[it] shr 8) and 255 } / n.size,
                        n.sumOf { px[it] and 255 } / n.size,
                    )
                    ready += i
                }
            }
            ready.forEach { known[it] = true }
        }
        for (i in px.indices) if (!hole[i]) px[i] = 0
        val patch = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(base).drawBitmap(patch, null, android.graphics.Rect(0, 0, base.width, base.height), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
        return base.asImageBitmap()
    }

    private const val COLS = 12
    private const val ROWS = 24

    /** Center-crop seperti Image biasa; bagian bawah (dekat) bergerak searah, bagian atas (jauh) berlawanan. */
    @Composable
    fun DepthWallpaper(image: ImageBitmap, modifier: Modifier) {
        val bitmap = remember(image) { image.asAndroidBitmap() }
        val verts = remember { FloatArray((COLS + 1) * (ROWS + 1) * 2) }
        val paint = remember { android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG) }
        Canvas(modifier) {
            val zoom = maxOf(size.width / bitmap.width, size.height / bitmap.height)
            val dw = bitmap.width * zoom
            val dh = bitmap.height * zoom
            val s = shift(size.width, size.height)
            var i = 0
            for (row in 0..ROWS) {
                val f = row.toFloat() / ROWS
                val depth = -0.4f + 1.4f * f * f * (3f - 2f * f)
                for (col in 0..COLS) {
                    verts[i++] = (size.width - dw) / 2f + dw * col / COLS + s.x * depth
                    verts[i++] = (size.height - dh) / 2f + dh * f + s.y * depth
                }
            }
            drawContext.canvas.nativeCanvas.drawBitmapMesh(bitmap, COLS, ROWS, verts, 0, null, 0, paint)
        }
    }

    @Composable
    fun Sensors() {
        val context = LocalContext.current
        val owner = LocalLifecycleOwner.current
        LaunchedEffect(Unit) { on = prefs(context).getBoolean("on", false) }
        LaunchedEffect(on, owner) {
            if (!on) return@LaunchedEffect
            val manager = context.getSystemService(SensorManager::class.java) ?: return@LaunchedEffect
            val sensor = manager.getDefaultSensor(Sensor.TYPE_GRAVITY)
                ?: manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return@LaunchedEffect
            owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                var base: Offset? = null
                val listener = object : SensorEventListener {
                    override fun onSensorChanged(e: SensorEvent) {
                        val now = Offset(e.values[0] / 9.81f, e.values[2] / 9.81f)
                        val b = base?.let { it + (now - it) * 0.004f } ?: now
                        base = b
                        val goal = Offset(((now.x - b.x) * 4.5f).coerceIn(-1f, 1f), ((now.y - b.y) * 3f).coerceIn(-1f, 1f))
                        val next = tilt + (goal - tilt) * 0.2f
                        // Diam = tidak menggambar ulang (hemat baterai, tidak panas).
                        if ((next - tilt).getDistanceSquared() > 0.00002f) tilt = next
                    }
                    override fun onAccuracyChanged(s: Sensor, a: Int) = Unit
                }
                manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
                try { awaitCancellation() } finally { manager.unregisterListener(listener); tilt = Offset.Zero }
            }
        }
    }

    /** Ikon kubus; dicoret kalau 3D mati. */
    @Composable
    fun Icon() = Canvas(Modifier.size(28.dp)) {
        val w = size.width
        fun p(x: Float, y: Float) = Offset(x * w, y * w)
        val line = w * 0.08f
        val hex = listOf(p(.5f, .04f), p(.9f, .27f), p(.9f, .73f), p(.5f, .96f), p(.1f, .73f), p(.1f, .27f))
        val path = Path().apply { moveTo(hex[0].x, hex[0].y); hex.drop(1).forEach { lineTo(it.x, it.y) }; close() }
        drawPath(path, Color.White, style = Stroke(line))
        listOf(1, 3, 5).forEach { drawLine(Color.White, p(.5f, .5f), hex[it], line) }
        if (!on) drawLine(Color.White, p(.08f, .08f), p(.92f, .92f), line * 1.4f, StrokeCap.Round)
    }
}
