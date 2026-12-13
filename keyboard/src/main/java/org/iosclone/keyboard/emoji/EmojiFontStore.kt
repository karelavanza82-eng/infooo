package org.iosclone.keyboard.emoji

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import java.io.File

/**
 * A emoji font file the user picked themselves (Settings). It is copied into the app's private
 * storage and only kept when Android can really draw it. The app does not ship or download it.
 */
object EmojiFontStore {
    const val SOURCE_BUILTIN = "builtin"
    const val SOURCE_SYSTEM = "system"
    const val SOURCE_CUSTOM = "custom"
    private const val MAX_BYTES = 80L * 1024 * 1024

    fun file(context: Context) = File(context.filesDir, "emoji_custom.ttf")

    fun hasCustom(context: Context): Boolean = file(context).let { it.isFile && it.length() > 0 }

    /** Typeface.Builder gives null for an unreadable file (createFromFile would hand back the default font). */
    fun load(f: File): Typeface? = try { Typeface.Builder(f).build() } catch (_: Throwable) { null }

    fun import(context: Context, uri: Uri): Boolean {
        val target = file(context)
        val tmp = File(target.parentFile, target.name + ".part")
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return false
            var total = 0L
            input.use { ins ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = ins.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > MAX_BYTES) { tmp.delete(); return false }
                        out.write(buf, 0, n)
                    }
                }
            }
            val tf = load(tmp)
            if (tf == null || !EmojiTextView.drawsEmoji(tf)) { tmp.delete(); false }
            else {
                if (target.exists()) target.delete()
                tmp.renameTo(target)
            }
        } catch (e: Throwable) { tmp.delete(); false }
    }

    fun delete(context: Context) { file(context).delete() }
}
