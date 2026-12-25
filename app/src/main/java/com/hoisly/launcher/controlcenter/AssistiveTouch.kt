package com.hoisly.launcher.controlcenter

import android.accessibilityservice.AccessibilityService as A
import android.content.*
import android.content.res.Configuration
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import android.view.*
import android.view.animation.PathInterpolator
import android.widget.*
import kotlin.math.*

/** AssistiveTouch ala iOS. View biasa (tanpa Compose) supaya ringan. */
internal class AssistiveTouch(private val s: A) {
    private val wm = s.getSystemService(WindowManager::class.java)
    private val audio = s.getSystemService(AudioManager::class.java)
    private val prefs = s.getSharedPreferences("assistive", Context.MODE_PRIVATE)
    private val d = s.resources.displayMetrics.density
    private fun dp(v: Int) = (v * d).roundToInt()
    private val ease = PathInterpolator(.2f, .9f, .2f, 1f)
    private var button: View? = null
    private var overlay: FrameLayout? = null
    private val fade = Runnable { button?.animate()?.alpha(.4f)?.setDuration(400)?.start() }
    private val screen = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            if (i.action == Intent.ACTION_SCREEN_OFF) close(false) else show()
        }
    }

    private val changed = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "on") { if (prefs.getBoolean("on", true)) show() else { close(false); hide() } }
    }
    private fun glass(radius: Float) = GradientDrawable(
        GradientDrawable.Orientation.TL_BR, intArrayOf(0xE6484850.toInt(), 0xE61C1C1E.toInt(), 0xE62C2C32.toInt()),
    ).apply { cornerRadius = radius * d; setStroke(dp(1), 0x59FFFFFF) }

    fun start() {
        prefs.registerOnSharedPreferenceChangeListener(changed)
        s.registerReceiver(screen, IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_SCREEN_ON) })
        show()
    }
    fun stop() { prefs.unregisterOnSharedPreferenceChangeListener(changed); s.unregisterReceiver(screen); close(false); hide() }
    private fun hide() { button?.let { it.removeCallbacks(fade); wm.removeView(it) }; button = null }

    private fun params(w: Int, h: Int) = WindowManager.LayoutParams(
        w, h, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT,
    ).apply { gravity = Gravity.TOP or Gravity.LEFT }

    private fun bounds() = wm.currentWindowMetrics.bounds
    private fun place(p: WindowManager.LayoutParams) {
        val b = bounds()
        p.x = if (prefs.getBoolean("right", true)) b.width() - p.width - dp(4) else dp(4)
        p.y = (prefs.getFloat("y", .4f) * (b.height() - p.height)).roundToInt()
    }

    private fun circle(c: Int) = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(c) }

    private fun show() {
        if (button != null || !prefs.getBoolean("on", true)) return
        val p = params(dp(56), dp(56)).also(::place)
        val v = object : FrameLayout(s) {
            override fun onConfigurationChanged(c: Configuration?) {
                close(false); post { if (isAttachedToWindow) { place(p); wm.updateViewLayout(this, p) } }
            }
        }
        v.background = glass(18f)
        listOf(44 to 0x40FFFFFF, 36 to 0x80FFFFFF.toInt(), 28 to -1).forEach { (size, c) ->
            v.addView(View(s).apply { background = circle(c) }, FrameLayout.LayoutParams(dp(size), dp(size), Gravity.CENTER))
        }
        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0; var dragged = false
        v.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.removeCallbacks(fade); v.animate().cancel(); v.alpha = 1f
                    downX = e.rawX; downY = e.rawY; startX = p.x; startY = p.y; dragged = false
                }
                MotionEvent.ACTION_MOVE -> {
                    if (hypot(e.rawX - downX, e.rawY - downY) > dp(8)) dragged = true
                    if (dragged) {
                        p.x = startX + (e.rawX - downX).toInt(); p.y = startY + (e.rawY - downY).toInt()
                        wm.updateViewLayout(v, p)
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (dragged) snap(v, p) else if (e.actionMasked == MotionEvent.ACTION_UP) open(p)
                    v.postDelayed(fade, 3000)
                }
            }
            true
        }
        wm.addView(v, p); button = v; v.postDelayed(fade, 3000)
    }

    private fun snap(v: View, p: WindowManager.LayoutParams) {
        val b = bounds()
        prefs.edit().putBoolean("right", p.x + p.width / 2 > b.width() / 2)
            .putFloat("y", (p.y.toFloat() / (b.height() - p.height)).coerceIn(0f, 1f)).apply()
        val x = p.x; val y = p.y
        place(p)
        val tx = p.x; val ty = p.y
        android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 260; interpolator = ease
            addUpdateListener {
                val t = it.animatedValue as Float
                p.x = (x + (tx - x) * t).toInt(); p.y = (y + (ty - y) * t).toInt()
                if (v.isAttachedToWindow) wm.updateViewLayout(v, p)
            }
        }.start()
    }

    /** Titik asal panel (posisi tombol) relatif terhadap tengah layar. */
    private var from = PointF()
    private fun open(p: WindowManager.LayoutParams) {
        if (overlay != null) return
        val b = bounds()
        from = PointF(p.x + p.width / 2f - b.width() / 2f, p.y + p.height / 2f - b.height() / 2f)
        val root = FrameLayout(s).apply { setOnClickListener { close(true) } }
        val panel = FrameLayout(s).apply {
            isClickable = true
            background = glass(34f)
        }
        root.addView(panel, FrameLayout.LayoutParams(dp(288), dp(288), Gravity.CENTER))
        main(panel)
        wm.addView(root, params(-1, -1)); overlay = root
        button?.visibility = View.INVISIBLE
        panel.translationX = from.x; panel.translationY = from.y
        panel.scaleX = .19f; panel.scaleY = .19f; panel.alpha = .3f
        panel.animate().translationX(0f).translationY(0f).scaleX(1f).scaleY(1f).alpha(1f).setDuration(280).setInterpolator(ease).start()
    }

    private fun close(animated: Boolean) {
        val root = overlay ?: return
        overlay = null
        val done = { wm.removeView(root); button?.visibility = View.VISIBLE; Unit }
        if (!animated) done() else root.getChildAt(0).animate().translationX(from.x).translationY(from.y)
            .scaleX(.19f).scaleY(.19f).alpha(0f).setDuration(220).setInterpolator(ease).withEndAction { done() }.start()
    }

    /** Sel grid 3x3. */
    private fun cell(panel: FrameLayout, col: Int, row: Int, icon: String, label: String, tap: () -> Unit) {
        val box = LinearLayout(s).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            addView(Glyph(s, icon), LinearLayout.LayoutParams(dp(34), dp(34)))
            addView(TextView(s).apply { text = label; textSize = 11f; setTextColor(-1); gravity = Gravity.CENTER })
            setOnClickListener { tap() }
        }
        panel.addView(box, FrameLayout.LayoutParams(dp(96), dp(96)).apply { leftMargin = dp(96 * col); topMargin = dp(96 * row) })
    }

    private fun act(a: Int) { close(false); button?.postDelayed({ s.performGlobalAction(a) }, 150) }

    private fun main(panel: FrameLayout) {
        panel.removeAllViews()
        val bar = ProgressBar(s, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC); visibility = View.INVISIBLE
            progressTintList = android.content.res.ColorStateList.valueOf(-1)
        }
        fun volume(dir: Int) {
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, 0)
            bar.progress = audio.getStreamVolume(AudioManager.STREAM_MUSIC); bar.visibility = View.VISIBLE
        }
        cell(panel, 0, 0, "lock", "Lock\nScreen") { act(A.GLOBAL_ACTION_LOCK_SCREEN) }
        cell(panel, 2, 0, "rotate", "Rotate\nScreen") { rotate() }
        cell(panel, 0, 1, "up", "Volume\nUp") { volume(AudioManager.ADJUST_RAISE) }
        cell(panel, 0, 2, "down", "Volume\nDown") { volume(AudioManager.ADJUST_LOWER) }
        cell(panel, 2, 1, "bell", "Mute") { volume(AudioManager.ADJUST_TOGGLE_MUTE) }
        cell(panel, 2, 2, "more", "More") { more(panel) }
        panel.addView(bar, FrameLayout.LayoutParams(dp(92), dp(20), Gravity.CENTER))
    }

    private fun more(panel: FrameLayout) {
        panel.removeAllViews()
        cell(panel, 1, 1, "back", "Kembali") { main(panel) }
        cell(panel, 0, 0, "home", "Home") { act(A.GLOBAL_ACTION_HOME) }
        cell(panel, 2, 0, "recent", "Recents") { act(A.GLOBAL_ACTION_RECENTS) }
        cell(panel, 0, 2, "bell", "Notifikasi") { act(A.GLOBAL_ACTION_NOTIFICATIONS) }
        cell(panel, 2, 2, "shot", "Screenshot") { act(A.GLOBAL_ACTION_TAKE_SCREENSHOT) }
        cell(panel, 1, 2, "hide", "Sembunyikan") { prefs.edit().putBoolean("on", false).apply() }
    }

    private fun rotate() {
        if (!Settings.System.canWrite(s)) {
            close(false)
            s.startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + s.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        val landscape = s.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        Settings.System.putInt(s.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0)
        Settings.System.putInt(s.contentResolver, Settings.System.USER_ROTATION, if (landscape) Surface.ROTATION_0 else Surface.ROTATION_90)
    }

    private class Glyph(c: Context, private val kind: String) : View(c) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = -1; style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
        override fun onDraw(c: Canvas) {
            c.scale(width / 24f, height / 24f); p.strokeWidth = 2f
            when (kind) {
                "lock" -> { c.drawRoundRect(5f, 10f, 19f, 21f, 2f, 2f, p); c.drawArc(8f, 3f, 16f, 13f, 180f, 180f, false, p) }
                "rotate" -> { c.drawArc(4f, 4f, 20f, 20f, -40f, 300f, false, p); c.drawLine(13f, 4f, 17f, 2f, p); c.drawLine(13f, 4f, 16f, 7f, p) }
                "up", "down" -> {
                    c.drawPath(Path().apply { moveTo(3f, 9f); lineTo(7f, 9f); lineTo(12f, 4f); lineTo(12f, 20f); lineTo(7f, 15f); lineTo(3f, 15f); close() }, p)
                    c.drawArc(10f, 8f, 17f, 16f, -60f, 120f, false, p)
                    if (kind == "up") c.drawArc(8f, 4f, 22f, 20f, -55f, 110f, false, p)
                }
                "bell" -> { c.drawArc(6f, 4f, 18f, 18f, 180f, 180f, false, p); c.drawLine(6f, 11f, 4f, 18f, p); c.drawLine(18f, 11f, 20f, 18f, p); c.drawLine(4f, 18f, 20f, 18f, p); c.drawPoint(12f, 21f, p) }
                "more" -> { p.strokeWidth = 4f; for (x in intArrayOf(5, 12, 19)) c.drawPoint(x.toFloat(), 12f, p) }
                "back" -> { c.drawLine(4f, 12f, 20f, 12f, p); c.drawLine(4f, 12f, 10f, 6f, p); c.drawLine(4f, 12f, 10f, 18f, p) }
                "home" -> c.drawCircle(12f, 12f, 8f, p)
                "recent" -> c.drawRoundRect(5f, 4f, 19f, 20f, 3f, 3f, p)
                "shot" -> { c.drawRect(3f, 6f, 21f, 19f, p); c.drawCircle(12f, 12.5f, 3.5f, p) }
                else -> c.drawLine(5f, 12f, 19f, 12f, p)
            }
        }
    }
}
