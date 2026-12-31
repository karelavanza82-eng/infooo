package com.hoisly.launcher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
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
    private const val MAX_BYTES = 600L * 1024 * 1024

    private val PREFS = listOf(
        "widget_colors", "hoisly_lockscreen", "bold_clock_widget", "digital_clock_widget",
        "hoisly_iscreen_widgets", "hoisly_label_color", "hoisly_clock_geometry", "hoisly_clock_glass_v6",
    )
    private val FILES = listOf(
        "lockscreen_own_wallpaper.jpg", "lock_subject_layer.png", "lock_subject_layer.key", "lock_custom_font",
    )

    // Hanya nama-nama ini yang boleh keluar dari zip (file tema datang dari internet).
    private val ALLOWED = Regex("""theme\.json|(widgets|icons|extras|pack)/(?!\.)[A-Za-z0-9._-]+""")

    fun packDir(context: Context, id: String): File =
        File(context.filesDir, "theme_packs/" + id.removePrefix(PACK_PREFIX).replace(Regex("[^A-Za-z0-9-]"), ""))

    fun isTheme(context: Context, uri: Uri): Boolean = runCatching {
        context.contentResolver.openInputStream(uri)!!.use { it.read() == 'P'.code && it.read() == 'K'.code }
    }.getOrDefault(false)

    fun export(context: Context, uri: Uri): Boolean = runCatching {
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
                    bundlePack(context, pack, File(work, "pack"))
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
                    .put("layout", layout.toJson())
                    .put("settings", BackupCodec.encode(values, null, System.currentTimeMillis()))
                    .toString(),
            )
            listOf("widgets", "icons").forEach { name ->
                File(context.filesDir, name).listFiles { f -> f.isFile }.orEmpty()
                    .forEach { it.copyTo(File(work, "$name/${it.name}"), overwrite = true) }
            }
            PresetExtras.save(context, File(work, "extras"), PREFS, FILES)
            ZipOutputStream(context.contentResolver.openOutputStream(uri, "wt")!!.buffered()).use { zip ->
                work.walkTopDown().filter { it.isFile }.forEach { file ->
                    zip.putNextEntry(ZipEntry(file.relativeTo(work).invariantSeparatorsPath))
                    file.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        } finally {
            work.deleteRecursively()
        }
    }.onFailure { com.hoisly.launcher.CrashLog.note(it) }.isSuccess

    /** Terapkan tema. Pemanggil harus memulai ulang proses kalau hasilnya true. */
    fun apply(context: Context, uri: Uri): Boolean = runCatching {
        val work = File(context.cacheDir, "theme_import").apply { deleteRecursively(); mkdirs() }
        try {
            unzip(context, uri, work)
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
            listOf("widgets", "icons").forEach { name ->
                File(work, name).listFiles().orEmpty()
                    .forEach { it.copyTo(File(context.filesDir, "$name/${it.name}"), overwrite = true) }
            }
            check(LauncherSettings.get(context).applyPreset(values))
            PresetExtras.restore(context, File(work, "extras"), keepMissing = true, prefNames = PREFS, fileNames = FILES)
            File(context.filesDir, "layout.json").writeText(layout)
        } finally {
            work.deleteRecursively()
        }
    }.onFailure { com.hoisly.launcher.CrashLog.note(it) }.isSuccess

    private fun unzip(context: Context, uri: Uri, work: File) {
        var total = 0L
        val buffer = ByteArray(64 * 1024)
        ZipInputStream(context.contentResolver.openInputStream(uri)!!.buffered()).use { zip ->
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

    /** Salin SELURUH ikon pack (bukan hanya aplikasi di HP ini) beserta pemetaan appfilter-nya. */
    private fun bundlePack(context: Context, pack: String, out: File) {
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
        val bitmap = Bitmap.createBitmap(ICON_PX, ICON_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        for (name in names) {
            if (!name.matches(Regex("[A-Za-z0-9_]+"))) continue
            runCatching {
                val res = source.resources
                val id = res.getIdentifier(name, "drawable", pack).takeIf { it != 0 } ?: res.getIdentifier(name, "mipmap", pack)
                if (id == 0) return@runCatching
                val drawable = res.getDrawable(id, source.theme)
                bitmap.eraseColor(0)
                drawable.setBounds(0, 0, ICON_PX, ICON_PX)
                drawable.draw(canvas)
                File(out, "$name.webp").outputStream().use { bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, 92, it) }
                saved++
            }
        }
        bitmap.recycle()
        check(saved > 0) { "Ikon pack tidak bisa dibaca" }
        File(out, "map.json").writeText(JSONObject().put("c", byComponent).put("p", byPackage).toString())
    }
}
