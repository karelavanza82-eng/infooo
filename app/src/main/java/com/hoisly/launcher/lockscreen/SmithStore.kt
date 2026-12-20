package com.hoisly.launcher.lockscreen

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.hoisly.launcher.data.displayTemperature
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max

/*
 * v138 - SMITH (Widgetsmith-style custom widgets).
 *
 *  1. Smith Date: the date above the clock is a TEMPLATE. Text outside { } is shown as typed (emoji, words, anything),
 *     text inside { } is a live token that always follows the real time: {EEEE} {d} {MMM} {yyyy} {HH:mm} ... (any
 *     SimpleDateFormat pattern) or a live value like {bat} {temp}.
 *  2. Smith Widget: a lock-screen slot widget that is built freely from elements (text / emoji, ring, bar, shape, picture),
 *     each with its own position, size, colour and live source. Designs are made in Settings > Lock Screen > Smith and
 *     picked in the normal slot gallery of the lock screen.
 *
 * Written by hand, NOT compiled / run here (no Gradle / Android in this environment).
 */

/** Slot kind ids of Smith widgets: "smr_xxxx" = round (1 area) design, "smt_xxxx" = text (2 area) design. No ':' or ',' (slots are saved as "r:kind,t:kind"). */
internal const val SMITH_ROUND_PREFIX = "smr_"
internal const val SMITH_WIDE_PREFIX = "smt_"

/** Id of the single "clock decoration" design (stickers laid over the lock-screen clock). Not a slot widget: no prefix, hidden from the widget list. */
internal const val SMITH_CLOCK_DECOR_ID = "smclock"
/** Height / width of the decoration canvas; matches the clock box on the lock screen. */
internal const val SMITH_CLOCK_DECOR_RATIO = 0.55f

internal fun isSmithKind(kind: String): Boolean = kind.startsWith(SMITH_ROUND_PREFIX) || kind.startsWith(SMITH_WIDE_PREFIX)

internal fun smithKindFits(kind: String, wide: Boolean): Boolean =
    if (wide) kind.startsWith(SMITH_WIDE_PREFIX) && kind.length > SMITH_WIDE_PREFIX.length
    else kind.startsWith(SMITH_ROUND_PREFIX) && kind.length > SMITH_ROUND_PREFIX.length

/** Width of a 2-area Smith widget in dp, only used to size the designer's preview. */
internal const val SMITH_WIDE_DP = 165f
internal const val SMITH_HEIGHT_DP = 64f
internal const val SMITH_ROUND_DP = 64f

internal data class SmithElement(
    val id: String,
    /** text | ring | bar | shape | image */
    val type: String,
    /** Centre of the element, fraction of the widget (0..1). */
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    /** text: font size (sp) · ring: diameter (dp) · bar / shape: width (dp) · image: size (dp). */
    val size: Float = 16f,
    /** ring: stroke (dp) · bar: thickness (dp) · shape: height (dp). */
    val sizeB: Float = 6f,
    /** text: the text with {tokens} · image: file name. */
    val text: String = "",
    /** ring / bar: where the fill comes from (see [SmithSources]). */
    val source: String = "bat",
    /** ring / bar with source "fixed": 0..1. */
    val value: Float = 0.5f,
    val color: Long = 0xFFFFFFFFL,
    val alpha: Float = 1f,
    val bold: Boolean = true,
    /** text: font (0 Hoisly, 1 sans, 2 mono, 3 serif, 4 script) · ring: 0 ring, 1 gauge with dot, 2 ring on a disc · shape: 0 rounded, 1 pill / oval, 2 square · image: 0 plain, 1 circle, 2 rounded. */
    val style: Int = 0,
    val rotation: Float = 0f,
)

internal data class SmithDesign(
    /** The slot kind id (see [SMITH_ROUND_PREFIX]). */
    val id: String,
    val name: String,
    val wide: Boolean,
    val bgColor: Long = 0xFFFFFFFFL,
    val bgAlpha: Float = 0.14f,
    /** Corner radius of the background in dp (large = round). */
    val corner: Float = 32f,
    val elements: List<SmithElement> = emptyList(),
)

internal data class SmithDate(
    val enabled: Boolean = false,
    val template: String = DEFAULT_TEMPLATE,
    val size: Float = 20f,
    val bold: Boolean = true,
    /** 0 = the colour chosen in the lock editor, otherwise ARGB. */
    val color: Long = 0L,
    val alpha: Float = 0.74f,
) {
    companion object { const val DEFAULT_TEMPLATE = "{EEEE}, {d} {MMM}" }
}

