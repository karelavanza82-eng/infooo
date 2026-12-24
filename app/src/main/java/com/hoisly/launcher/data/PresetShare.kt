package com.hoisly.launcher.data

import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.zip.Deflater
import java.util.zip.Inflater
import java.util.Base64

/**
 * Preset sharing through QR codes.
 *
 * Shareable visual data (Home layout, widget placement and appearance preferences) is serialised to JSON,
 * compressed and cut into numbered QR frames. Personal photos, wallpaper, custom icon files and private settings
 * never leave the device. The receiver keeps its own personal assets.
 */
object PresetShare {
    const val MAGIC = "HSLY1"
    const val CHUNK_BYTES = 600
    const val MAX_FRAMES = 60
    private const val MAX_INFLATED = 6_000_000
    internal val BLOCKED = Regex("(?i)((^|_)(pin|passcode|password|passwd)(_|$)|hash|salt|secret|token|onboarding|credential)")
    // Mirror LauncherSettings' look-only preferences. Unknown keys are denied by default.
    private val SHAREABLE_SETTING_KEYS = setOf(
        "blur_effect", "custom_text_size", "text_scale", "icon_label_spacing",
        "grid_margin_side", "grid_margin_top", "grid_margin_bottom", "grid_row_gap", "grid_alignment",
        "widget_grid_side", "widget_grid_top", "widget_grid_gap", "widget_grid_row_height",
        "page_transition", "open_close_animation", "app_open_animation_style", "app_close_animation_style",
        "resume_animation", "animation_speed_percent", "unlock_spring_percent", "notification_spring_percent",
        "glass_tint", "glass_edge", "glass_mode", "performance_mode", "glass_refraction", "glass_tilt_light",
        "home_blur", "home_blur_radius", "menu_dim",
        "icon_scale", "icon_corner", "show_labels", "icon_appearance", "icon_pack_package",
        "icon_tint_wallpaper", "icon_tint_color", "icon_tint_saturation", "tint_custom_icons", "icon_edge",
        "pack_color_hue", "pack_color_saturation", "pack_color_brightness", "pack_color_tint", "pack_color_tint_amount", "pack_color_auto",
        "notification_badges", "notification_badge_color", "show_dock", "dock_slots", "dock_background",
        "show_page_pill", "dynamic_color", "lab_wallpaper_dim", "lab_settings_text_scale", "lab_settings_dim",
    )

    /** Strict allowlist: only visual settings and icon-pack selection leave the phone. */
    fun safeSettings(values: Map<String, Any?>): Map<String, Any> = values
        .filterKeys { (it in SHAREABLE_SETTING_KEYS || it.startsWith("area_")) && !BLOCKED.containsMatchIn(it) }
        .filterValues { it != null }
        .mapValues { (_, value) -> requireNotNull(value) }

    /** Removes device-bound and personal widget data while preserving the actual Home arrangement. */
    fun shareSafeLayout(layout: LayoutData): LayoutData {
        fun safeWidget(widget: PageWidget): PageWidget? = when (widget) {
            is WidgetItem -> widget.copy(photo = null, quoteText = null, quoteAuthor = null)
            // Android AppWidget IDs are allocated per device and cannot work on another phone.
            is AppWidgetItem -> null
            is WidgetStack -> widget.copy(items = widget.items.mapNotNull(::safeWidget)).normalizedStack()
        }
        fun safeItem(item: HomeItem): HomeItem? = if (item is PageWidget) safeWidget(item) else item
        val cellIdRemap = mutableMapOf<String, String>()
        val pages = layout.pages.map { page -> page.mapNotNull { item ->
            safeItem(item)?.also { cellIdRemap[item.id] = it.id }
        } }
        val dock = layout.dock.mapNotNull(::safeItem)
        val today = layout.today.mapNotNull(::safeWidget)
        val cells = layout.cells.mapNotNull { (oldId, cell) -> cellIdRemap[oldId]?.let { it to cell } }.toMap()
        return layout.copy(
            pages = pages,
            dock = dock,
            today = today,
            removed = emptySet(),
            cells = cells,
            known = null,
        )
    }

    class Shared(
        val name: String,
        val layoutJson: String,
        val settings: Map<String, Any>,
        val wallpaper: ByteArray?,
        val photos: Map<String, ByteArray>,
        val icons: Map<String, ByteArray>,
    ) {
        /** Full preset content read from the shared image file; null after a camera scan. */
        var media: ByteArray? = null
    }

    class Built(val frames: List<String>, val tooBig: Boolean)

    class Frame(val session: String, val index: Int, val total: Int, val data: ByteArray)

    // ---------------------------------------------------------------- build

