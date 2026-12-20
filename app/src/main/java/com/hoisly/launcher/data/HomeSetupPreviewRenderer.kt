package com.hoisly.launcher.data

import android.content.Context
import android.app.WallpaperManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import kotlin.math.min

/** Creates a real, locally stored thumbnail of the selected Home Screen layout. */
object HomeSetupPreviewRenderer {
    fun render(context: Context, layout: LayoutData, apps: List<AppInfo>): Bitmap {
        val width = 720
        val height = 1440
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { typeface = com.hoisly.launcher.ui.theme.HoislyTypefaces.sfUi() }
        drawWallpaper(context, canvas, paint, width, height)

        val byKey = apps.associateBy { it.key }
        val columns = layout.grid.columns.coerceIn(1, 16)
        val rows = layout.grid.rows.coerceIn(1, 16)
        val previewGrid = GridSpec(columns, rows)
        val side = 48f
        val gap = 22f
        val cellW = (width - side * 2 - gap * (columns - 1)) / columns
        val dockTop = height - 220f
        val gridTop = 190f
        val gridBottom = dockTop - 80f
        val cellH = (gridBottom - gridTop - gap * (rows - 1)) / rows

        // Widgets from the first home page retain their size and position as visible cards.
        val firstPage = layout.pages.firstOrNull().orEmpty()
        val packedCells = packCells(
            firstPage.map { item -> (item as? PageWidget)?.span ?: Span.One },
            previewGrid,
            firstPage.map { layout.cells[it.id] },
        )
        firstPage.forEachIndexed { index, item ->
            val cell = packedCells[index] ?: return@forEachIndexed
            val col = (cell % columns).coerceIn(0, columns - 1)
            val row = (cell / columns).coerceIn(0, rows - 1)
            val left = side + col * (cellW + gap)
            val top = gridTop + row * (cellH + gap)
            when (item) {
                is AppItem -> byKey[item.appKey]?.let { app ->
                    drawApp(canvas, paint, app.info.getIcon(0), app.label, left, top, cellW, cellH)
                }
                is FolderItem -> drawFolder(canvas, paint, item, byKey, left, top, cellW, cellH)
                is PageWidget -> {
                    val span = item.span
                    val w = cellW * span.columns + gap * (span.columns - 1)
                    val h = cellH * span.rows + gap * (span.rows - 1)
                    paint.color = 0xCC202126.toInt()
                    canvas.drawRoundRect(RectF(left, top, left + w, top + h), 28f, 28f, paint)
                    paint.color = Color.WHITE
                    paint.textSize = 25f
                    canvas.drawText(widgetTitle(item), left + 24f, top + 48f, paint)
                    paint.color = 0xFFB8B8C0.toInt()
                    paint.textSize = 18f
                    canvas.drawText("HOISLY WIDGET", left + 24f, top + 82f, paint)
                }
            }
        }

        // Home page dots.
        paint.color = 0xCCFFFFFF.toInt()
        val pageCount = layout.pages.size.coerceAtMost(9)
        val dotsWidth = pageCount * 18f
        repeat(pageCount) { i ->
            paint.alpha = if (i == 0) 255 else 110
            canvas.drawCircle(width / 2f - dotsWidth / 2f + i * 18f, dockTop - 28f, 4.5f, paint)
        }
        paint.alpha = 255

        // Translucent dock and its actual app/folder icons.
        paint.color = 0xAA34343A.toInt()
        canvas.drawRoundRect(RectF(34f, dockTop, width - 34f, height - 34f), 54f, 54f, paint)
        val dockCount = layout.dock.size.coerceAtMost(6)
        if (dockCount > 0) {
            val slot = (width - 100f) / dockCount
            layout.dock.take(dockCount).forEachIndexed { index, item ->
                val x = 50f + index * slot + (slot - 104f) / 2f
                when (item) {
                    is AppItem -> byKey[item.appKey]?.let { drawDockIcon(canvas, paint, it.info.getIcon(0), x, dockTop + 28f) }
                    is FolderItem -> {
                        val app = item.apps.firstNotNullOfOrNull(byKey::get)
                        if (app != null) drawDockIcon(canvas, paint, app.info.getIcon(0), x, dockTop + 28f)
                    }
                    is PageWidget -> Unit
                }
            }
        }
        return bitmap
    }

    private fun drawWallpaper(context: Context, canvas: Canvas, paint: Paint, w: Int, h: Int) {
        val wallpaper = runCatching { WallpaperManager.getInstance(context).drawable }.getOrNull()
        if (wallpaper != null) {
            wallpaper.setBounds(0, 0, w, h)
            wallpaper.draw(canvas)
            paint.color = 0x55000000
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        } else {
            paint.color = 0xFF101014.toInt()
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        }
    }

    private fun drawApp(canvas: Canvas, paint: Paint, icon: Drawable, label: String, x: Float, y: Float, cw: Float, ch: Float) {
        val size = min(104f, cw * 0.72f)
        val left = x + (cw - size) / 2f
        val top = y + 10f
        drawIcon(canvas, paint, icon, left, top, size)
        paint.color = Color.WHITE
        paint.textSize = 22f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(label.take(14), x + cw / 2f, top + size + 34f, paint)
        paint.textAlign = Paint.Align.LEFT
    }

    private fun drawFolder(canvas: Canvas, paint: Paint, folder: FolderItem, apps: Map<String, AppInfo>, x: Float, y: Float, cw: Float, ch: Float) {
        val size = min(104f, cw * 0.72f)
        val left = x + (cw - size) / 2f
        val top = y + 10f
        paint.color = 0xAAFFFFFF.toInt()
        canvas.drawRoundRect(RectF(left, top, left + size, top + size), 24f, 24f, paint)
        val mini = size * 0.34f
        folder.apps.take(4).forEachIndexed { index, key ->
            apps[key]?.let { app -> drawIcon(canvas, paint, app.info.getIcon(0), left + 8f + (index % 2) * (mini + 8f), top + 8f + (index / 2) * (mini + 8f), mini) }
        }
        paint.color = Color.WHITE
        paint.textSize = 22f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(folder.name.take(14), x + cw / 2f, top + size + 34f, paint)
        paint.textAlign = Paint.Align.LEFT
    }

    private fun drawDockIcon(canvas: Canvas, paint: Paint, icon: Drawable, x: Float, y: Float) = drawIcon(canvas, paint, icon, x, y, 104f)

    private fun drawIcon(canvas: Canvas, paint: Paint, drawable: Drawable, x: Float, y: Float, size: Float) {
        val bounds = Rect(x.toInt(), y.toInt(), (x + size).toInt(), (y + size).toInt())
        drawable.setBounds(bounds)
        drawable.draw(canvas)
    }

    private fun widgetTitle(widget: PageWidget): String = when (widget) {
        is WidgetItem -> widget.kind.name.replace('_', ' ')
        is AppWidgetItem -> "App widget"
        is WidgetStack -> "Smart Stack"
    }
}