/** Where a ring / bar gets its fill from. */
internal val SmithSources: List<Pair<String, String>> = listOf(
    "bat" to "Baterai",
    "tmp" to "Suhu",
    "uv" to "UV",
    "aqi" to "Kualitas udara",
    "pre" to "Hujan",
    "act" to "Kalori",
    "steps" to "Langkah",
    "day" to "Hari berjalan",
    "month" to "Bulan berjalan",
    "fixed" to "Nilai tetap",
)

/** Live tokens usable in text elements: {token} to label. Any SimpleDateFormat pattern also works, e.g. {EEEE} {d MMMM yyyy} {HH:mm}. */
internal val SmithLiveTokens: List<Pair<String, String>> = listOf(
    "bat" to "Baterai %", "charge" to "Ikon cas", "dev" to "Nama HP", "time" to "Jam", "day" to "Hari tgl",
    "temp" to "Suhu", "min" to "Suhu min", "max" to "Suhu max", "cond" to "Cuaca", "aqi" to "AQI", "rain" to "Hujan %",
    "uv" to "UV", "sun" to "Matahari", "alarm" to "Alarm", "steps" to "Langkah", "kcal" to "Kalori", "mnt" to "Menit aktif",
)

/** Date patterns offered as one-tap chips. */
internal val SmithDateTokens: List<Pair<String, String>> = listOf(
    "EEEE" to "Hari", "EEE" to "Hr singkat", "d" to "Tanggal", "dd" to "Tgl 2 digit", "MMM" to "Bln singkat", "MMMM" to "Bulan",
    "MM" to "Bln angka", "yyyy" to "Tahun", "HH:mm" to "Jam 24", "h:mm a" to "Jam 12", "w" to "Minggu ke",
)

private val WEATHER_TOKENS = setOf("temp", "min", "max", "cond", "aqi", "rain", "uv", "sun")
private val ACTIVITY_TOKENS = setOf("steps", "kcal", "mnt")

internal object SmithStore {
    private const val FILE = "hoisly_smith_v1"
    private const val KEY_DESIGNS = "designs_v1"
    private const val KEY_DATE = "date_v1"

    private val designsFlow = MutableStateFlow<List<SmithDesign>>(emptyList())
    val designs: StateFlow<List<SmithDesign>> = designsFlow
    private val dateFlow = MutableStateFlow(SmithDate())
    val date: StateFlow<SmithDate> = dateFlow

    @Volatile private var loaded = false

    private fun sp(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun init(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val prefs = sp(context)
            designsFlow.value = runCatching { decodeDesigns(prefs.getString(KEY_DESIGNS, "") ?: "") }.getOrDefault(emptyList())
            dateFlow.value = runCatching { decodeDate(prefs.getString(KEY_DATE, "") ?: "") }.getOrDefault(SmithDate())
            loaded = true
        }
    }

    fun find(id: String): SmithDesign? = designsFlow.value.firstOrNull { it.id == id }

    fun newId(wide: Boolean): String {
        val chars = "abcdefghijklmnopqrstuvwxyz0123456789"
        val rnd = java.util.Random()
        var id: String
        do {
            id = (if (wide) SMITH_WIDE_PREFIX else SMITH_ROUND_PREFIX) + (1..8).map { chars[rnd.nextInt(chars.length)] }.joinToString("")
        } while (find(id) != null)
        return id
    }

    fun newElementId(): String = "e" + java.lang.Long.toString(System.nanoTime(), 36)

    /** Inserts or replaces a design (matched by id) and saves. */
    fun save(context: Context, design: SmithDesign) {
        init(context)
        val list = designsFlow.value
        val next = if (list.any { it.id == design.id }) list.map { if (it.id == design.id) design else it } else list + design
        designsFlow.value = next
        sp(context).edit().putString(KEY_DESIGNS, encodeDesigns(next)).apply()
    }

    fun delete(context: Context, id: String) {
        init(context)
        val next = designsFlow.value.filterNot { it.id == id }
        designsFlow.value = next
        sp(context).edit().putString(KEY_DESIGNS, encodeDesigns(next)).apply()
        // A slot that still points at this design simply draws nothing; the gallery can empty it.
    }

    fun setDate(context: Context, date: SmithDate) {
        init(context)
        dateFlow.value = date
        sp(context).edit().putString(KEY_DATE, encodeDate(date)).apply()
    }

    // ------------------------------------------------------------------ pictures

    fun imageFile(context: Context, name: String): File = File(File(context.applicationContext.filesDir, "smith"), name.filter { it.isLetterOrDigit() || it == '_' || it == '.' })

