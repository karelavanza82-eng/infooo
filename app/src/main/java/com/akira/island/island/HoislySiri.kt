package com.akira.island.island

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import com.akira.island.data.IslandSettings
import com.hoisly.launcher.data.WeatherPlace
import com.hoisly.launcher.data.WeatherRepository
import java.util.Locale
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlin.math.*

/** Swipe down on the idle island: pill -> glass orb -> thinking pill -> spoken answer card. */
@SuppressLint("ViewConstructor", "DiscouragedApi")
internal class HoislySiri private constructor(context: Context, private val s: IslandSettings) : View(context) {
    private val wm = context.getSystemService(WindowManager::class.java)
    private val d = resources.displayMetrics.density
    private val w = min(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels).toFloat()
    private val start = SystemClock.uptimeMillis()
    private var closing = 0L
    private var spoken = false
    private var chimed = false
    private var downY = 0f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val face: Typeface = resources.getIdentifier("ios_sf_bold", "font", context.packageName)
        .takeIf { it != 0 }?.let { resources.getFont(it) } ?: Typeface.DEFAULT_BOLD
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = face; color = Color.WHITE }

    private val pool = SoundPool.Builder().setMaxStreams(2).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT).build()).build()
    private val listen: Int
    private val done: Int
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private var message = ""
    private var city = ""
    private var degrees = "--°"
    private var sky = ""
    private var range = ""
    private val weather = WeatherRepository.get(context)
    private val scope = MainScope()
    private var loading = true
    private var clips = emptyList<Int>()
    private var voice: MediaPlayer? = null

    init {
        readWeather()
        scope.launch {
            // First use: follow the device location. A city the user picked stays as it is.
            if (weather.state.value.place == null && weather.hasLocationPermission()) {
                weather.setPlace(WeatherPlace("", Double.NaN, Double.NaN, current = true))
            } else {
                weather.refresh()
            }
            loading = false
        }
        fun raw(n: String) = resources.getIdentifier(n, "raw", context.packageName)
        listen = pool.load(context, raw("hs_listen"), 1)
        done = pool.load(context, raw("hs_done"), 1)
        pool.setOnLoadCompleteListener { p, id, status -> if (status == 0 && id == listen) p.play(id, 1f, 1f, 1, 0, 1f) }
        tts = TextToSpeech(context.applicationContext) { ttsReady = it == TextToSpeech.SUCCESS }
    }

    private fun readWeather() {
        val state = weather.state.value
        val forecast = state.forecast
        val place = state.place
        if (forecast == null || place == null) {
            city = "Weather"
            message = if (loading && weather.hasLocationPermission()) "Hiosly. Checking your local weather."
            else "Hiosly. Turn on location in Hoisly weather settings to see your weather."
            return
        }
        fun value(c: Double) = (if (state.fahrenheit) c * 9 / 5 + 32 else c).roundToInt()
        val unit = if (state.fahrenheit) "F" else "C"
        city = place.name.ifBlank { "Your location" }
        degrees = "${value(forecast.temperature)}°"
        sky = forecast.condition.name.replace(Regex("(?<=[a-z])(?=[A-Z])"), " ")
        range = "H:${value(forecast.todayMax)}° L:${value(forecast.todayMin)}°"
        // Recorded Emma voice (Celsius only); anything else falls back to the phone's text-to-speech.
        val temp = forecast.temperature.roundToInt()
        val names = listOf("hv_intro", "hv_c_" + forecast.condition.name.lowercase(Locale.US),
            "hv_t_" + temp.toString().replace("-", "m"))
        val found = names.map { resources.getIdentifier(it, "raw", context.packageName) }
        clips = if (state.fahrenheit || found.any { it == 0 }) emptyList() else found
        message = "Hiosly. It's currently ${sky.lowercase(Locale.US)} and $degrees$unit in $city."
    }

    private fun ease(a: Float, b: Float, t: Float): Float {
        val x = ((t - a) / (b - a)).coerceIn(0f, 1f)
        return 1f - (1f - x).pow(3)
    }
    private fun mix(a: Float, b: Float, f: Float) = a + (b - a) * f

    override fun onDraw(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        val t = (now - start) / 1000f
        val c = if (closing == 0L) 0f else ease(0f, .35f, (now - closing) / 1000f)
        if (c >= 1f) { post { dismiss() }; return }

        val pw = s.width * d
        val ph = s.height * d
        val top = s.topOffset * d
        val orb = ease(.05f, .55f, t)
        // liquid drop: overshoot, then settle
        val drop = 1f - exp(-6f * t) * cos(13f * t)
        val wide = ease(2.75f, 3.05f, t)
        val card = ease(4.5f, 5.0f, t)
        var bw = mix(mix(mix(pw, w * .36f, drop), w * .53f, wide), w * .93f, card)
        var bh = mix(mix(mix(ph, w * .29f, drop), w * .145f, wide), w * .62f, card)
        bw = mix(bw, pw, c); bh = mix(bh, ph, c)
        val cx = width / 2f + s.offsetX * d * (1f - card)
        val box = RectF(cx - bw / 2, top, cx + bw / 2, top + bh)
        val r = min(bh / 2, w * .13f)

        val glass = orb * (1f - wide) * (1f - c)
        paint.style = Paint.Style.FILL
        if (glass > .01f) {
            drawOrb(canvas, box, t, glass)
        } else {
            paint.color = Color.BLACK
            canvas.drawRoundRect(box, r, r, paint)
        }

        val dots = wide * (1f - card) * (1f - c)
        if (dots > .01f) {
            val x = box.left + bh * .55f
            val y = box.centerY()
            repeat(8) { i ->
                val a = i * (PI / 4).toFloat()
                val f = ((i / 8f - t * 1.3f) % 1f + 1f) % 1f
                paint.color = Color.argb((255 * dots * (.2f + .8f * f)).toInt(), 255, 255, 255)
                canvas.drawCircle(x + cos(a) * 7 * d, y + sin(a) * 7 * d, (1f + f * 1.3f) * d, paint)
            }
        }

        if (!spoken) readWeather()
        val show = ease(4.7f, 5.2f, t) * (1f - c)
        if (show > .01f) {
            canvas.save(); canvas.clipRect(box)
            val tw = (w * .8f).toInt()
            text.textSize = w * .046f; text.alpha = (255 * show).toInt()
            val layout = StaticLayout.Builder.obtain(message, 0, message.length, text, tw)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setMaxLines(3).build()
            canvas.save(); canvas.translate(cx - tw / 2f, top + w * .07f); layout.draw(canvas); canvas.restore()

            val k = RectF(cx - w * .43f, top + w * .29f, cx + w * .43f, top + w * .565f)
            paint.style = Paint.Style.FILL
            paint.color = Color.BLACK
            paint.shader = LinearGradient(0f, k.top, 0f, k.bottom, intArrayOf(0xFF17406E.toInt(),
                0xFF3F72A8.toInt(), 0xFF9DBBDD.toInt()), floatArrayOf(0f, .65f, 1f), Shader.TileMode.CLAMP)
            paint.alpha = (255 * show).toInt()
            canvas.drawRoundRect(k, w * .07f, w * .07f, paint)
            paint.shader = null
            val l = k.left + w * .045f
            val right = k.right - w * .045f
            fun end(v: String, y: Float) = canvas.drawText(v, right - text.measureText(v), y, text)
            text.textSize = w * .037f
            canvas.drawText(city, l, k.top + w * .075f, text)
            end("☁", k.top + w * .075f)
            text.textSize = w * .085f
            canvas.drawText(degrees, l, k.top + w * .18f, text)
            text.textSize = w * .033f
            end(sky, k.top + w * .15f)
            end(range, k.top + w * .2f)

            // light along the bottom edge: blue above, white core, warm spill, slowly drifting
            val y = box.bottom - w * .05f
            val sway = sin(t * 1.8f) * w * .07f
            val pulse = .85f + .15f * sin(t * 3.3f)
            oval(canvas, cx - w * .08f + sway, y - w * .012f, w * .4f, w * .03f, 0xAA5AA8FF.toInt(), show * pulse, 9f)
            oval(canvas, cx + w * .1f - sway, y + w * .01f, w * .36f, w * .022f, 0xCCFFB066.toInt(), show * pulse, 6f)
            oval(canvas, cx + sway * .5f, y, w * .4f, w * .017f, Color.WHITE, show, 4f)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.6f * d
            paint.color = Color.WHITE
            paint.shader = LinearGradient(0f, box.bottom - w * .18f, 0f, box.bottom, 0x00FFFFFF, 0xDDFFF0E0.toInt(), Shader.TileMode.CLAMP)
            paint.alpha = (255 * show).toInt()
            canvas.drawRoundRect(box, r, r, paint)
            paint.shader = null
            paint.style = Paint.Style.FILL
            canvas.restore()
        }

        if (!chimed && t >= 2.75f) { chimed = true; pool.play(done, 1f, 1f, 1, 0, 1f) }
        if (!spoken && t >= 5f && (!loading || t >= 7f) && (clips.isNotEmpty() || ttsReady) && closing == 0L) {
            spoken = true
            if (clips.isNotEmpty()) play(0) else speak()
        }
        if (!spoken && t >= 8f && !ttsReady && closing == 0L) { spoken = true; warn() }
        if (t > 12f && voice == null && tts?.isSpeaking != true) close()
        postInvalidateOnAnimation()
    }

    private fun oval(canvas: Canvas, x: Float, y: Float, rx: Float, ry: Float, color: Int, a: Float, blur: Float) {
        paint.shader = null
        paint.color = color
        paint.alpha = (Color.alpha(color) * a).toInt()
        paint.maskFilter = BlurMaskFilter(blur * d, BlurMaskFilter.Blur.NORMAL)
        canvas.drawOval(x - rx, y - ry, x + rx, y + ry, paint)
        paint.maskFilter = null
    }

    private fun horizontal(x: Float, len: Float, vararg c: Int) =
        LinearGradient(x, 0f, x + len, 0f, c, null, Shader.TileMode.CLAMP)

    /** Wavy pointed "leaf" of light with thin spectral fringes, as in the reference video. */
    private fun drawLight(canvas: Canvas, box: RectF, t: Float, g: Float) {
        val bw = box.width()
        val bh = box.height()
        val x = box.centerX()
        val m = box.top + bh * .67f + sin(t * 2.3f) * bh * .025f
        val len = bw * .74f
        val left = x - len / 2
        val th = bh * (.075f + .022f * sin(t * 6.1f))
        val p = t * 4.2f
        val up = Array(41) { PointF() }
        val lo = Array(41) { PointF() }
        for (i in 0..40) {
            val u = i / 40f
            val e = sin(PI.toFloat() * u).coerceAtLeast(0f).pow(1.6f)
            val c = m + bh * .05f * e * sin(u * 5.2f - p)
            val k = th * e * (1f + .25f * sin(u * 9f + p * 1.7f))
            up[i].set(left + u * len, c - k)
            lo[i].set(left + u * len, c + k)
        }
        oval(canvas, x, m, bw * .3f, th * 1.6f, 0x40FFFFFF, g, 8f)
        paint.style = Paint.Style.FILL
        paint.shader = horizontal(box.left, bw, 0, 0x33FFFFFF, 0)
        paint.alpha = (255 * g).toInt()
        canvas.drawRect(box.left, m - d * .7f, box.right, m + d * .7f, paint)

        val path = Path()
        path.moveTo(up[0].x, up[0].y)
        up.forEach { path.lineTo(it.x, it.y) }
        for (i in 40 downTo 0) path.lineTo(lo[i].x, lo[i].y)
        path.close()
        paint.shader = horizontal(left, len, 0x00FFFFFF, 0xA8FFFFFF.toInt(), 0xE6FFFFFF.toInt(), 0xA8FFFFFF.toInt(), 0x00FFFFFF)
        paint.alpha = (255 * g).toInt()
        paint.maskFilter = BlurMaskFilter(1.5f * d, BlurMaskFilter.Blur.NORMAL)
        canvas.drawPath(path, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.3f * d
        paint.maskFilter = BlurMaskFilter(d, BlurMaskFilter.Blur.NORMAL)
        fun fringe(points: Array<PointF>, dy: Float, vararg colors: Int) {
            path.rewind()
            path.moveTo(points[0].x, points[0].y + dy)
            points.forEach { path.lineTo(it.x, it.y + dy) }
            paint.shader = horizontal(left, len, *colors)
            paint.alpha = (255 * g).toInt()
            canvas.drawPath(path, paint)
        }
        fringe(up, 0f, 0, 0xFF3AA0FF.toInt(), 0xFF5CF0E0.toInt(), 0, 0)
        fringe(lo, 0f, 0, 0, 0xFFFFE14A.toInt(), 0xFFFF7A30.toInt(), 0)
        fringe(lo, 1.5f * d, 0, 0xFF2F7BFF.toInt(), 0xFF3FD0FF.toInt(), 0, 0)
        fringe(up, 1.2f * d, 0, 0, 0xFFFFB060.toInt(), 0xFFFF6A50.toInt(), 0)
        paint.maskFilter = null
        paint.shader = null
        paint.style = Paint.Style.FILL
    }

    private fun drawOrb(canvas: Canvas, box: RectF, t: Float, g: Float) {
        val bw = box.width()
        val bh = box.height()
        val x = box.centerX()
        val r = bh * .48f
        fun fill(shader: Shader, rect: RectF, radius: Float) {
            paint.style = Paint.Style.FILL
            paint.color = Color.BLACK
            paint.shader = shader
            paint.alpha = (255 * g).toInt()
            canvas.drawRoundRect(rect, radius, radius, paint)
        }
        oval(canvas, x, box.top + bh * .92f, bw * .44f, bh * .14f, 0x55000000, g, 12f)
        fill(RadialGradient(x, box.top + bh * .45f, bw * .54f,
            intArrayOf(0x9014100E.toInt(), 0x90140E0A.toInt(), 0x66140904, 0xE80A0402.toInt()),
            floatArrayOf(0f, .37f, .72f, 1f), Shader.TileMode.CLAMP), box, r)
        fill(LinearGradient(0f, box.top, 0f, box.bottom, intArrayOf(Color.BLACK, 0xCC000000.toInt(), 0),
            floatArrayOf(0f, .42f, .66f), Shader.TileMode.CLAMP), box, r)
        paint.shader = null
        paint.color = Color.BLACK
        paint.alpha = (255 * g).toInt()
        canvas.drawRoundRect(box.left + bw * .12f, box.top + bh * .04f, box.right - bw * .12f, box.top + bh * .49f,
            bh * .2f, bh * .2f, paint)

        canvas.save()
        canvas.clipPath(Path().apply { addRoundRect(box, r, r, Path.Direction.CW) })
        drawLight(canvas, box, t, g)
        canvas.restore()

        // side reflections and the bright lower rim
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.3f * d
        paint.shader = null
        paint.color = Color.WHITE
        paint.alpha = (69 * g).toInt()
        paint.maskFilter = BlurMaskFilter(d, BlurMaskFilter.Blur.NORMAL)
        for (side in intArrayOf(-1, 1)) {
            val cx = x + side * bw * .4f
            val cy = box.top + bh * .6f
            canvas.save()
            canvas.rotate(-side * 14f, cx, cy)
            canvas.drawOval(cx - bw * .045f, cy - bh * .22f, cx + bw * .045f, cy + bh * .22f, paint)
            canvas.restore()
        }
        paint.maskFilter = null
        oval(canvas, x, box.top + bh * .95f, bw * .22f, bh * .03f, 0xAAFFE6C8.toInt(), g, 3f)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.6f * d
        paint.color = Color.WHITE
        paint.shader = LinearGradient(0f, box.top, 0f, box.bottom,
            intArrayOf(0x00FFE9D4, 0x55FFE9D4, 0xEEFFE9D4.toInt()), floatArrayOf(.15f, .6f, 1f), Shader.TileMode.CLAMP)
        paint.alpha = (255 * g).toInt()
        canvas.drawRoundRect(box, r, r, paint)
        paint.style = Paint.Style.FILL
        paint.shader = null
    }

    private fun play(index: Int) {
        voice?.release()
        voice = null
        if (closing != 0L || index >= clips.size) return
        val player = MediaPlayer.create(context, clips[index]) ?: return
        voice = player
        player.setOnCompletionListener { play(index + 1) }
        player.start()
    }

    private fun speak() {
        val engine = tts ?: return
        if (engine.isLanguageAvailable(Locale.US) >= TextToSpeech.LANG_AVAILABLE) engine.language = Locale.US
        engine.setPitch(1.08f)
        engine.setSpeechRate(.97f)
        engine.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
        if (engine.speak(message, TextToSpeech.QUEUE_FLUSH, null, "hoisly") != TextToSpeech.SUCCESS) warn()
    }

    private fun warn() = Toast.makeText(context, "Suara AI belum aktif. Cek Text-to-Speech di Setelan HP.", Toast.LENGTH_LONG).show()

    private fun close() {
        if (closing == 0L) { closing = SystemClock.uptimeMillis(); tts?.stop(); voice?.release(); voice = null }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> downY = e.y
            MotionEvent.ACTION_UP -> if (downY - e.y > -20 * d) close()
            MotionEvent.ACTION_OUTSIDE -> close()
        }
        return true
    }

    private fun dismiss() {
        if (current !== this) return
        current = null
        showing.value = false
        runCatching { wm.removeView(this) }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        scope.cancel()
        voice?.release(); voice = null
        tts?.shutdown(); tts = null
        pool.release()
        if (current === this) { current = null; showing.value = false }
    }

    companion object {
        private var current: HoislySiri? = null
        val showing = MutableStateFlow(false)

        fun show(context: Context, s: IslandSettings) {
            if (current != null) return
            val view = HoislySiri(context, s)
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                (view.w * .68f + s.topOffset.coerceAtLeast(0) * view.d).toInt(),
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            current = view
            showing.value = true
            runCatching { view.wm.addView(view, params) }.onFailure { current = null; showing.value = false; view.scope.cancel(); view.tts?.shutdown(); view.pool.release() }
        }
    }
}
