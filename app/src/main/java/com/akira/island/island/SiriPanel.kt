package com.akira.island.island

import android.animation.LayoutTransition
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.*
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.*
import com.akira.island.data.IslandSettings
import com.hoisly.launcher.data.WeatherRepository
import kotlin.math.*

/** Panel tanya Siri yang tumbuh dari island. */
@SuppressLint("ViewConstructor", "SetTextI18n")
internal class SiriPanel private constructor(c: Context) : LinearLayout(c) {
    private val d = resources.displayMetrics.density
    private fun px(v: Int) = (v * d).toInt()
    private val wm = c.getSystemService(WindowManager::class.java)
    private val index by lazy { siriIndex(c) }
    private var speech: SpeechRecognizer? = null
    private var full = ""
    private var shown = 0
    private var thinkUntil = 0L

    private fun label(size: Float, color: Int = Color.WHITE) = TextView(context).apply {
        textSize = size; setTextColor(color); setTypeface(typeface, Typeface.BOLD)
    }
    private val answer = label(16f).apply {
        setTypeface(Typeface.DEFAULT, Typeface.NORMAL)
        setPadding(px(8), px(4), px(8), px(4)); setLineSpacing(px(3).toFloat(), 1f)
    }
    private val input = EditText(c).apply {
        hint = siriText("Cari atau Tanya", "Search or Ask"); setHintTextColor(0x99FFFFFF.toInt()); setTextColor(Color.WHITE)
        textSize = 16f; background = null; isSingleLine = true; imeOptions = EditorInfo.IME_ACTION_SEARCH
        setOnEditorActionListener { v, _, _ -> ask(v.text.toString()); true }
    }

    private val pool = android.media.SoundPool.Builder().setMaxStreams(3).build()
    /** File suara sendiri (hs_wait, hs_writing) dipakai kalau ada, selain itu nada bawaan. */
    private fun sound(name: String, fallback: String): Int {
        val id = resources.getIdentifier(name, "raw", context.packageName).takeIf { it != 0 }
            ?: resources.getIdentifier(fallback, "raw", context.packageName)
        return pool.load(context, id, 1)
    }
    private val sndWait = sound("hs_wait", "hs_listen")
    private val sndWrite = sound("hs_writing", "key_click")
    private val sndDone = sound("hs_done", "hs_done")
    private var voice: android.media.MediaPlayer? = null
    private var began = 0L
    private var phase = 0
    private fun chime(id: Int) { pool.play(id, .8f, .8f, 1, 0, 1f) }

    private val tick = object : Runnable {
        override fun run() {
            val t = SystemClock.uptimeMillis() - began
            if (t < 900) {
                if (phase < 1) { phase = 1; chime(sndWait) }
                answer.text = fade("Wait…", t / 40f)
            } else if (t < 2100) {
                if (phase < 2) { phase = 2; chime(sndWrite) }
                answer.text = fade("Writing…", (t - 900) / 45f)
            } else {
                if (phase < 3) { phase = 3; chime(sndDone); speak() }
                val at = (t - 2100) / 18f
                answer.text = fade(full, at)
                if (at > pretty(full).length + 8) return
            }
            postOnAnimation(this)
        }
    }

    /** Huruf muncul satu per satu dengan pudar halus; ukuran kartu sudah pas dari awal. */
    private fun pretty(value: String): android.text.SpannableStringBuilder {
        val out = android.text.SpannableStringBuilder()
        if (!(value.startsWith("Pertama") || value.startsWith("First"))) return out.append(value)
        out.append(siriText("Caranya", "How to"))
        out.setSpan(android.text.style.RelativeSizeSpan(1.2f), 0, out.length, 0)
        out.setSpan(android.text.style.StyleSpan(Typeface.BOLD), 0, out.length, 0)
        value.substringBefore("\n\n").split("\n").forEachIndexed { n, line ->
            out.append("\n\n")
            val from = out.length
            out.append("${n + 1}.  $line")
            out.setSpan(android.text.style.LeadingMarginSpan.Standard(0, px(24)), from, out.length, 0)
        }
        return out
    }

