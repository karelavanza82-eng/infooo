package com.hoisly.launcher.data

import android.content.Context
import android.graphics.Bitmap
import java.io.FileOutputStream
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** Local, private snapshots of Home Screen arrangements. No export/import file is shown to users. */
class HomeSetupStore(context: Context) {
    private val appContext = context.applicationContext
    private val directory = File(context.filesDir, "home_setups").apply { mkdirs() }

    /** Widget photos and custom app icons live here; a preset keeps its own copy of both. */
    private fun assetDir(id: String) = File(directory, "$id.assets")
    private val livePhotos get() = File(appContext.filesDir, "widgets")
    private val liveIcons get() = File(appContext.filesDir, "icons")

    private fun copyFlat(from: File, to: File) {
        to.deleteRecursively()
        val files = from.listFiles { f -> f.isFile }.orEmpty()
        if (files.isEmpty()) return
        to.mkdirs()
        files.forEach { it.copyTo(File(to, it.name), overwrite = true) }
    }

    data class Setup(
        val id: String, val name: String, val layout: LayoutData, val savedAt: Long,
        val previewPath: String? = null, val previewVersion: Int = 0,
        /** Transparent screenshot of the real Home (icons, widgets, dock) without the wallpaper; drawn over the CURRENT wallpaper. */
        val overlayPath: String? = null,
        /** Launcher settings of the preset (icon pack, glass, animations...). Null for presets saved before this existed. */
        val settings: Map<String, Any>? = null,
        /** The wallpaper the preset was saved with (raw image file), or null for presets saved before wallpapers were kept. */
        val wallpaperPath: String? = null,
        /** Imported QR setups change layout/appearance only and must leave the receiver's personal assets untouched. */
        val preserveAssets: Boolean = false,
    ) {
        val isFull: Boolean get() = settings != null
        val hasWallpaper: Boolean get() = wallpaperPath != null
    }

    @Synchronized
    fun all(legacyGrid: GridSpec): List<Setup> = directory.listFiles { file -> file.extension == "setup" }
        .orEmpty().mapNotNull { file ->
            runCatching {
                val json = JSONObject(file.readText())
                val layout = layoutFromJson(json.getString("layout"), legacyGrid) ?: return@runCatching null
                Setup(json.getString("id"), json.getString("name"), layout, json.optLong("savedAt"), File(directory, "${json.getString("id")}.jpg").takeIf { it.isFile }?.absolutePath, json.optInt("previewVersion", 0),
                    File(directory, "${json.getString("id")}.png").takeIf { it.isFile }?.absolutePath,
                    json.optString("settingsBackup").takeIf { it.isNotEmpty() }?.let { BackupCodec.decode(it)?.settings },
                    File(assetDir(json.getString("id")), WALLPAPER_FILE).takeIf { it.isFile }?.absolutePath,
                    json.optBoolean("preserveAssets", false))
            }.getOrNull()
        }.sortedByDescending { it.savedAt }

    @Synchronized
    fun save(name: String, layout: LayoutData, legacyGrid: GridSpec, preview: Bitmap? = null, settings: Map<String, Any?>? = null, overlay: Bitmap? = null, wallpaper: File? = null): List<Setup> {
        val clean = name.trim().take(40)
        require(clean.isNotEmpty()) { "Setup name cannot be empty" }
        val existing = all(legacyGrid).firstOrNull { it.name.equals(clean, ignoreCase = true) }
        val id = existing?.id ?: UUID.randomUUID().toString()
        val file = File(directory, "$id.setup")
        val temp = File(directory, "$id.tmp")
        if (preview != null) {
            val imageTemp = File(directory, "$id.jpg.tmp")
            val imageFile = File(directory, "$id.jpg")
            FileOutputStream(imageTemp).use { out ->
                check(preview.compress(Bitmap.CompressFormat.JPEG, 88, out)) { "Unable to encode setup preview" }
            }
            if (imageFile.exists()) imageFile.delete()
            check(imageTemp.renameTo(imageFile)) { "Unable to save setup preview" }
        }
        if (overlay != null) {
            val overlayTemp = File(directory, "$id.png.tmp")
            val overlayFile = File(directory, "$id.png")
            FileOutputStream(overlayTemp).use { out ->
                check(overlay.compress(Bitmap.CompressFormat.PNG, 100, out)) { "Unable to encode setup screenshot" }
            }
            if (overlayFile.exists()) overlayFile.delete()
            check(overlayTemp.renameTo(overlayFile)) { "Unable to save setup screenshot" }
        }
        temp.writeText(JSONObject()
            .put("id", id)
            .put("name", clean)
            .put("savedAt", System.currentTimeMillis())
            .put("previewVersion", if (preview != null) CURRENT_PREVIEW_VERSION else 0)
            .put("hasScreenshot", overlay != null)
            .put("layout", layout.toJson())
            .apply { if (settings != null) put("settingsBackup", BackupCodec.encode(settings, null, System.currentTimeMillis())) }
            .toString())
        // Full preset: keep this preset's own copy of every widget photo and custom icon.
        if (settings != null) {
            copyFlat(livePhotos, File(assetDir(id), "widgets"))
            copyFlat(liveIcons, File(assetDir(id), "icons"))
            PresetExtras.save(appContext, File(assetDir(id), "extras"))
        }
        // The preset keeps its own copy of the wallpaper, so applying it brings the whole look back, not only the layout.
        if (wallpaper != null && wallpaper.isFile) {
            assetDir(id).mkdirs()
            wallpaper.copyTo(File(assetDir(id), WALLPAPER_FILE), overwrite = true)
        }
        check(temp.renameTo(file)) { "Unable to save Home Screen setup" }
        return all(legacyGrid)
    }


