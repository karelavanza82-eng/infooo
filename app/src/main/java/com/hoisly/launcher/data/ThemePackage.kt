package com.hoisly.launcher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.util.Xml
import com.hoisly.launcher.settings.LauncherSettings
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * HOISLY-TEMA: satu file .hiosly (zip) berisi layout, widget, lockscreen, dan icon pack.
 * Widget aplikasi lain tidak ikut, karena id-nya hanya berlaku di HP pembuat.
 */
object ThemePackage {
    const val PACK_PREFIX = "theme:"
    private const val MANIFEST = "theme.json"
    private const val ICON_PACK_KEY = "icon_pack_package"
    private const val ICON_PX = 192
    /** Wallpaper Home di dalam tema. Versi lama Hoisly mengabaikannya dengan aman. */
    private const val HOME_WALLPAPER = "extras/home_wallpaper.img"
    private const val FORMAT = 2
    private const val MAX_BYTES = 600L * 1024 * 1024

    private val PREFS = listOf(
        "widget_colors", "app_tiles", "hoisly_lockscreen", "bold_clock_widget", "digital_clock_widget",
        "hoisly_iscreen_widgets", "hoisly_label_color", "hoisly_clock_geometry", "hoisly_clock_glass_v6",
        "hoisly_notification_center",
        "hoisly1_widget_slots", "hoisly_widgets", "lock_shortcut_edit", "lock3d",
        "hoisly_control_center", "tiles_ios", "cc_custom", "vitro_cc_v9",
    )
    private val FILES = listOf(
        "lockscreen_own_wallpaper.jpg", "lock_subject_layer.png", "lock_subject_layer.key", "lock_custom_font",
        "notification_center_wallpaper.jpg", "notification_center_subject.png", "cc_custom_bg.jpg",
    )

    // Hanya nama-nama ini yang boleh keluar dari zip (file tema datang dari internet).
    private val ALLOWED = Regex("""theme\.json|(widgets|icons|extras|pack)/(?!\.)[A-Za-z0-9._-]+""")

    /** Ringkasan ikon dari ekspor terakhir, ditampilkan ke pembuat tema. */
    @Volatile var lastIconReport: String? = null
        private set

    fun packDir(context: Context, id: String): File =
        File(context.filesDir, "theme_packs/" + id.removePrefix(PACK_PREFIX).replace(Regex("[^A-Za-z0-9-]"), ""))

    fun isTheme(context: Context, uri: Uri): Boolean = runCatching {
        context.contentResolver.openInputStream(uri)!!.use { it.read() == 'P'.code && it.read() == 'K'.code }
    }.getOrDefault(false)

