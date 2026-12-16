package com.hoisly.launcher.lockscreen

/** One lock-screen widget the user can add: its id (stored), its names and how wide it is on screen. */
internal data class LockWidgetSpec(
    val id: String,
    val label: String,
    val description: String,
    val widthDp: Int,
)

/**
 * The widgets of the iOS 16 lock-screen reference that Hoisly has real data for. Which ones are on the lock screen is
 * stored as a comma separated list of ids ([LockScreenPreferences.lockWidgets]); the order is the order on screen.
 *
 * Kept free of Compose so the width rules can be unit tested. The widgets share one row with the shortcuts, so the
 * sum of their widths (plus gaps) has to stay inside [BUDGET_DP].
 */
internal object LockWidgetCatalog {
    /** Width available to the left widget group, chosen so it also fits a 360 dp wide phone. */
    const val BUDGET_DP = 224
    const val GAP_DP = 8

    val all: List<LockWidgetSpec> = listOf(
        LockWidgetSpec("info", "Info device", "Baterai dan nama HP", 112),
        LockWidgetSpec("ring_battery", "Ring baterai", "Sisa baterai", 64),
        LockWidgetSpec("ring_storage", "Ring disk", "Penyimpanan yang terpakai", 64),
        LockWidgetSpec("ring_day", "Ring hari", "Bagian hari yang sudah lewat", 64),
        LockWidgetSpec("rain_wide", "Hujan", "Peluang hujan hari ini", 150),
        LockWidgetSpec("rain_ring", "Ring hujan", "Peluang hujan saat ini", 64),
        LockWidgetSpec("precip_chart", "Grafik hujan", "Peluang hujan per jam, 24 jam ke depan", 150),
        LockWidgetSpec("date_circle", "Tanggal", "Hari dan tanggal hari ini", 64),
        LockWidgetSpec("clock_circle", "Jam zona", "Jam dan zona waktu HP", 64),
        LockWidgetSpec("alarm", "Alarm", "Alarm berikutnya", 112),
    )

    private val ids: Set<String> = all.map { it.id }.toSet()

    fun spec(id: String): LockWidgetSpec? = all.firstOrNull { it.id == id }

    /** Known ids of a stored list, in order, without repeats. Anything else (including the "-" for empty) is dropped. */
    fun parse(csv: String): List<String> = csv.split(',').map { it.trim() }.filter { it in ids }.distinct()

    fun totalWidth(list: List<String>): Int =
        list.sumOf { spec(it)?.widthDp ?: 0 } + GAP_DP * (list.size - 1).coerceAtLeast(0)

    fun fits(list: List<String>): Boolean = totalWidth(list) <= BUDGET_DP

    /** Whether [id] can still be added to [list] without leaving the width budget. */
    fun canAdd(list: List<String>, id: String): Boolean = id in ids && id !in list && fits(list + id)

    /** The longest prefix-greedy selection of [list] that fits: a widget that would overflow is skipped. */
    fun fit(list: List<String>): List<String> {
        val out = mutableListOf<String>()
        for (id in list.filter { it in ids }.distinct()) if (fits(out + id)) out += id
        return out
    }

    /** Text stored for [list]; "-" means the user removed every widget (an empty text means "never chosen"). */
    fun encode(list: List<String>): String = fit(list).joinToString(",").ifEmpty { "-" }
}
