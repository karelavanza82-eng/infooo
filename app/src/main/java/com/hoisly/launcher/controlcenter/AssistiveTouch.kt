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
        // "x" belum ada pada setelan lama: pakai sisi kiri/kanan yang tersimpan.
        val fx = prefs.getFloat("x", if (prefs.getBoolean("right", true)) 1f else 0f)
        p.x = dp(4) + (fx * (b.width() - p.width - dp(8))).roundToInt()
        val fy = prefs.getFloat("y", .4f)
        p.y = (fy * (b.height() - p.height)).roundToInt()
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
        v.background = circle(0xB31C1C1E.toInt())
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
        var fx = ((p.x - dp(4)).toFloat() / (b.width() - p.width - dp(8))).coerceIn(0f, 1f)
        var fy = (p.y.toFloat() / (b.height() - p.height)).coerceIn(0f, 1f)
        // Tempel ke pinggir terdekat: kiri, kanan, atas, atau bawah.
        val left = p.x; val right = b.width() - p.width - p.x
        val top = p.y; val bottom = b.height() - p.height - p.y
        when (minOf(left, right, top, bottom)) {
            left -> fx = 0f
            right -> fx = 1f
            top -> fy = 0f
            else -> fy = 1f
        }
        prefs.edit().putFloat("x", fx).putFloat("y", fy).apply()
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
            background = GradientDrawable().apply { setColor(0xF2262628.toInt()); cornerRadius = 30 * d }
        }
        root.addView(panel, FrameLayout.LayoutParams(dp(PANEL), dp(PANEL), Gravity.CENTER))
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

    /** Satu tombol menu; (x, y) = titik tengahnya sebagai pecahan ukuran panel. */
    private fun cell(panel: FrameLayout, x: Float, y: Float, icon: String, label: String, tap: () -> Unit) {
        val box = LinearLayout(s).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            contentDescription = label.ifEmpty { "Kembali" }
            addView(Glyph(s, icon), LinearLayout.LayoutParams(dp(34), dp(34)))
            if (label.isNotEmpty()) addView(TextView(s).apply {
                text = label; textSize = 12f; setTextColor(-1); gravity = Gravity.CENTER; includeFontPadding = false
            }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(6) })
            setOnClickListener { tap() }
        }
        panel.addView(box, FrameLayout.LayoutParams(dp(92), dp(88)).apply {
            leftMargin = dp((PANEL * x).roundToInt() - 46); topMargin = dp((PANEL * y).roundToInt() - 44)
        })
    }

    private fun act(a: Int) { close(false); button?.postDelayed({ s.performGlobalAction(a) }, 150) }

    /** Tutup menu, lalu jalankan fitur milik Hoisly. */
    private fun hoisly(run: (ShadeService) -> Unit) {
        close(false)
        button?.postDelayed({ (s as? ShadeService)?.let(run) }, 150)
    }

    private fun launch(i: Intent) {
        close(false)
        runCatching { s.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure { toast("Tidak tersedia di HP ini") }
    }

    private fun toast(text: String) = Toast.makeText(s, text, Toast.LENGTH_SHORT).show()

    private fun main(panel: FrameLayout) {
        panel.removeAllViews()
        cell(panel, .5f, .19f, "notif", "Notification\nCenter") {
            hoisly { if (!it.assistiveNotificationCenter()) toast("Nyalakan Notification Center di pengaturan Hoisly") }
        }
        cell(panel, .2f, .39f, "star", "Custom") { launch(Intent().setClassName(s, "com.hoisly.launcher.SettingsActivity")) }
        cell(panel, .8f, .39f, "device", "Device") { device(panel) }
        cell(panel, .2f, .70f, "siri", "Siri") {
            close(false)
            button?.postDelayed({
                if (!com.akira.island.service.IslandService.showSiri()) toast("Aktifkan dulu layanan aksesibilitas Hoisly Island")
            }, 150)
        }
        cell(panel, .8f, .71f, "cc", "Control\nCenter") { hoisly { it.assistiveControlCenter() } }
        cell(panel, .5f, .83f, "home", "Home") { act(A.GLOBAL_ACTION_HOME) }
    }

    private fun device(panel: FrameLayout) {
        panel.removeAllViews()
        fun volume(dir: Int) { (s as? ShadeService)?.assistiveVolume(dir) }
        cell(panel, .33f, .19f, "lock", "Lock\nScreen") { act(A.GLOBAL_ACTION_LOCK_SCREEN) }
        cell(panel, .67f, .19f, "rotate", "Rotate\nScreen") { rotate() }
        cell(panel, .17f, .52f, "up", "Volume\nUp") { volume(AudioManager.ADJUST_RAISE) }
        cell(panel, .5f, .5f, "back", "") { main(panel) }
        val muted = audio.isStreamMute(AudioManager.STREAM_MUSIC)
        cell(panel, .83f, .52f, "bell", if (muted) "Unmute" else "Mute") { volume(AudioManager.ADJUST_TOGGLE_MUTE); device(panel) }
        cell(panel, .33f, .81f, "down", "Volume\nDown") { volume(AudioManager.ADJUST_LOWER) }
        cell(panel, .67f, .81f, "more", "More") { more(panel) }
    }

    private fun more(panel: FrameLayout) {
        panel.removeAllViews()
        val soon = { toast("Belum didukung di Hoisly") }
        cell(panel, .2f, .19f, "recent", "App Switcher") { hoisly { it.assistiveRecents() } }
        cell(panel, .8f, .19f, "shot", "Screenshot") { act(A.GLOBAL_ACTION_TAKE_SCREENSHOT) }
        cell(panel, .2f, .50f, "sos", "SOS") { launch(Intent(Intent.ACTION_DIAL, Uri.parse("tel:112"))) }
        cell(panel, .5f, .5f, "back", "") { device(panel) }
        cell(panel, .8f, .50f, "shake", "Shake") { soon() }
        cell(panel, .2f, .81f, "restart", "Restart") { act(A.GLOBAL_ACTION_POWER_DIALOG) }
        cell(panel, .5f, .81f, "gesture", "Gestures") { soon() }
        cell(panel, .8f, .81f, "reach", "Reachability") { soon() }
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
        private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
        private fun line(w: Float = 2f) = p.apply { style = Paint.Style.STROKE; strokeWidth = w; color = -1 }
        private fun fill(c: Int = -1) = p.apply { style = Paint.Style.FILL; color = c }
        private fun Canvas.phone() = drawRoundRect(6.5f, 2f, 17.5f, 22f, 2.5f, 2.5f, line(1.8f))

        override fun onDraw(c: Canvas) {
            c.scale(width / 24f, height / 24f)
            val dark = 0xFF262628.toInt()
            when (kind) {
                "lock" -> { c.drawArc(7.5f, 2.5f, 16.5f, 14f, 180f, 180f, false, line(2.4f)); c.drawRoundRect(5f, 9f, 19f, 21.5f, 2f, 2f, fill()) }
                "rotate" -> {
                    c.drawArc(3.5f, 3.5f, 20.5f, 20.5f, 35f, 320f, false, line(2.2f))
                    c.drawPath(Path().apply { moveTo(17.5f, 9.5f); lineTo(23f, 9.5f); lineTo(20.3f, 13.5f); close() }, fill())
                }
                "up", "down" -> {
                    c.drawPath(Path().apply { moveTo(2f, 8.5f); lineTo(6f, 8.5f); lineTo(12f, 3.5f); lineTo(12f, 20.5f); lineTo(6f, 15.5f); lineTo(2f, 15.5f); close() }, fill())
                    c.drawArc(9f, 8f, 16f, 16f, -55f, 110f, false, line(1.8f))
                    if (kind == "up") { c.drawArc(8f, 5f, 19f, 19f, -58f, 116f, false, line(1.8f)); c.drawArc(7f, 2f, 22.5f, 22f, -58f, 116f, false, line(1.8f)) }
                }
                "bell", "notif" -> {
                    c.drawPath(Path().apply { moveTo(3.5f, 17.5f); cubicTo(7f, 14f, 5f, 4f, 12f, 4f); cubicTo(19f, 4f, 17f, 14f, 20.5f, 17.5f); close() }, fill())
                    c.drawArc(9.5f, 16.5f, 14.5f, 21.5f, 0f, 180f, true, fill())
                    if (kind == "notif") { c.drawCircle(17.5f, 5.5f, 5f, fill(dark)); c.drawCircle(17.5f, 5.5f, 3.5f, fill()) }
                }
                "star" -> c.drawPath(Path().apply {
                    for (i in 0 until 10) {
                        val r = if (i % 2 == 0) 11f else 4.6f
                        val a = Math.toRadians(-90.0 + i * 36)
                        val x = 12f + r * cos(a).toFloat(); val y = 12.5f + r * sin(a).toFloat()
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }, fill())
                "device" -> { c.phone(); c.drawLine(10f, 3.8f, 14f, 3.8f, line(1.6f)) }
                "siri" -> { c.drawCircle(12f, 12f, 10f, line(1.6f)); c.drawCircle(12f, 12f, 7f, fill(0x80FFFFFF.toInt())); c.drawCircle(13.5f, 10.5f, 3.5f, fill()) }
                "cc" -> {
                    c.drawRoundRect(3f, 2.5f, 21f, 11f, 4.25f, 4.25f, line(1.8f)); c.drawCircle(7.5f, 6.75f, 2.4f, fill())
                    c.drawRoundRect(2.2f, 13f, 21.8f, 22f, 4.5f, 4.5f, fill()); c.drawCircle(16.5f, 17.5f, 2.6f, fill(dark))
                }
                "home" -> { c.drawCircle(12f, 12f, 10f, line(1.2f)); c.drawCircle(12f, 12f, 8f, line(1.2f)); c.drawCircle(12f, 12f, 5.8f, fill()) }
                "more" -> for (x in intArrayOf(4, 12, 20)) c.drawCircle(x.toFloat(), 12f, 2.6f, fill())
                "back" -> { line(2.2f); c.drawLine(4f, 12f, 20f, 12f, p); c.drawLine(4f, 12f, 10f, 6f, p); c.drawLine(4f, 12f, 10f, 18f, p) }
                "recent" -> { c.phone(); line(1.8f); for (x in intArrayOf(9, 12, 15)) c.drawLine(x.toFloat(), 8f, x.toFloat(), 18f, p) }
                "shot" -> { c.phone(); c.drawRoundRect(9f, 10f, 15f, 14.5f, 1f, 1f, line(1.2f)); c.drawCircle(12f, 12.2f, 1.2f, fill()) }
                "shake" -> { c.phone(); line(1.4f); for (x in floatArrayOf(1f, 3.8f, 20.2f, 23f)) c.drawLine(x, 5f, x, 19f, p) }
                "reach" -> { c.phone(); for (x in intArrayOf(9, 12, 15)) for (y in intArrayOf(13, 16, 19)) c.drawCircle(x.toFloat(), y.toFloat(), 1f, fill()) }
                "sos" -> {
                    c.drawCircle(12f, 12f, 11f, fill())
                    fill(dark).apply { textSize = 8.5f; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }
                    c.drawText("SOS", 12f, 15f, p)
                }
                "restart" -> { c.drawCircle(12f, 12f, 10f, fill()); c.drawPath(Path().apply { moveTo(7.5f, 12f); lineTo(15f, 7.5f); lineTo(15f, 16.5f); close() }, fill(dark)) }
                "gesture" -> { c.drawCircle(12f, 12f, 10f, line(1.6f)); c.drawCircle(12f, 12f, 1.6f, fill()) }
            }
        }
    }

    private companion object {
        /** Sisi panel menu (dp). */
        const val PANEL = 300
    }
}
