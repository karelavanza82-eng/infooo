package com.hoisly.launcher.data

/**
 * Widget footprint on the home grid, in cells, like iOS. The spans stay the same on wider
 * grids: a medium widget is four cells wide on a six-column grid too, it is not stretched.
 */
enum class WidgetSize(val span: Span) {
    Small(Span(2, 2)),
    Medium(Span(4, 2)),
    Large(Span(4, 4)),
    /** Tall pill, one cell wide and two high (the blue reference home screen). */
    Tall(Span(1, 2)),
    /** Two cells wide, four high. */
    TallLarge(Span(2, 4)),
    /** Low and short: two cells wide, one high ("Rendah"). */
    Pill(Span(2, 1)),
    /** Low and long: four cells wide, one high ("Panjang"). */
    Strip(Span(4, 1)),
}

/** Visual version selected independently for each placed widget. */
/** [Auto]: blurred glass tinted with the wallpaper's main colour (follows it when the wallpaper changes). */
enum class WidgetVisualStyle {
    Light, Dark, LiquidGlass, Auto,
    /** Frosted (blurred) glass, dark and light. */
    FrostedDark, FrostedLight,
    /** Liquid (lens) glass, dark and light. */
    LiquidDark, LiquidLight,
    /** Deep green "Forest" card (dark green gradient, soft mint ink). */
    Forest,
}

/** Text colour of a widget: its own ink, the wallpaper's colour, or an accent colour per widget kind. */
enum class WidgetTextColor { Default, Wallpaper, Colorful }

/** Built-in widgets, each available in a few [sizes] (the order of the gallery pages). */
enum class WidgetKind(val sizes: List<WidgetSize>) {
    Clock(listOf(WidgetSize.Small, WidgetSize.Medium)),
    /** The iOS Clock widget with big digits, a ring of ticks, a city code and the hour difference; second clock design next to [Clock]. */
    DigitalClock(listOf(WidgetSize.Small, WidgetSize.Medium)),
    BoldClock(listOf(WidgetSize.Small, WidgetSize.Medium, WidgetSize.Large)),
    Calendar(listOf(WidgetSize.Small, WidgetSize.Medium)),
    Weather(listOf(WidgetSize.Small, WidgetSize.Pill, WidgetSize.Strip, WidgetSize.Medium, WidgetSize.Tall, WidgetSize.TallLarge, WidgetSize.Large)),
    Photo(listOf(WidgetSize.Small, WidgetSize.Pill, WidgetSize.Strip, WidgetSize.Medium, WidgetSize.Tall, WidgetSize.TallLarge, WidgetSize.Large)),
    Battery(listOf(WidgetSize.Small, WidgetSize.Tall)),
    Suggestions(listOf(WidgetSize.Small, WidgetSize.Medium)),
    /** Now Playing: the song of the active media session with a play/pause button. */
    Music(listOf(WidgetSize.Small, WidgetSize.Medium)),
    /** iOS 27 style agenda: big weekday + day number and the next events as coloured pills (square or wide). */
    Agenda(listOf(WidgetSize.Small, WidgetSize.Medium, WidgetSize.Large)),
    /** A short quote that changes every day; tap it to write your own text (offline). */
    Quote(listOf(WidgetSize.Small, WidgetSize.Medium, WidgetSize.Large)),
    /** Live countdown to sunrise / sunset with the sun's path of today (offline, from the weather place). */
    SunProgress(listOf(WidgetSize.Small, WidgetSize.Medium, WidgetSize.Large)),
    /** Today's prayer times with a live countdown to the next one (offline, from the weather place). */
    Prayer(listOf(WidgetSize.Small, WidgetSize.Medium, WidgetSize.Large)),
    /** Reference widgets: days passed / until, age in years, year / month / day progress; set with the edit dialog. */
    Countdown(listOf(WidgetSize.Small, WidgetSize.Medium, WidgetSize.Tall, WidgetSize.TallLarge)),
    /** Battery rings of the phone and connected Bluetooth devices (phone, earbuds, case, Bluetooth). */
    DeviceBattery(listOf(WidgetSize.Medium, WidgetSize.Small, WidgetSize.Tall)),
    /** Big weekday + month + day number card. */
    DateBig(listOf(WidgetSize.Small, WidgetSize.Medium, WidgetSize.Tall)),
    /** Album cover of the current song with title and a play button (replaces the memory-photo card). */
    AlbumArt(listOf(WidgetSize.Small, WidgetSize.Medium, WidgetSize.Large, WidgetSize.Tall)),
    /** Three countdowns stacked in one card. */
    CountdownList(listOf(WidgetSize.Medium));

