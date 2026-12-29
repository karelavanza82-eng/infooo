package com.hoisly.launcher.data

/** Resizes one home page app; neighbours are reflowed the same way as for widgets. */
fun LayoutData.resizeApp(key: String, span: Span, dockCapacity: Int = DEFAULT_DOCK_CAPACITY): LayoutData {
    if (!grid.fits(span)) return this
    val page = pages.indexOfFirst { items -> items.any { it.id == key } }
    if (page < 0) return this
    val item = AppItem(key, span)
    val next = copy(pages = pages.map { p -> p.map { if (it.id == key) item else it } })
    val cell = cells[key]
    return if (cell != null) next.moveToCell(item, DropPosition.PageCell(page, cell), dockCapacity)
    else next.normalized(dockCapacity)
}
