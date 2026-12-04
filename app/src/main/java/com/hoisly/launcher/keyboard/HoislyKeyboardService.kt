package com.hoisly.launcher.keyboard

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.io.BufferedReader
import java.io.InputStreamReader

/** Minimal Hoisly IME: iOS-inspired key layout + emoji picker only. No dictionary,
 * prediction, autocorrect, themes, customization, clipboard, AI, translation or voice. */
class HoislyKeyboardService : InputMethodService() {
    private val bg = Color.rgb(211, 215, 222)
    private val key = Color.rgb(250, 251, 253)
    private val special = Color.rgb(171, 181, 195)
    private val ink = Color.rgb(30, 35, 43)
    private var root: LinearLayout? = null
    private var emojiMode = false
    private var shifted = false
    private var symbols = false
    private var emojiData: List<Pair<String, String>> = emptyList()

    override fun onCreate() {
        super.onCreate()
        emojiData = try {
            assets.open("hoisly_keyboard/emoji.tsv").bufferedReader().useLines { lines ->
                lines.mapNotNull { line ->
                    val p = line.split('\t')
                    if (p.size >= 3 && p[1].isNotBlank()) p[0] to p[1] else null
                }.toList()
            }
        } catch (_: Exception) { emptyList() }
    }

    override fun onCreateInputView(): View = buildKeyboard().also { root = it }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        emojiMode = false
        root = buildKeyboard()
        setInputView(root)
    }

    private fun buildKeyboard(): LinearLayout {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), dp(7), dp(4), dp(8))
            background = GradientDrawable().apply {
                setColor(bg); cornerRadii = floatArrayOf(dp(18).toFloat(),dp(18).toFloat(),dp(18).toFloat(),dp(18).toFloat(),0f,0f,0f,0f)
            }
        }
        if (emojiMode) buildEmojiPanel(panel) else buildKeys(panel)
        return panel
    }

    private fun buildKeys(panel: LinearLayout) {
        val toolbar = LinearLayout(this).apply { gravity = Gravity.CENTER; orientation = LinearLayout.HORIZONTAL }
        addKey(toolbar, "☺", special, 0.8f) { emojiMode = true; setInputView(buildKeyboard()) }
        addKey(toolbar, "• • •", special, 1f) { }
        addKey(toolbar, "⌄", special, 0.8f) { requestHideSelf(0) }
        panel.addView(toolbar, rowParams(38))
        val rows = if (symbols) listOf("1234567890", "@#\$%&-*+()", "=<>[]{}") else listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
        rows.forEachIndexed { idx, letters ->
            val row = LinearLayout(this).apply { gravity = Gravity.CENTER; orientation = LinearLayout.HORIZONTAL }
            if (idx == 2 && !symbols) addKey(row, "⇧", special, 1.25f) { shifted = !shifted; setInputView(buildKeyboard()) }
            letters.forEach { c ->
                val label = if (shifted && !symbols) c.uppercase() else c.toString()
                addKey(row, label, key, 1f) { currentInputConnection?.commitText(label, 1); if (shifted) { shifted = false; setInputView(buildKeyboard()) } }
            }
            if (idx == 2 && !symbols) addKey(row, "⌫", special, 1.25f) { currentInputConnection?.deleteSurroundingText(1, 0) }
            panel.addView(row, rowParams(49))
        }
        val bottom = LinearLayout(this).apply { gravity = Gravity.CENTER; orientation = LinearLayout.HORIZONTAL }
        addKey(bottom, "?123", special, 1.35f) { symbols = !symbols; setInputView(buildKeyboard()) }
        addKey(bottom, ",", key, 0.8f) { currentInputConnection?.commitText(",", 1) }
        addKey(bottom, "🌐", special, 0.8f) { switchToNextInputMethod(false) }
        addKey(bottom, "English (US)", key, 4.3f) { currentInputConnection?.commitText(" ", 1) }
        addKey(bottom, ".", key, 0.8f) { currentInputConnection?.commitText(".", 1) }
        addKey(bottom, "↵", special, 1.15f) { performEnter() }
        panel.addView(bottom, rowParams(48))
    }

    private fun buildEmojiPanel(panel: LinearLayout) {
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; orientation = LinearLayout.HORIZONTAL }
        addKey(top, "ABC", special, 1f) { emojiMode = false; setInputView(buildKeyboard()) }
        addKey(top, "☺", special, 1f) { showCategory(panel, "SMILEYS") }
        addKey(top, "👤", special, 1f) { showCategory(panel, "PEOPLE") }
        addKey(top, "🐻", special, 1f) { showCategory(panel, "ANIMALS") }
        addKey(top, "🍔", special, 1f) { showCategory(panel, "FOOD") }
        addKey(top, "⚽", special, 1f) { showCategory(panel, "ACTIVITIES") }
        addKey(top, "🚗", special, 1f) { showCategory(panel, "TRAVEL") }
        addKey(top, "♥", special, 1f) { showCategory(panel, "SYMBOLS") }
        panel.addView(top, rowParams(42))
        val grid = GridLayout(this).apply { columnCount = 8; useDefaultMargins = false }
        emojiData.filter { it.first == "SMILEYS" }.take(64).forEach { (_, emoji) ->
            val v = TextView(this).apply { text = emoji; textSize = 27f; gravity = Gravity.CENTER; setOnClickListener { currentInputConnection?.commitText(emoji, 1) } }
            grid.addView(v, GridLayout.LayoutParams().apply { width = 0; height = dp(43); columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f) })
        }
        panel.addView(grid, LinearLayout.LayoutParams(-1, dp(220)))
        val close = TextView(this).apply { text = "ABC     Emoji"; textSize = 14f; gravity = Gravity.CENTER; setTextColor(ink); setOnClickListener { emojiMode = false; setInputView(buildKeyboard()) } }
        panel.addView(close, rowParams(34))
    }

    private fun showCategory(panel: LinearLayout, category: String) {
        val grid = panel.getChildAt(1) as? GridLayout ?: return
        grid.removeAllViews()
        emojiData.filter { it.first == category }.take(96).forEach { (_, emoji) ->
            val v = TextView(this).apply { text = emoji; textSize = 27f; gravity = Gravity.CENTER; setOnClickListener { currentInputConnection?.commitText(emoji, 1) } }
            grid.addView(v, GridLayout.LayoutParams().apply { width = 0; height = dp(43); columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f) })
        }
    }

    private fun addKey(row: LinearLayout, label: String, color: Int, weight: Float, action: () -> Unit) {
        val tv = TextView(this).apply {
            text = label; textSize = if (label.length > 4) 13f else 20f; gravity = Gravity.CENTER
            setTextColor(ink); typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            background = GradientDrawable().apply { setColor(color); cornerRadius = dp(6).toFloat() }
            isClickable = true; setOnClickListener { action() }
        }
        row.addView(tv, LinearLayout.LayoutParams(0, dp(42), weight).apply { setMargins(dp(2), dp(3), dp(2), dp(3)) })
    }
    private fun rowParams(h: Int) = LinearLayout.LayoutParams(-1, dp(h))
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun performEnter() {
        val action = currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        if (action == EditorInfo.IME_ACTION_GO || action == EditorInfo.IME_ACTION_SEARCH || action == EditorInfo.IME_ACTION_SEND || action == EditorInfo.IME_ACTION_DONE) currentInputConnection?.performEditorAction(action)
        else currentInputConnection?.commitText("\n", 1)
    }
}
