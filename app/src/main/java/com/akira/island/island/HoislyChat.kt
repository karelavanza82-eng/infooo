package com.akira.island.island

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.view.*
import android.view.inputmethod.EditorInfo
import android.widget.*
import kotlinx.coroutines.*
import kotlin.math.sin

/** Percakapan offline khusus setelan Hoisly. Dibuka setelah bola, lewat tombol Power. */
@SuppressLint("ViewConstructor", "SetTextI18n", "ClickableViewAccessibility")
internal class HoislyChat private constructor(context: Context) : LinearLayout(context) {
    private val d = resources.displayMetrics.density
    private fun px(v: Int) = (v * d).toInt()
    private val wm = context.getSystemService(WindowManager::class.java)
    private val scope = MainScope()
    private var full = false
    private var job: Job? = null
    private val list = LinearLayout(context).apply { orientation = VERTICAL; setPadding(px(18), 0, px(18), px(8)) }
    private val scroll = ScrollView(context).apply { isVerticalScrollBarEnabled = false; addView(list) }
    private val light = Light(context)
    private val input = EditText(context)
    private val card = LinearLayout(context).apply { orientation = VERTICAL }

    private val prefs = context.getSharedPreferences("hoisly_ai", Context.MODE_PRIVATE)
    private var en = prefs.getBoolean("en", java.util.Locale.getDefault().language == "en")
    private var brain = HoislyBrain(context, en)
    private val chatFont = com.hoisly.launcher.ui.theme.HoislyTypefaces.sfUi(context)

    init {
        orientation = VERTICAL
        setPadding(px(10), px(10), px(10), px(10))
        val head = LinearLayout(context).apply { setPadding(px(18), px(12), px(10), px(4)); gravity = Gravity.CENTER_VERTICAL }
        head.addView(label("✦ Hoisly", 16f).apply { typeface = chatFont }, LayoutParams(0, -2, 1f))
        head.addView(button(if (en) "EN" else "ID") {
            en = !en; prefs.edit().putBoolean("en", en).apply(); brain = HoislyBrain(context, en)
            (it as TextView).text = if (en) "EN" else "ID"
            input.hint = if (en) "Ask Hoisly…" else "Tanya Hoisly…"
            job?.cancel(); answer(hello(), "")
        })
        head.addView(button("⤢") { resize(it as TextView) })
        head.addView(button("✕") { close() })
        card.addView(head)
        card.addView(scroll, LayoutParams(-1, 0, 1f))
        card.addView(light, LayoutParams(-1, px(46)))
        card.background = glass()
        card.clipToOutline = true
        addView(card, LayoutParams(-1, px(230)))
        input.apply {
            hint = if (en) "Ask Hoisly…" else "Tanya Hoisly…"; setHintTextColor(0x99FFFFFF.toInt()); setTextColor(Color.WHITE)
            typeface = chatFont; isSingleLine = true; imeOptions = EditorInfo.IME_ACTION_SEND
            background = rounded(0xCC10141C.toInt()); setPadding(px(18), px(12), px(18), px(12))
            setOnEditorActionListener { _, _, _ -> ask(text.toString()); true }
        }
        addView(input, LayoutParams(-1, -2).apply { topMargin = px(8) })
        answer(hello(), "")
    }

    private fun hello() = if (en) "Hello, I'm Hiosly AI. How can I help with Hiosly settings?"
        else "Halo, saya Hiosly AI. Ada yang bisa saya bantu seputar pengaturan Hiosly?"