    /** Rebuilds a thumbnail for an older saved setup without changing its saved layout or date. */
    @Synchronized
    fun updatePreview(id: String, preview: Bitmap) {
        val setupFile = File(directory, "$id.setup")
        if (!setupFile.isFile) return
        val imageTemp = File(directory, "$id.jpg.tmp")
        val imageFile = File(directory, "$id.jpg")
        FileOutputStream(imageTemp).use { out ->
            check(preview.compress(Bitmap.CompressFormat.JPEG, 88, out)) { "Unable to encode setup preview" }
        }
        if (imageFile.exists()) check(imageFile.delete()) { "Unable to replace setup preview" }
        check(imageTemp.renameTo(imageFile)) { "Unable to save setup preview" }
        val json = JSONObject(setupFile.readText()).put("previewVersion", CURRENT_PREVIEW_VERSION)
        val temp = File(directory, "$id.setup.tmp")
        temp.writeText(json.toString())
        check(temp.renameTo(setupFile)) { "Unable to update setup metadata" }
    }

    companion object {
        private const val CURRENT_PREVIEW_VERSION = 1
        private const val WALLPAPER_FILE = "wallpaper.img"
    }

    /**
     * Puts a locally saved preset's widget photos and custom icons back in place. Imported QR presets set
     * preserveAssets and intentionally leave the receiver's personal media untouched.
     */
    @Synchronized
    fun restoreAssets(id: String) {
        val metadata = File(directory, "$id.setup")
        // Imported presets only add or replace; the receiver's other pictures stay.
        val imported = runCatching { JSONObject(metadata.readText()).optBoolean("preserveAssets", false) }.getOrDefault(false)
        val root = assetDir(id)
        if (!root.isDirectory) return
        fun restore(from: File, to: File) {
            // The preset replaces everything: pictures that are not part of it must not leak into it.
            if (!imported) to.listFiles { f -> f.isFile }.orEmpty().forEach { it.delete() }
            val files = from.listFiles { f -> f.isFile }.orEmpty()
            if (files.isEmpty()) return
            to.mkdirs()
            files.forEach { it.copyTo(File(to, it.name), overwrite = true) }
        }
        restore(File(root, "widgets"), livePhotos)
        restore(File(root, "icons"), liveIcons)
        PresetExtras.restore(appContext, File(root, "extras"), keepMissing = imported)
    }


    /** Renames a saved preset in place (same id, same files). False when the name is empty, taken, or the preset is gone. */
    @Synchronized
    fun rename(id: String, newName: String, legacyGrid: GridSpec): Boolean {
        val clean = newName.trim().take(40)
        if (clean.isEmpty()) return false
        if (all(legacyGrid).any { it.id != id && it.name.equals(clean, ignoreCase = true) }) return false
        val file = File(directory, "$id.setup")
        if (!file.isFile) return false
        val temp = File(directory, "$id.rename.tmp")
        temp.writeText(JSONObject(file.readText()).put("name", clean).toString())
        if (!temp.renameTo(file)) { temp.delete(); return false }
        return true
    }

    /** Files of a saved preset that a QR share carries: widget photos and custom icons. */
    @Synchronized
    fun assetFiles(id: String, sub: String): List<File> = File(assetDir(id), sub).listFiles { f -> f.isFile }.orEmpty().toList()

    /** Everything of a saved preset except pictures with a human face. */
    fun shareMedia(id: String): PresetMedia.Packed = PresetMedia.pack(assetDir(id))

    /** Imports a preset received through a QR code as a new saved preset. Returns its id, or null when its layout is unreadable. */
    @Synchronized
    fun importShared(shared: PresetShare.Shared, legacyGrid: GridSpec): String? {
        val layout = layoutFromJson(shared.layoutJson, legacyGrid)?.let(PresetShare::shareSafeLayout) ?: return null
        val taken = all(legacyGrid).map { it.name.lowercase() }.toSet()
        var name = shared.name.take(40)
        if (name.lowercase() in taken) {
            var n = 2
            while ("${shared.name.take(34)} ($n)".lowercase() in taken) n++
            name = "${shared.name.take(34)} ($n)"
        }
        val id = UUID.randomUUID().toString()
        val temp = File(directory, "$id.tmp")
        try {
            // Shared presets intentionally carry no personal widget photos, wallpaper or custom icon files.
            // preserveAssets makes applying the imported layout leave the receiver's current assets untouched.
            shared.media?.let { PresetMedia.unpack(it, assetDir(id)) }
            temp.writeText(JSONObject()
                .put("id", id).put("name", name).put("savedAt", System.currentTimeMillis())
                .put("previewVersion", 0).put("hasScreenshot", false).put("preserveAssets", true)
                .put("layout", layout.toJson())
                .put("settingsBackup", BackupCodec.encode(PresetShare.safeSettings(shared.settings), null, System.currentTimeMillis()))
                .toString())
            check(temp.renameTo(File(directory, "$id.setup"))) { "Unable to save imported preset" }
            return id
        } catch (error: Throwable) {
            assetDir(id).deleteRecursively()
            temp.delete()
            throw error
        }
    }

    @Synchronized
    fun delete(id: String, legacyGrid: GridSpec): List<Setup> {
        assetDir(id).deleteRecursively()
        File(directory, "$id.setup").delete()
        File(directory, "$id.jpg").delete()
        File(directory, "$id.png").delete()
        return all(legacyGrid)
    }
}
