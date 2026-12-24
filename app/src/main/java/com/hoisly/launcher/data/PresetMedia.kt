package com.hoisly.launcher.data

import android.graphics.ImageDecoder
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.max

/** Full preset content carried at the end of the shared PNG: [png][zip][zip size: 8 bytes][HSLYMED1]. */
object PresetMedia {
    private val MARK = "HSLYMED1".toByteArray()
    private const val MAX_BYTES = 80_000_000L
    private val PATH = Regex("(wallpaper\\.img|(icons|extras)/[A-Za-z0-9_.-]+)")

    class Packed(val bytes: ByteArray, val skipped: Int)

    /** Anything that cannot be checked counts as "has a face", so it is never shared by mistake. */
    private fun hasFace(file: File): Boolean = runCatching {
        // Only the first frame could be checked, so moving pictures are never shared.
        val head = file.inputStream().use { it.readNBytes(64) }.toString(Charsets.ISO_8859_1)
        if (head.startsWith("GIF8") || head.contains("ANIM") || head.contains("ftyp")) return true
        val bmp = ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { d, info, _ ->
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val long = max(info.size.width, info.size.height)
            if (long > 1600) d.setTargetSize(max(1, info.size.width * 1600 / long), max(1, info.size.height * 1600 / long))
        }.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
        val detector = FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .setMinFaceSize(0.04f).build()
        )
        try { Tasks.await(detector.process(InputImage.fromBitmap(bmp, 0))).isNotEmpty() }
        finally { detector.close(); bmp.recycle() }
    }.getOrDefault(true)

    /** Must run off the main thread. */
    fun pack(root: File): Packed {
        val files = root.walkTopDown().filter { it.isFile }
            .associateBy { it.relativeTo(root).invariantSeparatorsPath }
            .filterKeys { PATH.matches(it) }
        val text = setOf("extras/custom_icons.json", "extras/prefs.json", "extras/lock_subject_layer.key")
        val bad = files.filter { it.key !in text && hasFace(it.value) }.keys.toMutableSet()
        // A cut-out person and its wallpaper belong together.
        if ("extras/lockscreen_own_wallpaper.jpg" in bad || "extras/lock_subject_layer.png" in bad) {
            bad += "extras/lock_subject_layer.png"; bad += "extras/lock_subject_layer.key"
        }
        if ("extras/notification_center_wallpaper.jpg" in bad) bad += "extras/notification_center_subject.png"
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            files.filterKeys { it !in bad }.forEach { (path, file) ->
                zip.putNextEntry(ZipEntry(path))
                zip.write(if (path == "extras/prefs.json") clean(file.readText()) else file.readBytes())
                zip.closeEntry()
            }
        }
        return Packed(out.toByteArray(), files.keys.count { it in bad && !it.endsWith(".key") })
    }

    private fun clean(json: String): ByteArray {
        val all = JSONObject(json)
        all.keys().forEach { name ->
            val prefs = all.getJSONObject(name)
            prefs.keys().asSequence().toList()
                .filter { PresetShare.BLOCKED.containsMatchIn(it) }.forEach { prefs.remove(it) }
        }
        return all.toString().toByteArray()
    }

    fun trailer(zip: ByteArray): ByteArray =
        zip + ByteBuffer.allocate(8).putLong(zip.size.toLong()).array() + MARK

    fun read(png: ByteArray): ByteArray? {
        val end = png.size - MARK.size
        if (end < 8 || !png.copyOfRange(end, png.size).contentEquals(MARK)) return null
        val size = ByteBuffer.wrap(png, end - 8, 8).long
        if (size <= 0 || size > end - 8 || size > MAX_BYTES) return null
        return png.copyOfRange(end - 8 - size.toInt(), end - 8)
    }

    fun unpack(zip: ByteArray, root: File) {
        var total = 0L
        val buffer = ByteArray(8192)
        ZipInputStream(ByteArrayInputStream(zip)).use { input ->
            while (true) {
                val entry = input.nextEntry ?: break
                if (!PATH.matches(entry.name) || entry.name.endsWith("..")) continue
                val to = File(root, entry.name).apply { parentFile?.mkdirs() }
                to.outputStream().use { out ->
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        total += n
                        check(total <= MAX_BYTES) { "Preset terlalu besar" }
                        out.write(buffer, 0, n)
                    }
                }
            }
        }
    }
}