    private fun rounded(color: Int) = GradientDrawable().apply { setColor(color); cornerRadius = 24 * d; setStroke(px(1), 0x40FFFFFF) }
    private fun glass() = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(Color.BLACK, 0xFA000000.toInt(), 0xB0000000.toInt(), 0x30000000)).apply { cornerRadius = 40 * d }
    private fun label(s: String, size: Float) = TextView(context).apply { text = s; textSize = size; setTextColor(Color.WHITE); setLineSpacing(0f, 1.25f) }
    private fun button(s: String, tap: (View) -> Unit) = label(s, 15f).apply {
        background = rounded(0x26FFFFFF); setPadding(px(12), px(5), px(12), px(5)); setOnClickListener(tap)
        layoutParams = LayoutParams(-2, -2).apply { leftMargin = px(6) }
    }

    private fun add(v: View, end: Boolean = false) {
        list.addView(v, LayoutParams(-2, -2).apply { topMargin = px(10); gravity = if (end) Gravity.END else Gravity.START })
        scroll.post { scroll.fullScroll(FOCUS_DOWN) }
        input.post { if (end) input.requestFocus() }
    }

    private fun answer(s: String, target: String) {
        val view = label("", 15f).apply { typeface = chatFont }
        add(view)
        job = scope.launch {
            light.fast = true
            repeat(6) { view.text = "●".repeat(it % 3 + 1); delay(180) }
            val words = tidy(s).split(" ")
            for (i in words.indices) {
                view.text = words.subList(0, i + 1).joinToString(" ")
                delay(35)
            }
            light.fast = false
            if (target.isNotEmpty()) add(button(if (en) "Open settings" else "Buka setelan") {
                context.startActivity(Intent().setClassName(context, target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                close()
            })
        }
    }

    /** Merapikan jawaban: tanpa tanda kutip dan kurung, titik dan koma seperlunya. */
    private fun tidy(s: String) = s
        .replace(Regex("\"([^\"]+)\" \\(\\1\\)"), "$1")
        .replace(Regex("[\"“”()]"), "")
        .replace(Regex("\\s*[—–]\\s*"), " ")
        .replace("; ", "\n")
        .replace(Regex(",(?= (lalu|dan|atau|supaya|sampai|then|and|or) )"), "")
        .lines().joinToString("\n") { line ->
            val t = line.removeSuffix(".")
            if (t.firstOrNull()?.isDigit() == true) t else t.replace(". ", "\n")
        }

    private fun ask(q: String) {
        if (q.isBlank() || job?.isActive == true) return
        input.setText("")
        add(label(q, 15f).apply { typeface = chatFont; background = rounded(0xFF2F7BFF.toInt()); setPadding(px(14), px(8), px(14), px(8)); maxWidth = px(260) }, true)
        val reply = brain.answer(q)
        answer(reply.text, reply.target)
    }

    private fun resize(b: TextView) {
        full = !full
        b.text = if (full) "⤡" else "⤢"
        card.layoutParams = if (full) LayoutParams(-1, 0, 1f) else LayoutParams(-1, px(230))
        val p = layoutParams as WindowManager.LayoutParams
        p.height = if (full) -1 else -2
        runCatching { wm.updateViewLayout(this, p) }
    }

    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        if (e.keyCode == KeyEvent.KEYCODE_BACK) { if (e.action == KeyEvent.ACTION_UP) close(); return true }
        return super.dispatchKeyEvent(e)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_OUTSIDE) close()
        return true
    }

    private fun close() {
        if (current !== this) return
        current = null
        scope.cancel()
        animate().alpha(0f).scaleX(.4f).scaleY(.2f).setDuration(220).withEndAction {
            runCatching { wm.removeView(this) }
            HoislySiri.covering.value = false; HoislySiri.showing.value = false
        }.start()
    }

    /** Cahaya Hoisly di bagian bawah yang transparan. */
    private class Light(context: Context) : View(context) {
        var fast = false
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(c: Canvas) {
            val t = SystemClock.uptimeMillis() / if (fast) 250f else 800f
            val y = height * .7f
            fun glow(x: Float, rx: Float, ry: Float, color: Int) {
                paint.shader = RadialGradient(0f, 0f, 1f, color, color and 0x00FFFFFF, Shader.TileMode.CLAMP)
                c.save(); c.translate(x, y); c.scale(rx, ry); c.drawCircle(0f, 0f, 1f, paint); c.restore()
            }
            val sway = sin(t) * width * .08f
            glow(width * .35f + sway, width * .3f, height * .4f, 0xCC2F8CFF.toInt())
            glow(width * .67f - sway, width * .28f, height * .34f, 0xBBFF9436.toInt())
            glow(width * .5f + sway * .5f, width * .34f, height * .14f, Color.WHITE)
            postInvalidateOnAnimation()
        }
    }

    companion object {
        private var current: HoislyChat? = null

        fun show(context: Context) {
            if (current != null) return
            val view = HoislyChat(context)
            val params = WindowManager.LayoutParams(-1, -2, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT).apply {
                gravity = Gravity.TOP
                softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            }
            runCatching { view.wm.addView(view, params) }.onSuccess {
                current = view
                HoislySiri.covering.value = true; HoislySiri.showing.value = true
                view.alpha = 0f; view.scaleX = .4f; view.scaleY = .2f; view.pivotY = 0f
                view.post { view.pivotX = view.width / 2f; view.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(320).start() }
            }.onFailure { view.scope.cancel() }
        }
    }
}