    /** Copies a picked picture into the app (max 1024 px) and returns its file name, or null if it can not be read. Call off the main thread. */
    fun importImage(context: Context, uri: Uri): String? {
        return runCatching {
            val resolver = context.applicationContext.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / sample > 1024) sample *= 2
            val bmp = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: error("unreadable")
            val dir = File(context.applicationContext.filesDir, "smith").apply { mkdirs() }
            val name = "img_" + System.currentTimeMillis() + ".png"
            File(dir, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            name
        }.getOrNull()
    }

    // ------------------------------------------------------------------ json

    private fun encodeDesigns(list: List<SmithDesign>): String {
        val arr = JSONArray()
        list.forEach { d ->
            arr.put(JSONObject().apply {
                put("id", d.id); put("name", d.name); put("wide", d.wide)
                put("bgColor", d.bgColor); put("bgAlpha", d.bgAlpha.toDouble()); put("corner", d.corner.toDouble())
                put("elements", JSONArray().apply { d.elements.forEach { put(encodeElement(it)) } })
            })
        }
        return arr.toString()
    }

    private fun decodeDesigns(raw: String): List<SmithDesign> {
        if (raw.isBlank()) return emptyList()
        val arr = JSONArray(raw)
        val out = ArrayList<SmithDesign>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id")
            // v140: the clock decoration ("smclock") is not a slot kind, but it must survive an app restart too.
            if (!isSmithKind(id) && id != SMITH_CLOCK_DECOR_ID) continue
            val els = o.optJSONArray("elements")
            val elements = ArrayList<SmithElement>()
            if (els != null) for (j in 0 until els.length()) els.optJSONObject(j)?.let { elements.add(decodeElement(it)) }
            out.add(
                SmithDesign(
                    id = id, name = o.optString("name", "Smith"), wide = o.optBoolean("wide", id.startsWith(SMITH_WIDE_PREFIX)),
                    bgColor = o.optLong("bgColor", 0xFFFFFFFFL), bgAlpha = o.optDouble("bgAlpha", 0.14).toFloat(),
                    corner = o.optDouble("corner", 32.0).toFloat(), elements = elements,
                ),
            )
        }
        return out
    }

    private fun encodeElement(e: SmithElement) = JSONObject().apply {
        put("id", e.id); put("type", e.type); put("x", e.x.toDouble()); put("y", e.y.toDouble())
        put("size", e.size.toDouble()); put("sizeB", e.sizeB.toDouble()); put("text", e.text); put("source", e.source)
        put("value", e.value.toDouble()); put("color", e.color); put("alpha", e.alpha.toDouble()); put("bold", e.bold)
        put("style", e.style); put("rotation", e.rotation.toDouble())
    }

    private fun decodeElement(o: JSONObject) = SmithElement(
        id = o.optString("id").ifBlank { newElementId() }, type = o.optString("type", "text"),
        x = o.optDouble("x", 0.5).toFloat(), y = o.optDouble("y", 0.5).toFloat(),
        size = o.optDouble("size", 16.0).toFloat(), sizeB = o.optDouble("sizeB", 6.0).toFloat(),
        text = o.optString("text", ""), source = o.optString("source", "bat"), value = o.optDouble("value", 0.5).toFloat(),
        color = o.optLong("color", 0xFFFFFFFFL), alpha = o.optDouble("alpha", 1.0).toFloat(),
        bold = o.optBoolean("bold", true), style = o.optInt("style", 0), rotation = o.optDouble("rotation", 0.0).toFloat(),
    )

    private fun encodeDate(d: SmithDate) = JSONObject().apply {
        put("enabled", d.enabled); put("template", d.template); put("size", d.size.toDouble())
        put("bold", d.bold); put("color", d.color); put("alpha", d.alpha.toDouble())
    }.toString()

    private fun decodeDate(raw: String): SmithDate {
        if (raw.isBlank()) return SmithDate()
        val o = JSONObject(raw)
        return SmithDate(
            enabled = o.optBoolean("enabled", false), template = o.optString("template", SmithDate.DEFAULT_TEMPLATE),
            size = o.optDouble("size", 20.0).toFloat(), bold = o.optBoolean("bold", true),
            color = o.optLong("color", 0L), alpha = o.optDouble("alpha", 0.74).toFloat(),
        )
    }
}

// ---------------------------------------------------------------------------------------------------- tokens

/**
 * Fills the {tokens} of [template]. Live tokens ({bat}, {temp} ...) need [live]; every other token is read as a
 * SimpleDateFormat pattern at [nowMillis]. Unknown / invalid tokens stay as typed, so nothing the user wrote is lost.
 */