    fun export(context: Context, uri: Uri, onProgress: (Int) -> Unit = {}): Boolean = runCatching {
        lastIconReport = null
        val settings = LauncherSettings.get(context)
        val work = File(context.cacheDir, "theme_export").apply { deleteRecursively(); mkdirs() }
        try {
            val values = HashMap<String, Any?>(settings.exportValues())
            val pack = values[ICON_PACK_KEY] as? String
            if (pack != null) {
                if (pack.startsWith(PACK_PREFIX)) {
                    packDir(context, pack).copyRecursively(File(work, "pack"), overwrite = true)
                    values[ICON_PACK_KEY] = PACK_PREFIX + packDir(context, pack).name
                } else if (com.hoisly.launcher.ui.icon.IosIconPack.Variant.fromId(pack) == null) {
                    bundlePack(context, pack, File(work, "pack")) { onProgress(it * 80 / 100) }
                    values[ICON_PACK_KEY] = PACK_PREFIX + UUID.randomUUID()
                }
            }
            val grid = LayoutStore(context).legacyGrid()
            val current = layoutFromJson(File(context.filesDir, "layout.json").readText(), grid) ?: error("layout")
            val layout = current.copy(
                pages = current.pages.map { page -> page.filterNot { it is AppWidgetItem } },
                today = current.today.filterNot { it is AppWidgetItem },
            )
            File(work, MANIFEST).writeText(
                JSONObject()
                    .put("app", "hiosly-theme")
                    .put("v", FORMAT)
                    .put("layout", layout.toJson())
                    .put("apps", ThemeApps.describe(context, layout.toJson()))
                    .put("settings", BackupCodec.encode(values, null, System.currentTimeMillis()))
                    .toString(),
            )
            listOf("widgets", "icons").forEach { name ->
                File(context.filesDir, name).listFiles { f -> f.isFile }.orEmpty()
                    .forEach { it.copyTo(File(work, "$name/${it.name}"), overwrite = true) }
            }
            PresetExtras.save(context, File(work, "extras"), PREFS, FILES)
            // Setelah PresetExtras.save, karena fungsi itu mengosongkan folder extras.
            if (!WallpaperSnapshot.save(context, File(work, HOME_WALLPAPER))) {
                File(work, HOME_WALLPAPER).delete()
                lastIconReport = listOfNotNull(
                    lastIconReport,
                    "Wallpaper TIDAK ikut (wallpaper bergerak, atau beri Hoisly izin Semua file)",
                ).joinToString(". ")
            }
            ZipOutputStream(context.contentResolver.openOutputStream(uri, "wt")!!.buffered()).use { zip ->
                onProgress(82)
                val files = work.walkTopDown().filter { it.isFile }.toList()
                files.forEachIndexed { index, file ->
                    onProgress(82 + index * 18 / files.size.coerceAtLeast(1))
                    zip.putNextEntry(ZipEntry(file.relativeTo(work).invariantSeparatorsPath))
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
            onProgress(100)
        } finally {
            work.deleteRecursively()
        }
    }.onFailure { com.hoisly.launcher.CrashLog.note(it) }.isSuccess

    /** Terapkan tema. Pemanggil harus memulai ulang proses kalau hasilnya true. */
    fun apply(context: Context, uri: Uri, onProgress: (Int) -> Unit = {}): Boolean = runCatching {
        val work = File(context.cacheDir, "theme_import").apply { deleteRecursively(); mkdirs() }
        try {
            unzip(context, uri, work) { onProgress(it * 75 / 100) }
            val manifest = JSONObject(File(work, MANIFEST).readText())
            check(manifest.getString("app") == "hiosly-theme")
            val layout = manifest.getString("layout")
            checkNotNull(layoutFromJson(layout, LayoutStore(context).legacyGrid()))
            val values = checkNotNull(BackupCodec.decode(manifest.getString("settings"))).settings

            val pack = values[ICON_PACK_KEY] as? String
            if (pack != null && pack.startsWith(PACK_PREFIX)) {
                val target = packDir(context, pack)
                target.deleteRecursively()
                check(File(work, "pack").copyRecursively(target, overwrite = true))
            }
            onProgress(90)
            listOf("widgets", "icons").forEach { name ->
                File(work, name).listFiles().orEmpty()
                    .forEach { it.copyTo(File(context.filesDir, "$name/${it.name}"), overwrite = true) }
            }
            check(LauncherSettings.get(context).applyPreset(values))
            PresetExtras.restore(context, File(work, "extras"),
                // Tema baru: gambar lock/notifikasi lama penerima ikut dibuang kalau pembuat tidak memakainya.
                keepMissing = manifest.optInt("v", 1) < FORMAT, prefNames = PREFS, fileNames = FILES,
            )
            File(work, HOME_WALLPAPER).takeIf { it.isFile }?.let { WallpaperSnapshot.apply(context, it) }
            File(context.filesDir, "layout.json").writeText(ThemeApps.adapt(context, layout, manifest.optJSONArray("apps")))
            onProgress(100)
        } finally {
            work.deleteRecursively()
        }
    }.onFailure { com.hoisly.launcher.CrashLog.note(it) }.isSuccess

    private fun unzip(context: Context, uri: Uri, work: File, onProgress: (Int) -> Unit) {
        var total = 0L
        // Ukuran file tema, untuk menghitung persen dari byte yang sudah dibaca.
        val size = runCatching { context.contentResolver.openFileDescriptor(uri, "r")!!.use { it.statSize } }.getOrDefault(-1L)
        var read = 0L
        val source = object : java.io.FilterInputStream(context.contentResolver.openInputStream(uri)!!) {
            override fun read(b: ByteArray, off: Int, len: Int): Int = super.read(b, off, len).also {
                if (it > 0) {
                    read += it
                    if (size > 0) onProgress((read * 100 / size).toInt().coerceAtMost(100))
                }
            }
        }
        val buffer = ByteArray(64 * 1024)
        ZipInputStream(source.buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.isDirectory) continue
                check(ALLOWED.matches(entry.name)) { "Isi tema tidak dikenal: ${entry.name}" }
                val out = File(work, entry.name)
                out.parentFile?.mkdirs()
                out.outputStream().use { stream ->
                    while (true) {
                        val n = zip.read(buffer)
                        if (n < 0) break
                        total += n
                        check(total <= MAX_BYTES) { "File tema terlalu besar" }
                        stream.write(buffer, 0, n)
                    }
                }
            }
        }
    }

