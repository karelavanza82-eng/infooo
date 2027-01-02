package com.hoisly.launcher.data

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.MediaStore

/**
 * Fixed icons of the fresh-install Home Screen. They are always shown, with the same art and name, whether or not the
 * phone has a matching app: a tap opens the first installed candidate, else the system handler, else the Play Store.
 */
enum class HomeSlot(val title: String, internal val candidates: List<String>, private val fallback: (() -> Intent)? = null) {
    Facetime("Facetime", listOf("com.google.android.apps.tachyon")),
    Email("Mail", listOf("com.google.android.gm", "com.samsung.android.email.provider", "com.android.email"), app(Intent.CATEGORY_APP_EMAIL)),
    Photo("Photo", listOf("com.gallery20", "com.sec.android.gallery3d", "com.miui.gallery", "com.coloros.gallery3d", "com.oplus.gallery", "com.oneplus.gallery", "com.vivo.gallery", "com.transsion.gallery", "com.google.android.gallery3d", "com.android.gallery3d", "com.google.android.apps.photos"), app(Intent.CATEGORY_APP_GALLERY)),
    Clock("Clock", listOf("com.google.android.deskclock", "com.sec.android.app.clockpackage", "com.android.deskclock", "com.coloros.alarmclock", "com.android.BBKClock", "com.transsion.deskclock"), { Intent(AlarmClock.ACTION_SHOW_ALARMS) }),
    Camera("Camera", listOf("com.sec.android.app.camera", "com.google.android.GoogleCamera", "com.android.camera", "com.oplus.camera", "com.oppo.camera", "com.transsion.camera", "com.mediatek.camera"), { Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA) }),
    Calculator("Calculator", listOf("com.google.android.calculator", "com.sec.android.app.popupcalculator", "com.miui.calculator", "com.coloros.calculator", "com.android.bbkcalculator", "com.transsion.calculator", "com.android.calculator2"), app(Intent.CATEGORY_APP_CALCULATOR)),
    Notes("Notes", listOf("com.transsion.notebook", "com.samsung.android.app.notes", "com.miui.notes", "com.coloros.note", "com.android.notes", "com.google.android.keep")),
    Maps("Maps", listOf("com.google.android.apps.maps"), app(Intent.CATEGORY_APP_MAPS)),
    Tv("Videos", listOf("com.google.android.videos", "com.samsung.android.video", "com.miui.videoplayer", "com.coloros.video", "com.transsion.videoplayer", "com.android.VideoPlayer")),
    Calendar("Calendar", listOf("com.google.android.calendar", "com.samsung.android.calendar", "com.android.calendar"), app(Intent.CATEGORY_APP_CALENDAR)),
    Reminder("Reminder", listOf("com.google.android.apps.tasks", "com.samsung.android.app.reminder")),
    Store("App Store", listOf("com.android.vending"), app(Intent.CATEGORY_APP_MARKET)),
    Health("Health", listOf("com.sec.android.app.shealth", "com.google.android.apps.fitness", "com.mi.health")),
    Wallet("Wallet", listOf("com.google.android.apps.walletnfcrel", "com.samsung.android.spay")),
    Podcast("Podcast", listOf("com.google.android.apps.podcasts", "com.spotify.music")),
    Phone("Phone", listOf("com.google.android.dialer", "com.samsung.android.dialer", "com.android.dialer"), { Intent(Intent.ACTION_DIAL) }),
    Safari("Safari", listOf("com.android.chrome", "com.sec.android.app.sbrowser", "com.mi.globalbrowser", "org.mozilla.firefox"), app(Intent.CATEGORY_APP_BROWSER)),
    Messages("Messages", listOf("com.google.android.apps.messaging", "com.samsung.android.messaging", "com.android.mms"), app(Intent.CATEGORY_APP_MESSAGING)),
    Pinterest("Pinterest", listOf("com.pinterest")),
    Music("Music", listOf("com.google.android.apps.youtube.music"));

    /** Pseudo package of the slot; [com.hoisly.launcher.ui.icon.IosIconPack] maps it to the slot's art. */
    val packageName: String get() = "hoisly.slot.${name.lowercase(java.util.Locale.ROOT)}"

    /** Nama gambar yang lazim dipakai icon pack untuk ikon ini, dipakai kalau nama dari aplikasi aslinya tidak ada. */
    fun packAliases(): List<String> {
        val day = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_MONTH)
        return when (this) {
            Facetime -> listOf("facetime", "google_meet", "meet", "duo")
            Calendar -> listOf("calendar", "google_calendar", "calendar_$day", "google_calendar_$day")
            Podcast -> listOf("podcasts", "podcast", "google_podcasts", "apple_podcasts", "spotify")
            else -> emptyList()
        }
    }

    /** Semua nama alias (termasuk kalender tiap tanggal), supaya ikut dikemas ke file tema. */
    fun allPackAliases(): List<String> =
        if (this == Calendar) listOf("calendar", "google_calendar") + (1..31).flatMap { listOf("calendar_$it", "google_calendar_$it") }
        else packAliases()

    /** The first candidate that is installed, or null. */
    fun installedPackage(context: Context): String? =
        candidates.firstOrNull { context.packageManager.getLaunchIntentForPackage(it) != null }

    /** Paket yang dianggap sudah diwakili ikon ini. Galeri dan Catatan: semua kandidat, supaya hanya ada satu. */
    fun claimedPackages(context: Context): List<String> =
        if (this == Photo || this == Notes) candidates else listOfNotNull(installedPackage(context))

    private val storeTarget: Pair<String, String>?
        get() = when (this) {
            Facetime -> "com.google.android.apps.tachyon" to "Google Meet"
            Tv -> "com.google.android.videos" to "Google TV"
            Music -> "com.google.android.apps.youtube.music" to "YouTube Music"
            else -> null
        }

    /** Opens the best match; false when nothing on the phone could be started. */
    fun open(context: Context): Boolean {
        fun start(intent: Intent) = runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
        installedPackage(context)?.let { context.packageManager.getLaunchIntentForPackage(it) }?.let { if (start(it)) return true }
        fallback?.invoke()?.let { if (start(it)) return true }
        // FaceTime, TV dan Music: belum terpasang, arahkan ke halaman aplikasinya di Play Store.
        storeTarget?.let { (id, appName) ->
            android.widget.Toast.makeText(context, "$appName belum terpasang. Pasang dulu dari Play Store.", android.widget.Toast.LENGTH_LONG).show()
            return start(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$id")).setPackage("com.android.vending")) ||
                start(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$id")))
        }
        val query = Uri.encode(if (this == Safari) "browser" else title)
        return start(Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=$query"))) ||
            start(Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, title))
    }

    companion object {
        val HOME: List<HomeSlot> = listOf(Facetime, Email, Photo, Clock, Camera, Calculator, Notes, Maps, Tv, Calendar, Reminder, Store, Health, Wallet, Podcast, Music)
        val DOCK: List<HomeSlot> = listOf(Phone, Safari, Messages, Pinterest)
    }
}

private fun app(category: String): () -> Intent = { Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, category) }