internal fun smithResolve(template: String, nowMillis: Long, live: LockLive?): String {
    if (template.indexOf('{') < 0) return template
    val sb = StringBuilder()
    var i = 0
    while (i < template.length) {
        val c = template[i]
        if (c == '{') {
            val end = template.indexOf('}', i + 1)
            if (end > i + 1) {
                val v = smithToken(template.substring(i + 1, end), nowMillis, live)
                if (v != null) { sb.append(v); i = end + 1; continue }
            }
        }
        sb.append(c)
        i++
    }
    return sb.toString()
}

private fun smithToken(name: String, nowMillis: Long, live: LockLive?): String? {
    val l = live
    fun temp(c: Double?): String = if (c == null || l == null) "--" else displayTemperature(c, l.fahrenheit).toString() + "°"
    when (name) {
        "bat" -> return if (l == null || l.level < 0) "--%" else "${l.level}%"
        "charge" -> return if (l != null && l.charging) "⚡" else ""
        "dev" -> return l?.deviceName ?: "--"
        "time" -> return l?.timeText ?: "--"
        "day" -> return l?.dayText ?: "--"
        "temp" -> return temp(l?.tempC)
        "min" -> return temp(l?.minC)
        "max" -> return temp(l?.maxC)
        "cond" -> return l?.condition?.name?.replace(Regex("([a-z])([A-Z])"), "$1 $2") ?: "--"
        "aqi" -> return l?.aqi?.toString() ?: "--"
        "rain" -> return l?.precip?.let { "$it%" } ?: "--"
        "uv" -> return l?.uv?.toString() ?: "--"
        "sun" -> return l?.sunText ?: "--"
        "alarm" -> return l?.alarmText ?: "--"
        "steps" -> return l?.steps?.toString() ?: "--"
        "kcal" -> return l?.kcal?.toString() ?: "--"
        "mnt" -> return l?.minutes?.toString() ?: "--"
    }
    if (name.isBlank()) return null
    val locale = Locale.getDefault()
    return runCatching { SimpleDateFormat(name, locale).format(Date(nowMillis)).replaceFirstChar { it.titlecase(locale) } }.getOrNull()
}

/** The lock-screen date text for the Smith Date settings. */
internal fun smithDateText(date: SmithDate, nowMillis: Long): String = smithResolve(date.template, nowMillis, null)

/** What a ring / bar fills to, 0..1. */
internal fun smithFraction(source: String, value: Float, l: LockLive): Float {
    val f: Float = when (source) {
        "bat" -> if (l.level < 0) 0f else l.level / 100f
        "tmp" -> {
            val t = l.tempC; val lo = l.minC; val hi = l.maxC
            if (t != null && lo != null && hi != null && hi > lo) ((t - lo) / (hi - lo)).toFloat() else 0f
        }
        "uv" -> (l.uv ?: 0) / 11f
        "aqi" -> (l.aqi ?: 0) / 300f
        "pre" -> (l.precip ?: 0) / 100f
        "act" -> (l.kcal ?: 0) / 350f
        "steps" -> (l.steps ?: 0L) / 10000f
        "day" -> {
            val c = Calendar.getInstance().apply { timeInMillis = l.nowMillis }
            (c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)) / 1440f
        }
        "month" -> {
            val c = Calendar.getInstance().apply { timeInMillis = l.nowMillis }
            c.get(Calendar.DAY_OF_MONTH).toFloat() / c.getActualMaximum(Calendar.DAY_OF_MONTH)
        }
        else -> value
    }
    return f.coerceIn(0f, 1f)
}

/** The data kinds [rememberLockLive] must load for this design (weather, activity). */
internal fun smithNeeds(design: SmithDesign): Set<String> {
    val out = HashSet<String>()
    design.elements.forEach { e ->
        when (e.type) {
            "text" -> Regex("\\{([^{}]+)\\}").findAll(e.text).forEach { m ->
                val t = m.groupValues[1]
                if (t in WEATHER_TOKENS) out.add("tmp")
                if (t in ACTIVITY_TOKENS) out.add("act")
            }
            "ring", "bar" -> when (e.source) {
                "tmp", "uv", "aqi", "pre" -> out.add("tmp")
                "act", "steps" -> out.add("act")
            }
        }
    }
    return out
}

/** The kinds [rememberLockLive] needs for [slots]: stock kinds as they are, Smith designs by what they show. */
internal fun lockLiveKinds(context: Context, slots: List<LockSlot>): Set<String> {
    SmithStore.init(context)
    val out = HashSet<String>()
    slots.forEach { s ->
        if (isSmithKind(s.kind)) SmithStore.find(s.kind)?.let { out.addAll(smithNeeds(it)) } else out.add(s.kind)
    }
    return out
}