    fun build(name: String, layoutJson: String, settings: Map<String, Any?>): Built {
        val payload = encode(name, layoutJson, settings)
        val qrFrames = frames(payload)
        return if (qrFrames.size <= MAX_FRAMES) Built(qrFrames, false) else Built(emptyList(), true)
    }

    private fun b64(bytes: ByteArray) = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    private fun unb64(text: String) = Base64.getUrlDecoder().decode(text)

    private fun encode(name: String, layoutJson: String, settings: Map<String, Any?>): ByteArray {
        val root = JSONObject()
            .put("f", 1)
            .put("n", name)
            .put("l", layoutJson)
            .put("s", BackupCodec.encode(safeSettings(settings), null, 0L))
        val raw = root.toString().toByteArray(Charsets.UTF_8)
        val deflater = Deflater(Deflater.BEST_COMPRESSION, true)
        deflater.setInput(raw); deflater.finish()
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        while (!deflater.finished()) out.write(buffer, 0, deflater.deflate(buffer))
        deflater.end()
        return out.toByteArray()
    }

    private fun frames(payload: ByteArray): List<String> {
        val session = java.lang.Long.toString(System.nanoTime() and 0xFFFFFFL, 36)
        val total = (payload.size + CHUNK_BYTES - 1) / CHUNK_BYTES
        return (0 until total).map { i ->
            val chunk = payload.copyOfRange(i * CHUNK_BYTES, minOf(payload.size, (i + 1) * CHUNK_BYTES))
            "$MAGIC|$session|$i|$total|${b64(chunk)}"
        }
    }

    // ---------------------------------------------------------------- parse

    /** Null when [text] is not one of our frames. */
    fun parseFrame(text: String): Frame? = runCatching {
        val p = text.trim().split('|')
        if (p.size != 5 || p[0] != MAGIC) return null
        val index = p[2].toInt(); val total = p[3].toInt()
        if (p[1].length !in 1..24 || !p[1].matches(Regex("[A-Za-z0-9_-]+"))) return null
        if (total !in 1..MAX_FRAMES || index !in 0 until total || p[4].length !in 1..800) return null
        val data = unb64(p[4])
        if (data.isEmpty() || data.size > CHUNK_BYTES) return null
        Frame(p[1], index, total, data)
    }.getOrNull()

    /** Collects frames of one session (in any order) and rebuilds the preset when complete. */
    class Assembler {
        private var session: String? = null
        private var total = 0
        private val parts = HashMap<Int, ByteArray>()
        val received: Int get() = parts.size
        val expected: Int get() = total
        val isComplete: Boolean get() = total > 0 && parts.size == total

        /** True when the frame was new. A frame of another session starts over. */
        fun add(frame: Frame): Boolean {
            if (frame.session.length !in 1..24 || !frame.session.matches(Regex("[A-Za-z0-9_-]+")) ||
                frame.total !in 1..MAX_FRAMES || frame.index !in 0 until frame.total ||
                frame.data.isEmpty() || frame.data.size > CHUNK_BYTES) return false
            if (session != frame.session || total != frame.total) { session = frame.session; total = frame.total; parts.clear() }
            if (parts.containsKey(frame.index)) return false
            parts[frame.index] = frame.data.copyOf()
            return true
        }

        fun reset() { session = null; total = 0; parts.clear() }

        fun result(): Shared? {
            if (!isComplete) return null
            val all = ByteArrayOutputStream()
            for (i in 0 until total) all.write(parts[i] ?: return null)
            return decode(all.toByteArray())
        }
    }

    fun decode(payload: ByteArray): Shared? = runCatching {
        if (payload.isEmpty() || payload.size > MAX_FRAMES * CHUNK_BYTES) return null
        val inflater = Inflater(true)
        val decoded = try {
            inflater.setInput(payload)
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (!inflater.finished()) {
                val n = inflater.inflate(buffer)
                if (n == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) break
                    return null
                }
                out.write(buffer, 0, n)
                if (out.size() > MAX_INFLATED) return null // zip-bomb guard
            }
            if (!inflater.finished()) return null
            out.toByteArray()
        } finally {
            inflater.end()
        }
        val root = JSONObject(String(decoded, Charsets.UTF_8))
        if (root.optInt("f") != 1) return null
        val settings = BackupCodec.decode(root.getString("s"))?.settings.orEmpty()
        Shared(
            name = root.getString("n").trim().take(40).ifEmpty { "Preset QR" },
            layoutJson = root.getString("l"),
            settings = safeSettings(settings),
            // Older or modified payloads may contain these fields; never import personal media from QR.
            wallpaper = null,
            photos = emptyMap(),
            icons = emptyMap(),
        )
    }.getOrNull()
}
