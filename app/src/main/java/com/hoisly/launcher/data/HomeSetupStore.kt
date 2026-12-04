package com.hoisly.launcher.data

import android.content.Context
import android.graphics.Bitmap
import java.io.FileOutputStream
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** Local, private snapshots of Home Screen arrangements. No export/import file is shown to users. */
class HomeSetupStore(context: Context) {
    private val directory = File(context.filesDir, "home_setups").apply { mkdirs() }

    data class Setup(val id: String, val name: String, val layout: LayoutData, val savedAt: Long, val previewPath: String? = null, val previewVersion: Int = 0)

    @Synchronized
    fun all(legacyGrid: GridSpec): List<Setup> = directory.listFiles { file -> file.extension == "setup" }
        .orEmpty().mapNotNull { file ->
            runCatching {
                val json = JSONObject(file.readText())
                val layout = layoutFromJson(json.getString("layout"), legacyGrid) ?: return@runCatching null
                Setup(json.getString("id"), json.getString("name"), layout, json.optLong("savedAt"), File(directory, "${json.getString("id")}.jpg").takeIf { it.isFile }?.absolutePath, json.optInt("previewVersion", 0))
            }.getOrNull()
        }.sortedByDescending { it.savedAt }

    @Synchronized
    fun save(name: String, layout: LayoutData, legacyGrid: GridSpec, preview: Bitmap? = null): List<Setup> {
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
        temp.writeText(JSONObject()
            .put("id", id)
            .put("name", clean)
            .put("savedAt", System.currentTimeMillis())
            .put("previewVersion", if (preview != null) CURRENT_PREVIEW_VERSION else 0)
            .put("layout", layout.toJson())
            .toString())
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
    }

    @Synchronized
    fun delete(id: String, legacyGrid: GridSpec): List<Setup> {
        File(directory, "$id.setup").delete()
        File(directory, "$id.jpg").delete()
        return all(legacyGrid)
    }
}
