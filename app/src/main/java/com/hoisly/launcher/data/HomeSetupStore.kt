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

    data class Setup(val id: String, val name: String, val layout: LayoutData, val savedAt: Long, val previewPath: String? = null)

    @Synchronized
    fun all(legacyGrid: GridSpec): List<Setup> = directory.listFiles { file -> file.extension == "setup" }
        .orEmpty().mapNotNull { file ->
            runCatching {
                val json = JSONObject(file.readText())
                val layout = layoutFromJson(json.getString("layout"), legacyGrid) ?: return@runCatching null
                Setup(json.getString("id"), json.getString("name"), layout, json.optLong("savedAt"), File(directory, "${json.getString("id")}.jpg").takeIf { it.isFile }?.absolutePath)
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
            .put("layout", layout.toJson())
            .toString())
        check(temp.renameTo(file)) { "Unable to save Home Screen setup" }
        return all(legacyGrid)
    }

    @Synchronized
    fun delete(id: String, legacyGrid: GridSpec): List<Setup> {
        File(directory, "$id.setup").delete()
        File(directory, "$id.jpg").delete()
        return all(legacyGrid)
    }
}
