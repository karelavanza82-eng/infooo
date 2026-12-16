package com.hoisly.launcher.ui.widgets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.max

/** One widget Hiosly has picked up from iScreen (kept even after iScreen is removed). */
data class IScreenHistoryEntry(val provider: String, val label: String, val firstSeen: Long)

/**
 * Hiosly <-> iScreen link.
 *
 * iScreen's widgets are normal Android AppWidgets, so Hiosly already hosts them. What this adds:
 *  - every iScreen widget that shows up in the system's widget list is collected AUTOMATICALLY into a history
 *    (no more adding them one by one); the history survives uninstalling iScreen;
 *  - the iScreen group is shown first in the widget gallery;
 *  - EVERY app group of the gallery (iScreen, Spotify, TikTok, ...) can be edited: name, developer info and logo.
 *
 * Packages are matched by name ("iscreen"/"xmzerone") or by app label; the user can also mark any package as iScreen.
 */
object IScreenWidgetLibrary {
    private const val PREFS = "hoisly_iscreen_widgets"
    private const val KEY_HISTORY = "history"
    private const val KEY_EXTRA = "extra_iscreen_packages"

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isIScreen(context: Context, packageName: String, label: String): Boolean {
        val p = packageName.lowercase()
        if ("iscreen" in p || "xmzerone" in p || "xmzero" in p) return true
        if ("iscreen" in label.lowercase()) return true
        return packageName in prefs(context).getStringSet(KEY_EXTRA, emptySet()).orEmpty()
    }

    fun setMarkedAsIScreen(context: Context, packageName: String, marked: Boolean) {
        val p = prefs(context)
        val set = p.getStringSet(KEY_EXTRA, emptySet()).orEmpty().toMutableSet()
        if (marked) set += packageName else set -= packageName
        p.edit().putStringSet(KEY_EXTRA, set).apply()
    }

    fun isMarked(context: Context, packageName: String) =
        packageName in prefs(context).getStringSet(KEY_EXTRA, emptySet()).orEmpty()

    // ------------------------------------------------------------------ history

    fun history(context: Context): List<IScreenHistoryEntry> = runCatching {
        val arr = JSONArray(prefs(context).getString(KEY_HISTORY, "[]"))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            IScreenHistoryEntry(o.getString("p"), o.optString("l"), o.optLong("t"))
        }
    }.getOrDefault(emptyList())

    /** Adds every iScreen widget not yet in the history. Returns the full history. */
    fun collect(context: Context, found: List<Pair<String, String>>): List<IScreenHistoryEntry> {
        val old = history(context)
        val known = old.mapTo(mutableSetOf()) { it.provider }
        val added = found.filter { it.first !in known }
        if (added.isEmpty()) return old
        val now = System.currentTimeMillis()
        val all = old + added.map { IScreenHistoryEntry(it.first, it.second, now) }
        val arr = JSONArray()
        all.forEach { arr.put(JSONObject().put("p", it.provider).put("l", it.label).put("t", it.firstSeen)) }
        prefs(context).edit().putString(KEY_HISTORY, arr.toString()).apply()
        return all
    }

    // ------------------------------------------------------------------ editable name / developer / logo

    fun customName(context: Context, pkg: String): String? = prefs(context).getString("name:$pkg", null)?.takeIf { it.isNotBlank() }
    fun customDeveloper(context: Context, pkg: String): String? = prefs(context).getString("dev:$pkg", null)?.takeIf { it.isNotBlank() }

    fun setTexts(context: Context, pkg: String, name: String, developer: String) {
        prefs(context).edit().putString("name:$pkg", name.trim()).putString("dev:$pkg", developer.trim()).apply()
    }

    private fun logoFile(context: Context, pkg: String) =
        File(context.applicationContext.filesDir, "widget_logo_${pkg.replace(Regex("[^A-Za-z0-9._-]"), "_")}.png")

    fun customLogo(context: Context, pkg: String): ImageBitmap? = runCatching {
        val f = logoFile(context, pkg)
        if (f.exists()) BitmapFactory.decodeFile(f.path)?.asImageBitmap() else null
    }.getOrNull()

    /** Stores the picked image as a square 256 px logo. */
    fun setLogo(context: Context, pkg: String, uri: android.net.Uri): Boolean = runCatching {
        val src = context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it) } ?: return false
        val side = minOf(src.width, src.height)
        val square = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
        val out = Bitmap.createScaledBitmap(square, 256, 256, true)
        logoFile(context, pkg).outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
        true
    }.getOrDefault(false)

    fun resetAll(context: Context, pkg: String) {
        prefs(context).edit().remove("name:$pkg").remove("dev:$pkg").apply()
        runCatching { logoFile(context, pkg).delete() }
    }

    /** Applies the user's edits and puts the iScreen groups first. Also feeds the history. */
    fun process(context: Context, groups: List<WidgetProviderGroup>): List<WidgetProviderGroup> {
        val mapped = groups.map { g ->
            val ios = isIScreen(context, g.packageName, g.label)
            g.copy(
                label = customName(context, g.packageName) ?: g.label,
                developer = customDeveloper(context, g.packageName),
                customIcon = customLogo(context, g.packageName),
                iScreen = ios,
            )
        }
        val found = mapped.filter { it.iScreen }.flatMap { g ->
            g.providers.map { it.provider.flattenToString() to it.loadLabel(context.packageManager).toString() }
        }
        if (found.isNotEmpty()) collect(context, found)
        return mapped.sortedWith(compareByDescending<WidgetProviderGroup> { it.iScreen }.thenBy { it.label.lowercase() })
    }

    @Suppress("unused") private fun unusedMax() = max(0, 0)
}