    /**
     * Ikon berupa gambar dibaca langsung (tanpa cache Drawable, yang menumpuk ribuan gambar di memori) lalu
     * dilepas lagi. Ikon berupa XML (vektor / adaptif) digambar lewat Drawable.
     */
    private fun drawIcon(source: Context, id: Int, canvas: Canvas) {
        val res = source.resources
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true; inScaled = false }
        BitmapFactory.decodeResource(res, id, options)
        if (options.outWidth > 0) {
            var sample = 1
            while (options.outWidth / (sample * 2) >= ICON_PX) sample *= 2
            options.inJustDecodeBounds = false
            options.inSampleSize = sample
            val image = checkNotNull(BitmapFactory.decodeResource(res, id, options))
            canvas.drawBitmap(image, null, Rect(0, 0, ICON_PX, ICON_PX), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
            image.recycle()
        } else {
            val drawable = checkNotNull(res.getDrawable(id, source.theme))
            drawable.setBounds(0, 0, ICON_PX, ICON_PX)
            drawable.draw(canvas)
        }
    }

    /** Salin SELURUH ikon pack (bukan hanya aplikasi di HP ini) beserta pemetaan appfilter-nya. */
    private fun bundlePack(context: Context, pack: String, out: File, onProgress: (Int) -> Unit) {
        out.mkdirs()
        val source = context.createPackageContext(pack, Context.CONTEXT_IGNORE_SECURITY)
        val byComponent = JSONObject()
        val byPackage = JSONObject()
        val names = HashSet<String>()
        fun read(parser: XmlPullParser) {
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name == "item") {
                    val component = parser.getAttributeValue(null, "component")
                    val drawable = parser.getAttributeValue(null, "drawable")
                    if (!component.isNullOrBlank() && !drawable.isNullOrBlank()) {
                        val key = component.trim().removePrefix("ComponentInfo{").removeSuffix("}")
                        byComponent.put(key, drawable)
                        val pkg = key.substringBefore('/')
                        if (pkg.isNotEmpty() && !byPackage.has(pkg)) byPackage.put(pkg, drawable)
                        names.add(drawable)
                    }
                }
                event = parser.next()
            }
        }
        val xml = source.resources.getIdentifier("appfilter", "xml", pack)
        if (xml != 0) {
            source.resources.getXml(xml).use(::read)
        } else {
            source.assets.open("appfilter.xml").use { input ->
                read(Xml.newPullParser().apply { setInput(input, "UTF-8") })
            }
        }
        var saved = 0
        var found = 0
        val res = source.resources
        val bitmap = Bitmap.createBitmap(ICON_PX, ICON_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        com.hoisly.launcher.data.HomeSlot.entries.forEach { names.addAll(it.allPackAliases()) }
        var done = 0
        for (name in names) {
            onProgress(done++ * 100 / names.size.coerceAtLeast(1))
            if (!name.matches(Regex("[A-Za-z0-9_]+"))) continue
            val id = res.getIdentifier(name, "drawable", pack).takeIf { it != 0 } ?: res.getIdentifier(name, "mipmap", pack)
            if (id == 0) continue
            found++
            fun attempt() = runCatching {
                bitmap.eraseColor(0)
                drawIcon(source, id, canvas)
                File(out, "$name.webp").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, 92, it)) }
            }.isSuccess
            // Gagal biasanya karena memori penuh: bersihkan dulu lalu coba sekali lagi.
            val ok = attempt() || run { System.gc(); attempt() }
            if (ok) saved++ else File(out, "$name.webp").delete()
        }
        bitmap.recycle()
        lastIconReport = "Ikon ikut: $saved dari $found"
        // Jangan diam-diam membuat tema yang ikonnya bolong-bolong.
        check(saved > 0 && saved >= found * 9 / 10) { "Ikon pack hanya terbaca $saved dari $found" }
        File(out, "map.json").writeText(JSONObject().put("c", byComponent).put("p", byPackage).toString())
    }
}