    private fun fade(value: String, at: Float) = pretty(value).apply {
        for (i in indices) {
            val a = ((at - i) / 8f).coerceIn(0f, 1f)
            if (a < 1f) setSpan(android.text.style.ForegroundColorSpan(Color.argb((255 * a).toInt(), 255, 255, 255)), i, i + 1, 0)
        }
    }

    private var clips = emptyList<Int>()
    private fun speak(index: Int = 0) {
        voice?.release(); voice = null
        if (current !== this || index >= clips.size) return
        voice = android.media.MediaPlayer.create(context, clips[index])?.apply {
            setOnCompletionListener { speak(index + 1) }
            start()
        }
    }

    private val weatherCard = label(17f).apply {
        setPadding(px(22), px(16), px(22), px(16))
        visibility = View.GONE
        background = android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xF217406E.toInt(), 0xE63F72A8.toInt(), 0xD99DBBDD.toInt())).apply { cornerRadius = 32 * d }
    }

    private fun type(value: String) {
        removeCallbacks(tick)
        full = value; phase = 3; began = SystemClock.uptimeMillis() - 2100
        post(tick)
    }

    private val card = LinearLayout(c)
    private val chips = LinearLayout(c).apply { orientation = VERTICAL }

    init {
        orientation = VERTICAL
        layoutTransition = LayoutTransition().apply { enableTransitionType(LayoutTransition.CHANGING) }
        fun glassBox() = LinearLayout(c).apply {
            orientation = VERTICAL
            setPadding(px(14), px(14), px(14), px(14))
            background = Glass()
            clipToOutline = true
            layoutTransition = LayoutTransition().apply { enableTransitionType(LayoutTransition.CHANGING) }
        }
        fun below() = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = px(8) }

        val bar = glassBox().apply {
            orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(px(20), px(6), px(8), px(6))
            background = Glass(glow = false)
        }
        bar.addView(input, LayoutParams(0, px(48), 1f))
        bar.addView(label(20f).apply {
            text = "🎙"; setPadding(px(10), px(8), px(10), px(8))
            setOnClickListener { listen() }
        })
        addView(bar)
        card.addView(answer)
        addView(card.apply {
            orientation = VERTICAL
            setPadding(px(14), px(16), px(14), px(16))
            background = Glass()
            clipToOutline = true
        }, below())
        addView(weatherCard, below())

        listOf(siriText("Cuaca", "Weather") to "cuaca", "Icon pack" to "ganti icon pack", siriText("Ukuran ikon", "Icon size") to "ukuran ikon",
            siriText("Nama ikon", "Icon names") to "sembunyikan nama ikon").chunked(2).forEach { pair ->
            val row = LinearLayout(c)
            pair.forEach { (title, question) ->
                row.addView(label(13f).apply {
                    text = title; gravity = Gravity.CENTER; setPadding(0, px(11), 0, px(11))
                    background = android.graphics.drawable.GradientDrawable().apply { cornerRadius = 30 * d; setColor(0x1FFFFFFF) }
                    setOnClickListener { ask(question) }
                }, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(px(4), px(8), px(4), 0) })
            }
            chips.addView(row)
        }
        card.addView(chips)
        input.setOnClickListener {
            speech?.cancel()
            weatherCard.visibility = View.GONE; card.visibility = View.VISIBLE; chips.visibility = View.VISIBLE
            type(siriText("Hai, mau atur apa di Hiosly?", "Hi, what do you want to set up in Hiosly?"))
        }
        type(siriText("Hai, mau atur apa di Hiosly?", "Hi, what do you want to set up in Hiosly?"))
    }

    private fun ask(question: String) {
        if (question.isBlank()) return
        speech?.cancel()
        context.getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(windowToken, 0)
        removeCallbacks(tick); voice?.release(); voice = null; clips = emptyList()
        weatherCard.visibility = View.GONE
        card.visibility = View.VISIBLE
        chips.visibility = View.GONE
        full = reply(question.lowercase()); phase = 0; began = SystemClock.uptimeMillis()
        post(tick)
    }

    private fun words(s: String) = s.lowercase()
        .replace("statusbar", "status bar").replace("bilah status", "status bar").replace("pusat kontrol", "control center")
        .replace("pusat kendali", "control center").replace("wi-fi", "wifi")
        
        .split(Regex("[^a-z0-9]+")).filter { it.length > 1 }.map {
            when {
                "nonaktif" in it || it.startsWith("matiin") || it == "mematikan" -> "matikan"
                "aktif" in it || it.startsWith("nyala") || it == "menghidupkan" -> "aktifkan"
                "tampil" in it || it.startsWith("munculkan") || it == "memunculkan" -> "tampilkan"
                "besar" in it || "kecil" in it || it.startsWith("gede") -> "ukuran"
                it.startsWith("transparan") || it == "transparansi" -> "transparan"
                it.startsWith("menggeser") || it.startsWith("geser") -> "geser"
                "sembunyi" in it || "hilang" in it || it in setOf("hide", "remove") -> "sembunyi"
                "ganti" in it || "ubah" in it || it in setOf("change", "replace") -> "ganti"
                "pasang" in it || it == "install" -> "pasang"
                "matikan" in it || it in setOf("off", "disable") -> "matikan"
                it in setOf("label", "labels", "tulisan", "name", "names") -> "nama"
                it in setOf("icon", "icons") -> "ikon"
                it == "apps" || it == "app" -> "aplikasi"
                it == "size" -> "ukuran"
                it == "weather" -> "cuaca"
                it == "temperature" -> "suhu"
                it == "width" -> "lebar"
                it == "height" -> "tinggi"
                it == "text" -> "teks"
                it == "color" -> "warna"
                it == "colors" -> "warna"
                it == "colour" -> "warna"
                it == "notification" -> "notif"
                it == "notifications" -> "notif"
                it == "notifikasi" -> "notif"
                it == "music" -> "musik"
                it == "battery" -> "baterai"
                it == "card" -> "kartu"
                else -> it.removeSuffix("nya")
            }
        }.toSet()

    private fun reply(q: String): String {
        fun steps(menu: String, then: String) = siriText("Pertama, buka Pengaturan Hiosly.\nSetelah itu pilih ", "First, open Hiosly Settings.\nThen choose ") + "$menu.\n$then"
        val w = words(q)
        val off = listOf("nonaktif", "sembunyi", "matikan", "off").any { it in w }
        if ("nama" in w && ("ikon" in w || "aplikasi" in w) && off)
            return steps(siriText("menu Ikon", "Icons"), siriText("Lalu matikan \"Nama aplikasi\". Nama di bawah ikon langsung hilang.", "Turn off \"App names\". The names under the icons disappear."))
        if ("cuaca" in w || "suhu" in w) {
            val state = WeatherRepository.get(context).state.value
            val f = state.forecast ?: return siriText("Data cuaca belum ada. Buka Pengaturan > Cuaca dan nyalakan lokasi.", "No weather data yet. Open Settings > Weather and turn on location.")
            fun t(v: Double) = (if (state.fahrenheit) v * 9 / 5 + 32 else v).roundToInt()
            weatherCard.text = "${state.place?.name.orEmpty()}\n${t(f.temperature)}°  ${f.condition.name}\nH:${t(f.todayMax)}° L:${t(f.todayMin)}°"
            weatherCard.visibility = View.VISIBLE
            card.visibility = View.GONE
            val names = listOf("hv_intro", "hv_c_" + f.condition.name.lowercase(java.util.Locale.US),
                "hv_t_" + f.temperature.roundToInt().toString().replace("-", "m"))
            val found = names.map { resources.getIdentifier(it, "raw", context.packageName) }
            clips = if (state.fahrenheit || found.any { it == 0 }) emptyList() else found
            return siriText("Ini cuaca sekarang.", "Here's the weather now.")
        }
        (NOTIF_GUIDES + CC_GUIDES + SETUP_GUIDES + BAR_GUIDES).flatMap { g -> g.alias.map { g to words(it) } }
            .filter { w.containsAll(it.second) }.maxByOrNull { it.second.size }?.first?.let { g ->
                val act = when (g.kind) {
                    "s" -> if (off) siriText("Lalu matikan", "Turn off") else siriText("Lalu nyalakan", "Turn on")
                    "g" -> siriText("Lalu geser", "Drag")
                    "c" -> siriText("Lalu pilih", "Choose")
                    else -> siriText("Lalu ketuk", "Tap")
                }
                return steps(g.menu, "$act \"${g.label}\". ${siriText(g.id, g.en)}")
            }
        if ("pack" in w) return steps(siriText("menu Ikon", "Icons"), siriText("Lalu ketuk Icon pack, dan pilih paket yang kamu mau, misalnya Hoisly White atau Hoisly 2 (Frosted). Pack dari luar harus sudah terpasang di HP.", "Tap Icon pack and pick the one you want. Third-party packs must be installed first."))
        if ("ukuran" in w && "ikon" in w) return steps(siriText("menu Ikon", "Icons"), siriText("Lalu geser \"Ukuran ikon\" sampai pas. Sudut ikon bisa diatur di bawahnya.", "Drag the icon size slider. Corner rounding is right below it."))
        if (("ganti" in w || "ubah" in w) && "ikon" in w) return steps(siriText("\"Ubah ikon aplikasi\"", "\"Change app icons\""), siriText("Lalu pilih aplikasinya, dan pilih ikon baru untuk aplikasi itu.", "Pick the app, then choose its new icon."))
        if (("ganti" in w || "ubah" in w) && "nama" in w) return steps(siriText("\"Ubah nama aplikasi\"", "\"Change app names\""), siriText("Lalu pilih aplikasinya, ketik nama baru, dan simpan.", "Pick the app, type the new name, and save."))
        val filler = setOf("bagaimanakah", "untuk", "agar", "supaya", "pengaturan", "saya", "ingin", "melakukan", "cara", "gimana", "bagaimana", "saya", "aku", "mau", "di", "ke", "yang", "dong", "apa", "bisa", "tolong", "tutorial",
            "atur", "setting", "seting", "ganti", "matikan", "nyalakan", "aktifkan", "sembunyi", "pasang",
            "how", "do", "to", "the", "my", "can", "of", "on", "in", "please", "turn", "set", "enable", "is", "it")
        val key = w - filler
        val hits = index.map { item ->
            val label = words(item.label)
            val found = key.count { it in label || it in words(item.menu) }
            Triple(item, found, found * 10 + key.count { it in label } * 5 - label.count { it !in key })
        }.filter { h -> key.any { it in words(h.first.label) } }.sortedByDescending { it.third }
        val best = hits.firstOrNull()?.takeIf { it.second == key.size }?.first
        if (best == null) {
            val guess = hits.take(3).joinToString("") { "\n• ${it.first.label}" }
            return siriText("Aku belum yakin maksudmu.", "I'm not sure what you mean.") +
                if (guess.isEmpty()) siriText(" Coba sebut nama fiturnya.", " Try naming the feature.")
                else siriText("\n\nMungkin salah satu ini:", "\n\nMaybe one of these:") + guess
        }
        val last = when {
            best.toggle && off -> siriText("Lalu matikan", "Turn off") + " \"${best.label}\"."
            best.toggle -> siriText("Lalu nyalakan", "Turn on") + " \"${best.label}\"."
            else -> siriText("Lalu cari", "Find") + " \"${best.label}\"."
        }
        val en = mapOf("Ikon" to "Icons", "Cuaca" to "Weather", "Pusat Kontrol" to "Control Center", "Gestur layar utama" to "Home gestures")
        return steps(siriText(best.menu, en[best.menu] ?: best.menu), last)
    }

    private fun listen() {
        if (context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            return type(siriText("Izinkan mikrofon untuk Hiosly di Setelan HP dulu ya.", "Please allow the microphone for Hiosly in your phone settings."))
        speech?.destroy()
        speech = runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
        speech?.setRecognitionListener(object : RecognitionListener {
            override fun onResults(r: Bundle) {
                val heard = r.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: return
                input.setText(heard); ask(heard)
            }
            override fun onError(e: Int) {
                if (e == SpeechRecognizer.ERROR_SPEECH_TIMEOUT || e == SpeechRecognizer.ERROR_NO_MATCH) ask("cuaca")
                else type(siriText("Suara belum bisa diproses. Ketik saja atau pilih tombol di bawah.", "I couldn't process that. Type it or pick a button below."))
            }
            override fun onReadyForSpeech(p: Bundle?) = type(siriText("Mendengarkan…", "Listening…"))
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(v: Float) {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(p: Bundle?) {}
            override fun onEvent(t: Int, p: Bundle?) {}
        })
        speech?.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, java.util.Locale.getDefault().toLanguageTag()))
    }

    /** Kaca gelap: gradasi, kilau tepi, dan cahaya bergerak di bibir bawah. */
    private inner class Glass(private val glow: Boolean = true) : Drawable() {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun draw(canvas: Canvas) {
            val b = RectF(bounds)
            val r = 40 * d
            val t = SystemClock.uptimeMillis() / 1000f
            p.style = Paint.Style.FILL; p.color = Color.BLACK
            p.shader = LinearGradient(0f, 0f, 0f, b.bottom, intArrayOf(0xFC000000.toInt(), 0xE8000000.toInt(), 0xA0101018.toInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(b, r, r, p)
            listOf(0xB32F8CFF.toInt() to -.2f, 0x99FF9436.toInt() to .2f, 0x88B45CFF.toInt() to 0f).take(if (glow) 3 else 0).forEachIndexed { i, (color, at) ->
                val x = b.centerX() + b.width() * (at + .12f * sin(t * 1.6f + i * 2f))
                p.shader = RadialGradient(x, b.bottom, b.width() * .3f, color, color and 0xFFFFFF, Shader.TileMode.CLAMP)
                canvas.save(); canvas.scale(1f, .25f, x, b.bottom); canvas.drawCircle(x, b.bottom, b.width() * .3f, p); canvas.restore()
            }
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.2f * d; p.color = Color.WHITE
            p.shader = LinearGradient(0f, 0f, b.right, b.bottom, intArrayOf(0x80FFFFFF.toInt(), 0x14FFFFFF, 0x70FFFFFF), null, Shader.TileMode.CLAMP)
            b.inset(d, d); canvas.drawRoundRect(b, r, r, p)
            if (isAttachedToWindow) postInvalidateOnAnimation()
        }
        override fun getOutline(o: Outline) = o.setRoundRect(bounds, 40 * d)
        override fun setAlpha(a: Int) {}
        override fun setColorFilter(f: ColorFilter?) {}
        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private fun close() {
        if (current !== this) return
        current = null
        HoislySiri.covering.value = false; HoislySiri.showing.value = false
        speech?.destroy(); speech = null
        removeCallbacks(tick); voice?.release(); voice = null; pool.release()
        animate().scaleX(.3f).scaleY(.15f).alpha(0f).setDuration(260)
            .withEndAction { runCatching { wm.removeView(this) } }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_OUTSIDE) close()
        return true
    }

    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        if (e.keyCode == KeyEvent.KEYCODE_BACK && e.action == KeyEvent.ACTION_UP) { close(); return true }
        return super.dispatchKeyEvent(e)
    }

    companion object {
        private var current: SiriPanel? = null

        fun show(c: Context, s: IslandSettings) {
            if (current != null) return
            // Konteks layanan aksesibilitas dibutuhkan untuk jendela overlay.
            val view = SiriPanel(c)
            val m = c.resources.displayMetrics
            val params = WindowManager.LayoutParams(
                (min(m.widthPixels, m.heightPixels) * .92f).toInt(), WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = (s.topOffset * m.density).toInt()
            }
            runCatching {
                view.wm.addView(view, params)
                current = view
                view.postDelayed({
                    if (current === view && view.input.text.isEmpty() && view.chips.visibility == View.VISIBLE &&
                        c.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    ) view.listen()
                }, 450)
                HoislySiri.covering.value = true
                view.pivotX = params.width / 2f; view.pivotY = 0f
                view.scaleX = .4f; view.scaleY = .2f
                view.animate().scaleX(1f).scaleY(1f).setDuration(420)
                    .setInterpolator(android.view.animation.OvershootInterpolator(1.1f))
            }.onFailure { HoislySiri.covering.value = false; HoislySiri.showing.value = false }
        }
    }
}