    /** Sizes of the design (kept per widget in the layout as [WidgetItem.variant]; there is one design left). */
    @Suppress("UNUSED_PARAMETER")
    fun sizesFor(variant: Int): List<WidgetSize> = sizes
}

/** Design number a placed widget uses. Hiosly 2 designs were removed; the field stays so old layouts still load. */
const val HIOSLY_1 = 1

/** Anything that lives on home pages and the Today page but never in the dock or folders. */
sealed interface PageWidget : HomeItem {
    val span: Span
}

/**
 * A built-in widget on a home screen page or on the Today page.
 *
 * @param photo version stamp of the image chosen for a [WidgetKind.Photo] widget
 *   (the file is named after [id]); null when none was chosen yet.
 */
data class WidgetItem(
    override val id: String,
    val kind: WidgetKind,
    val size: WidgetSize,
    val photo: Long? = null,
    val visualStyle: WidgetVisualStyle = WidgetVisualStyle.Dark,
    /** Always [HIOSLY_1] now; kept so layouts saved by older builds still load. */
    val variant: Int = HIOSLY_1,
    /** Own text of a [WidgetKind.Quote] widget; null = the daily quote. */
    val quoteText: String? = null,
    /** Author line of a [WidgetKind.Quote] widget with its own text. */
    val quoteAuthor: String? = null,
    val textColor: WidgetTextColor = WidgetTextColor.Default,
    /**
     * Free footprint set by dragging the widget's edge handles in edit mode; null = the preset [size]. [size] then holds
     * the preset whose shape is closest, so the widget still picks the right design for its content.
     */
    val customSpan: Span? = null,
) : PageWidget {
    override val span: Span get() = customSpan ?: size.span
}

/** The preset of [kind] whose footprint is closest to [span] (by shape first, then by area), for choosing a design. */
fun WidgetKind.nearestSize(span: Span): WidgetSize {
    val ratio = span.columns.toFloat() / span.rows
    val area = span.columns * span.rows
    return sizes.minByOrNull { size ->
        val r = size.span.columns.toFloat() / size.span.rows
        val a = size.span.columns * size.span.rows
        kotlin.math.abs(kotlin.math.ln(r / ratio)) * 2f + kotlin.math.abs(kotlin.math.ln(a.toFloat() / area)) * 0.6f
    } ?: sizes.first()
}

/**
 * A widget of another app, hosted through Android's AppWidget framework.
 *
 * @param appWidgetId id allocated by our AppWidgetHost and bound to [provider].
 * @param provider the widget's AppWidgetProvider component, flattened.
 */
data class AppWidgetItem(
    override val id: String,
    val appWidgetId: Int,
    val provider: String,
    override val span: Span,
) : PageWidget

/** Where a new widget goes: the Today page, or a home screen page. */
sealed interface WidgetTarget {
    data object Today : WidgetTarget
    data class Page(val page: Int) : WidgetTarget
}

/** Widgets shown on the Today page of a fresh install, like iOS27L (minus its ad). */
val DEFAULT_TODAY_WIDGETS: List<WidgetItem> = listOf(
    // The two iOS 27 designs sit where App Suggestions used to be; App Suggestions moved to the end.
    WidgetItem("widget-today-digital-clock", WidgetKind.DigitalClock, WidgetSize.Small),
    WidgetItem("widget-today-agenda", WidgetKind.Agenda, WidgetSize.Small),
    WidgetItem("widget-today-calendar", WidgetKind.Calendar, WidgetSize.Medium),
    WidgetItem("widget-today-clock", WidgetKind.Clock, WidgetSize.Small),
    WidgetItem("widget-today-battery", WidgetKind.Battery, WidgetSize.Small),
    WidgetItem("widget-today-suggestions", WidgetKind.Suggestions, WidgetSize.Medium),
)

/** Widgets at the top of the first home page of a fresh install: Spotify-style Now Playing and Batteries side by side, like the reference iPhone. */
val DEFAULT_HOME_WIDGETS: List<WidgetItem> = listOf(
    WidgetItem("widget-home-music", WidgetKind.Music, WidgetSize.Small),
    WidgetItem("widget-home-battery", WidgetKind.Battery, WidgetSize.Small),
)

/** Every widget anywhere in the layout, built-in or hosted, including stacks and the widgets inside them. */
fun LayoutData.allPageWidgets(): List<PageWidget> = (pages.flatten().filterIsInstance<PageWidget>() + today).withStackItems()

