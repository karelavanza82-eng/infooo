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
internal class HoislySiri private constructor(context: Context, private val s: IslandSettings, private val chat: Boolean) : View(context) {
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
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()).build()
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
    private fun spring(x: Float, damp: Float, freq: Float) =
        if (x <= 0f) 0f else 1f - exp(-damp * x) * (cos(freq * x) + damp / freq * sin(freq * x))
    private fun mix(a: Float, b: Float, f: Float) = a + (b - a) * f
    /** Mulus di awal dan akhir (smootherstep), untuk pudar dan perpindahan. */
    private fun smooth(a: Float, b: Float, t: Float): Float {
        val x = ((t - a) / (b - a)).coerceIn(0f, 1f)
        return x * x * x * (x * (x * 6f - 15f) + 10f)
    }

    override fun onDraw(canvas: Canvas) {
        val now = SystemClock.uptimeMillis()
        val t = (now - start) / 1000f
        // Tombol Power: bola dulu seperti biasa, lalu percakapan.
        if (chat && closing == 0L && !greeted && t >= .7f) greet()
        val talking = voice?.isPlaying == true || tts?.isSpeaking == true
        if (chat && closing == 0L && greeted && t >= 2.6f && (!talking || t > 12f)) {
            post { if (current === this) { dismiss(); HoislyChat.show(context) } }
            return
        }
        val c = if (closing == 0L) 0f else settle((now - closing) / 1000f)
        // isi memudar lebih dulu, baru bentuknya mengecil
        val gone = if (closing == 0L) 0f else smooth(0f, .18f, (now - closing) / 1000f)

        val pw = s.width * d
        val ph = s.height * d
        val top = s.topOffset * d
        // Mode chat: bentuk tetap bola selama suara berjalan.
        val k0 = if (chat) min(t, 2.6f) else t
        val orb = smooth(.05f, .5f, k0)
        // pegas cair: tinggi sedikit lebih lambat dari lebar, jadi bentuknya melar lalu membal
        val wide = smooth(2.75f, 3.2f, k0)
        val card = smooth(4.5f, 5.05f, k0)
        var bw = pw + (w * .40f - pw) * spring(k0 - .05f, 9f, 10f) + w * .34f * spring(k0 - 2.75f, 9f, 9.5f) +
            w * .19f * spring(k0 - 4.5f, 8.5f, 9f)
        var bh = ph + (w * .30f - ph) * spring(k0 - .09f, 8.5f, 9.5f) - w * .125f * spring(k0 - 2.79f, 9.5f, 10f) +
            w * .445f * spring(k0 - 4.54f, 8f, 8.5f)
        bw = mix(bw, pw, c); bh = mix(bh, ph, c)
        if (current === this) {
            showing.value = bw > w * .46f
            covering.value = c < 1f
        }
        val cx = width / 2f + s.offsetX * d * (1f - card * (1f - c))
        val box = RectF(cx - bw / 2, top, cx + bw / 2, top + bh)
        val r = min(bh / 2, w * .13f)

        val glass = orb * (1f - wide) * (1f - c)
        paint.style = Paint.Style.FILL
        // kapsul selalu digambar di bawah bola, supaya keduanya melebur tanpa lompatan
        if (glass < .99f) {
            // hitam pekat di atas, makin bening ke bawah seperti kaca notifikasi
            val clear = wide * (1f - c)
            val body = (255 * (1f - glass)).toInt()
            fun black(alpha: Int) = Color.argb(mix(255f, alpha.toFloat(), clear).toInt(), 0, 0, 0)
            paint.color = Color.BLACK
            paint.alpha = body
            paint.shader = LinearGradient(0f, box.top, 0f, box.bottom,
                intArrayOf(black(255), black(252), black(232), black(178), black(112)),
                floatArrayOf(0f, .46f, .66f, .85f, 1f), Shader.TileMode.CLAMP)
            canvas.drawRoundRect(box, r, r, paint)
            // kilau tepi kaca
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.2f * d
            paint.color = Color.WHITE
            paint.shader = LinearGradient(box.left, box.top, box.right, box.bottom,
                intArrayOf(0x73FFFFFF, 0x12FFFFFF, 0x66FFFFFF), null, Shader.TileMode.CLAMP)
            paint.alpha = (255 * clear).toInt()
            canvas.drawRoundRect(box, r, r, paint)
            paint.shader = null
            paint.style = Paint.Style.FILL
        }
        if (glass > .01f) drawOrb(canvas, box, t, glass)

        val dots = wide * (1f - smooth(4.4f, 4.7f, t)) * (1f - gone)
        if (dots > .01f) {
            val x = box.left + bh * .55f
            val y = box.centerY()
            repeat(8) { i ->
                val a = i * (PI / 4).toFloat()
                val f = ((i / 8f - t * 1.3f) % 1f + 1f) % 1f
                paint.color = Color.argb((255 * dots * (.2f + .8f * f)).toInt(), 255, 255, 255)
                canvas.drawCircle(x + cos(a) * 10 * d, y + sin(a) * 10 * d, (1.4f + f * 1.8f) * d, paint)
            }
        }

        val glow = wide * (1f - gone)
        if (glow > .01f) drawBottomLight(canvas, box, r, t, glow)

        if (!spoken) readWeather()
        val show = smooth(4.68f, 5.1f, t) * (1f - gone)
        if (show > .01f) {
            canvas.save(); canvas.clipRect(box)
            val tw = (w * .8f).toInt()
            text.textSize = w * .046f; text.alpha = (255 * show).toInt()
            val layout = StaticLayout.Builder.obtain(message, 0, message.length, text, tw)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setMaxLines(3).build()
            canvas.save(); canvas.translate(cx - tw / 2f, top + w * (.07f + .05f * (1f - ease(4.65f, 5.2f, t)))); layout.draw(canvas); canvas.restore()

            val k = RectF(cx - w * .43f, top + w * .29f, cx + w * .43f, top + w * .565f)
            canvas.save()
            val pop = .92f + .08f * spring(t - 4.78f, 9f, 9f)
            val cardAlpha = smooth(4.8f, 5.2f, t) * (1f - gone)
            text.alpha = (255 * cardAlpha).toInt()
            canvas.scale(pop, pop, k.centerX(), k.centerY())
            paint.style = Paint.Style.FILL
            paint.color = Color.BLACK
            paint.shader = LinearGradient(0f, k.top, 0f, k.bottom, intArrayOf(0xFF17406E.toInt(),
                0xFF3F72A8.toInt(), 0xFF9DBBDD.toInt()), floatArrayOf(0f, .65f, 1f), Shader.TileMode.CLAMP)
            paint.alpha = (225 * cardAlpha).toInt()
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
            canvas.restore()

            canvas.restore()
        }

        if (!chat && !chimed && t >= 2.75f && closing == 0L) { chimed = true; pool.play(done, 1f, 1f, 1, 0, 1f) }
        if (!chat && !spoken && t >= 5f && (!loading || t >= 7f) && (clips.isNotEmpty() || ttsReady) && closing == 0L) {
            spoken = true
            if (clips.isNotEmpty()) play(0) else speak()
        }
        if (!chat && !spoken && t >= 8f && !ttsReady && closing == 0L) { spoken = true; warn() }
        if (!chat && t > 12f && voice == null && tts?.isSpeaking != true) close()
        // Frame terakhir tetap digambar; jendela baru dilepas setelah island asli sempat muncul.
        if (c >= 1f) postDelayed({ dismiss() }, HANDOFF_MS) else postInvalidateOnAnimation()
    }

    /** Pegas teredam kritis: langsung bergerak, mendarat halus tanpa membal. */
    private fun settle(x: Float): Float {
        fun curve(v: Float) = 1f - (1f + 14f * v) * exp(-14f * v)
        return if (x >= CLOSE_S) 1f else curve(x.coerceAtLeast(0f)) / curve(CLOSE_S)
    }

    private fun oval(canvas: Canvas, x: Float, y: Float, rx: Float, ry: Float, color: Int, a: Float, blur: Float) {
        paint.shader = null
        paint.color = color
        paint.alpha = (Color.alpha(color) * a).toInt()
        paint.maskFilter = BlurMaskFilter(blur * d, BlurMaskFilter.Blur.NORMAL)
        canvas.drawOval(x - rx, y - ry, x + rx, y + ry, paint)
        paint.maskFilter = null
    }

    /** Cahaya bibir bawah: pendar biru/hangat, inti putih tajam, dan garis tepi tegas. */
    private fun drawBottomLight(canvas: Canvas, box: RectF, r: Float, t: Float, g: Float) {
        val bw = box.width()
        val x = box.centerX()
        val y = box.bottom - 3f * d
        val sway = sin(t * 1.7f) * bw * .08f
        val pulse = .9f + .1f * sin(t * 3.1f)
        canvas.save()
        // ikut lengkung kapsul, supaya cahaya tidak terpotong kotak
        canvas.clipPath(Path().apply { addRoundRect(box, r, r, Path.Direction.CW) })
        oval(canvas, x - bw * .17f + sway, y - 4f * d, bw * .28f, 10f * d, 0xA62F8CFF.toInt(), g * pulse, 18f)
        oval(canvas, x + bw * .18f - sway, y - 2f * d, bw * .26f, 8f * d, 0x99FF9436.toInt(), g * pulse, 16f)
        oval(canvas, x + sway * .5f, y, bw * .30f, 5f * d, 0xB3FFFFFF.toInt(), g, 11f)
        oval(canvas, x + sway * .5f, y, bw * .20f, 2f * d, 0xB3FFFFFF.toInt(), g, 6f)
        canvas.restore()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f * d
        paint.color = Color.WHITE
        paint.shader = horizontal(box.left, bw, 0x00FFFFFF, 0x408CC8FF, 0x80FFFFFF.toInt(), 0x40FFC890, 0x00FFFFFF)
        paint.alpha = (255 * g).toInt()
        canvas.save()
        canvas.clipRect(box.left - d, box.bottom - min(r, box.height() * .4f), box.right + d, box.bottom + d)
        canvas.drawRoundRect(box, r, r, paint)
        canvas.restore()
        paint.shader = null
        paint.style = Paint.Style.FILL
    }

    private fun horizontal(x: Float, len: Float, vararg c: Int) =
        LinearGradient(x, 0f, x + len, 0f, c, null, Shader.TileMode.CLAMP)

    /** Wavy pointed "leaf" of light with thin spectral fringes, as in the reference video. */
    private fun drawLight(canvas: Canvas, box: RectF, t: Float, g: Float) {
        val bw = box.width()
        val bh = box.height()
        val x = box.centerX()
        val m = box.top + bh * .55f + sin(t * 2.3f) * bh * .025f
        val len = bw * .82f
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

    /** Bulat telur gemuk (superellipse) seperti bola kaca di referensi. */
    private fun orbPath(box: RectF) = Path().apply {
        val rx = box.width() / 2
        val ry = box.height() / 2
        for (i in 0..96) {
            val a = i / 96f * 2f * PI.toFloat()
            val x = box.centerX() + rx * sign(cos(a)) * abs(cos(a)).pow(2f / 2.5f)
            val y = box.centerY() + ry * sign(sin(a)) * abs(sin(a)).pow(2f / 2.5f)
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

    private fun drawOrb(canvas: Canvas, box: RectF, t: Float, g: Float) {
        val bw = box.width()
        val bh = box.height()
        val x = box.centerX()
        val shape = orbPath(box)
        fun fill(shader: Shader) {
            paint.style = Paint.Style.FILL
            paint.color = Color.BLACK
            paint.shader = shader
            paint.alpha = (255 * g).toInt()
            canvas.drawPath(shape, paint)
            paint.shader = null
        }
        oval(canvas, x, box.top + bh * .93f, bw * .4f, bh * .1f, 0x44000000, g, 12f)
        // kaca bening: tengah tembus pandang, pinggir gelap
        fill(RadialGradient(x, box.top + bh * .55f, bw * .53f,
            intArrayOf(0x1A140E0A, 0x2A140E0A, 0x66140904, 0xD00A0402.toInt()),
            floatArrayOf(0f, .55f, .82f, 1f), Shader.TileMode.CLAMP))
        fill(LinearGradient(0f, box.top, 0f, box.bottom,
            intArrayOf(0xF2000000.toInt(), 0xE6000000.toInt(), 0x73000000, 0),
            floatArrayOf(0f, .34f, .52f, .74f), Shader.TileMode.CLAMP))

        canvas.save()
        canvas.clipPath(shape)
        drawLight(canvas, box, t, g)
        // pill hitam di dalam bola: 0.31w x 0.092w, jarak 0.022w dari atas
        val pill = RectF(x - w * .156f, box.top + bh * .073f, x + w * .156f, box.top + bh * .38f)
        paint.style = Paint.Style.FILL
        paint.color = Color.BLACK
        paint.alpha = (255 * g).toInt()
        paint.maskFilter = BlurMaskFilter(1.5f * d, BlurMaskFilter.Blur.NORMAL)
        canvas.drawRoundRect(pill, pill.height() / 2, pill.height() / 2, paint)
        paint.maskFilter = null
        canvas.restore()

        // pantulan kecil di sisi dan rim terang di bawah
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.2f * d
        paint.color = Color.WHITE
        paint.alpha = (50 * g).toInt()
        paint.maskFilter = BlurMaskFilter(d, BlurMaskFilter.Blur.NORMAL)
        for (side in intArrayOf(-1, 1)) {
            val cx = x + side * bw * .43f
            val cy = box.top + bh * .52f
            canvas.drawOval(cx - bw * .03f, cy - bh * .15f, cx + bw * .03f, cy + bh * .15f, paint)
        }
        paint.maskFilter = null
        oval(canvas, x, box.top + bh * .955f, bw * .2f, bh * .022f, 0x99FFE6C8.toInt(), g, 3f)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.4f * d
        paint.color = Color.WHITE
        paint.shader = LinearGradient(0f, box.top, 0f, box.bottom,
            intArrayOf(0x00FFE9D4, 0x55FFE9D4, 0xEEFFE9D4.toInt()), floatArrayOf(.15f, .6f, 1f), Shader.TileMode.CLAMP)
        paint.alpha = (255 * g).toInt()
        canvas.drawPath(shape, paint)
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

    private var greeted = false

    /** Sapaan di dalam bola. Pakai rekaman res/raw/hv_hello_id|en (suara Emma) kalau ada, selain itu TTS. */
    private fun greet() {
        val en = context.getSharedPreferences("hoisly_ai", Context.MODE_PRIVATE).getBoolean("en", Locale.getDefault().language == "en")
        val id = resources.getIdentifier(if (en) "hv_hello_en" else "hv_hello_id", "raw", context.packageName)
        if (id != 0) {
            greeted = true
            voice = MediaPlayer.create(context, id)?.apply { start() }
        } else if (ttsReady) {
            greeted = true
            tts?.language = if (en) Locale.US else Locale("id", "ID")
            tts?.speak(if (en) "Hello, I'm Hiosly AI. How can I help you with Hiosly settings?"
                else "Halo, saya dari Hiosly AI. Ada yang bisa saya bantu seputar pengaturan Hiosly?", TextToSpeech.QUEUE_FLUSH, null, "hello")
        } else if (SystemClock.uptimeMillis() - start > 4000) greeted = true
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
        if (closing != 0L) return
        closing = SystemClock.uptimeMillis()
        // Jeda saja; release() dilakukan setelah animasi supaya frame awalnya tidak tersendat.
        runCatching { voice?.pause() }
        tts?.let { engine -> Thread { runCatching { engine.stop() } }.start() }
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
        showing.value = false; covering.value = false
        runCatching { wm.removeView(this) }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        scope.cancel()
        voice?.release(); voice = null
        tts?.shutdown(); tts = null
        pool.release()
        if (current === this) { current = null; showing.value = false; covering.value = false }
    }

    companion object {
        private const val CLOSE_S = .55f
        private const val HANDOFF_MS = 50L
        private var current: HoislySiri? = null
        val showing = MutableStateFlow(false)
        /** Selama Siri tampil, island asli disembunyikan supaya tidak menimpa bola. */
        val covering = MutableStateFlow(false)

        fun show(context: Context, s: IslandSettings, chat: Boolean = false) {
            if (current != null) return
            val view = HoislySiri(context, s, chat)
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
            runCatching { view.wm.addView(view, params) }.onFailure { current = null; showing.value = false; covering.value = false; view.scope.cancel(); view.tts?.shutdown(); view.pool.release() }
        }
    }
}
