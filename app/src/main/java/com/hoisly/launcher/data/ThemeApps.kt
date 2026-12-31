package com.hoisly.launcher.data

import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.MediaStore
import org.json.JSONArray
import org.json.JSONObject

/**
 * Apps of a theme on another phone: a default app (camera, phone, gallery...) with another package name is swapped
 * for this phone's own one; the rest of the apps that are not installed are listed with a Play Store link.
 */
internal object ThemeApps {
    private const val PREFS = "hoisly_theme_missing"
    private const val KEY = "apps"
    private val APP_KEY = Regex("""[A-Za-z0-9_.]+/[A-Za-z0-9_.$]+#\d+""")

    /** Only kinds of app that every phone has its own version of. */
    private val ROLES = listOf(
        HomeSlot.Email, HomeSlot.Photo, HomeSlot.Clock, HomeSlot.Camera, HomeSlot.Calculator, HomeSlot.Notes,
        HomeSlot.Maps, HomeSlot.Calendar, HomeSlot.Phone, HomeSlot.Safari, HomeSlot.Messages,
    )
    private val NOT_A_DEFAULT = setOf("org.mozilla.firefox")

    private fun defaultIntent(slot: HomeSlot): Intent? {
        fun category(c: String) = Intent(Intent.ACTION_MAIN).addCategory(c)
        return when (slot) {
            HomeSlot.Email -> category(Intent.CATEGORY_APP_EMAIL)
            HomeSlot.Photo -> category(Intent.CATEGORY_APP_GALLERY)
            HomeSlot.Calculator -> category(Intent.CATEGORY_APP_CALCULATOR)
            HomeSlot.Maps -> category(Intent.CATEGORY_APP_MAPS)
            HomeSlot.Calendar -> category(Intent.CATEGORY_APP_CALENDAR)
            HomeSlot.Safari -> category(Intent.CATEGORY_APP_BROWSER)
            HomeSlot.Messages -> category(Intent.CATEGORY_APP_MESSAGING)
            HomeSlot.Clock -> Intent(AlarmClock.ACTION_SHOW_ALARMS)
            HomeSlot.Camera -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            HomeSlot.Phone -> Intent(Intent.ACTION_DIAL)
            else -> null
        }
    }

    private fun defaultPackage(context: Context, slot: HomeSlot): String? {
        val intent = defaultIntent(slot) ?: return null
        val found = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
        return found?.takeIf { it != "android" && !it.contains("resolver") }
    }

    private fun roleOf(context: Context, pkg: String): HomeSlot? =
        if (pkg in NOT_A_DEFAULT) null
        else ROLES.firstOrNull { pkg in it.candidates } ?: ROLES.firstOrNull { defaultPackage(context, it) == pkg }

    private fun launcher(context: Context, pkg: String): ComponentName? =
        context.packageManager.getLaunchIntentForPackage(pkg)?.component

    private fun strings(node: Any?, out: MutableSet<String>) {
        when (node) {
            is JSONObject -> node.keys().forEach { k -> if (APP_KEY.matches(k)) out.add(k); strings(node.get(k), out) }
            is JSONArray -> for (i in 0 until node.length()) strings(node.get(i), out)
            is String -> if (APP_KEY.matches(node)) out.add(node)
        }
    }

    private fun rename(node: Any, map: Map<String, String>): Any = when (node) {
        is JSONObject -> JSONObject().also { to -> node.keys().forEach { k -> to.put(map[k] ?: k, rename(node.get(k), map)) } }
        is JSONArray -> JSONArray().also { to -> for (i in 0 until node.length()) to.put(rename(node.get(i), map)) }
        is String -> map[node] ?: node
        else -> node
    }

    /** For the theme file: name and kind of every app in [layout], as known on the maker's phone. */
    fun describe(context: Context, layout: String): JSONArray {
        val keys = LinkedHashSet<String>().also { strings(JSONObject(layout), it) }
        val pm = context.packageManager
        return JSONArray().also { list ->
            keys.forEach { key ->
                val pkg = key.substringBefore('/')
                val label = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrNull()
                    ?: return@forEach
                list.put(JSONObject().put("pkg", pkg).put("label", label).put("role", roleOf(context, pkg)?.name.orEmpty()))
            }
        }
    }

    /** Returns the layout fitted to this phone and remembers what is still missing. Also works for old themes. */
    fun adapt(context: Context, layout: String, apps: JSONArray?): String {
        val info = HashMap<String, JSONObject>()
        if (apps != null) for (i in 0 until apps.length()) apps.getJSONObject(i).let { info[it.getString("pkg")] = it }
        val root = JSONObject(layout)
        val keys = LinkedHashSet<String>().also { strings(root, it) }
        val used = keys.mapTo(HashSet()) { it.substringBefore('/') }
        val map = HashMap<String, String>()
        val missing = JSONArray()
        keys.forEach { key ->
            val pkg = key.substringBefore('/')
            // Built-in Hiosly icons already pick the right app on every phone.
            if (pkg.startsWith("hoisly.slot.")) return@forEach
            val own = launcher(context, pkg)
            if (own != null) {
                // Same app, maybe another start screen name on this phone.
                val exists = runCatching {
                    context.packageManager.getActivityInfo(ComponentName.unflattenFromString(key.substringBefore('#'))!!, 0)
                }.isSuccess
                if (!exists) map[key] = own.flattenToString() + "#0"
                return@forEach
            }
            val entry = info[pkg]
            val role = entry?.optString("role")?.let { name -> ROLES.firstOrNull { it.name == name } }
                ?: ROLES.firstOrNull { pkg in it.candidates && pkg !in NOT_A_DEFAULT }
            val target = role?.let { slot ->
                slot.candidates.firstOrNull { it !in NOT_A_DEFAULT && launcher(context, it) != null }
                    ?: defaultPackage(context, slot)
            }
            val component = target?.let { launcher(context, it) }
            if (target != null && component != null) {
                // Already on the layout: nothing to add, and no second copy.
                if (used.add(target)) map[key] = component.flattenToString() + "#0"
            } else {
                missing.put(JSONObject().put("pkg", pkg).put("label", entry?.optString("label") ?: pkg))
            }
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, missing.toString()).commit()
        return rename(root, map).toString()
    }

    private var dialog: AlertDialog? = null

    /** Shown on Home after a theme was applied, until the user closes it or everything is installed. */
    fun showMissing(activity: Activity) {
        if (dialog?.isShowing == true) return
        val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val all = runCatching { JSONArray(prefs.getString(KEY, "[]")) }.getOrDefault(JSONArray())
        val left = (0 until all.length()).map { all.getJSONObject(it) }
            .filter { launcher(activity, it.getString("pkg")) == null }
        if (left.isEmpty()) {
            prefs.edit().remove(KEY).apply()
            return
        }
        dialog = AlertDialog.Builder(activity, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Aplikasi yang belum kamu punya")
            .setItems(left.map { it.getString("label") + "  ›  Play Store" }.toTypedArray()) { _, i ->
                val id = left[i].getString("pkg")
                fun open(url: String) = runCatching {
                    activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }.isSuccess
                if (!open("market://details?id=$id")) open("https://play.google.com/store/apps/details?id=$id")
            }
            .setPositiveButton("Selesai") { _, _ -> prefs.edit().remove(KEY).apply() }
            .setNegativeButton("Nanti", null)
            .show()
    }

    fun dismiss() {
        dialog?.dismiss()
        dialog = null
    }
}