/** Ids of every hosted widget the layout uses, inside stacks too (anything else our host holds is an orphan). */
fun LayoutData.usedAppWidgetIds(): Set<Int> = allPageWidgets().filterIsInstance<AppWidgetItem>().mapTo(mutableSetOf()) { it.appWidgetId }

/** Every built-in widget anywhere in the layout. */
fun LayoutData.allWidgets(): List<WidgetItem> = allPageWidgets().filterIsInstance<WidgetItem>()

fun LayoutData.findWidget(id: String): PageWidget? = allPageWidgets().firstOrNull { it.id == id }

/** Removes hosted widgets whose app is gone ([isAlive] false), e.g. after an uninstall; a stack only loses that widget. */
fun LayoutData.withoutDeadAppWidgets(isAlive: (Int) -> Boolean, dockCapacity: Int = DEFAULT_DOCK_CAPACITY): LayoutData {
    val dead = allPageWidgets().filterIsInstance<AppWidgetItem>().filterNot { isAlive(it.appWidgetId) }
    return if (dead.isEmpty()) this else dead.fold(this) { layout, w -> layout.without(w.id) }.normalized(dockCapacity)
}

/**
 * Sizes offered for a hosted widget: its default size and the usual iOS-like sizes it
 * allows, within its min/max (in cells), smallest first.
 */
fun appWidgetSpans(default: Span, resizable: Boolean, min: Span, max: Span?, grid: GridSpec): List<Span> {
    val candidates = if (resizable) listOf(default, Span(4, 1), Span(2, 2), Span(4, 2), Span(4, 4)) else listOf(default)
    return candidates.distinct()
        .filter { it == default || (it.columns >= min.columns && it.rows >= min.rows && (max == null || (it.columns <= max.columns && it.rows <= max.rows))) }
        .filter(grid::fits)
        .sortedWith(compareBy({ it.columns * it.rows }, { it.columns }))
}

/** Adds a widget in the first free area of a home page (nothing moves), or at the top pushing the rest down when the page is full; at the end of Today. */
fun LayoutData.addWidget(widget: PageWidget, target: WidgetTarget, dockCapacity: Int = DEFAULT_DOCK_CAPACITY): LayoutData =
    when (target) {
        WidgetTarget.Today -> copy(today = today + widget)
        // A widget bigger than the grid can't be placed; it is not added rather than hidden.
        is WidgetTarget.Page -> if (!grid.fits(widget.span)) this else {
            val pageIndex = target.page.coerceIn(0, pages.size)
            // Free room first: the widget goes into an empty area and nothing else moves. Only a full page falls back to
            // taking the top and pushing the rest down.
            val free = firstFreeCell(pageIndex, widget.span)
            if (free != null) {
                moveToCell(widget, DropPosition.PageCell(pageIndex, free), dockCapacity)
            } else if (cells.isNotEmpty()) {
                moveToCell(widget, DropPosition.PageCell(pageIndex, 0), dockCapacity)
            } else {
                val pages = pages.toMutableList()
                val index = target.page.coerceIn(0, pages.size)
                if (index == pages.size) pages += listOf(widget) else pages[index] = listOf(widget) + pages[index]
                copy(pages = pages).normalized(dockCapacity)
            }
        }
    }

/**
 * Replaces the widget with the same id (new size or photo), re-flowing the pages. A widget
 * inside a stack is replaced there; one that no longer fits the stack's size is dropped.
 */
fun LayoutData.updateWidget(widget: PageWidget, dockCapacity: Int = DEFAULT_DOCK_CAPACITY): LayoutData {
    if (!grid.fits(widget.span)) return this
    stackHolding(widget.id)?.let { stack ->
        return updateStack(stack.id, dockCapacity) { s -> s.copy(items = s.items.map { if (it.id == widget.id) widget else it }) }
    }
    fun swap(item: HomeItem): HomeItem = if (item.id == widget.id) widget else item
    val next = copy(
        pages = pages.map { page -> page.map(::swap) },
        today = today.map { if (it.id == widget.id) widget else it },
    )
    val page = pages.indexOfFirst { items -> items.any { it.id == widget.id } }
    val cell = cells[widget.id]
    return if (page >= 0 && cell != null) {
        next.moveToCell(widget, DropPosition.PageCell(page, cell), dockCapacity)
    } else next.normalized(dockCapacity)
}

fun LayoutData.removeWidget(id: String, dockCapacity: Int = DEFAULT_DOCK_CAPACITY): LayoutData =
    without(id).normalized(dockCapacity)
