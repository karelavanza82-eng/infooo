package com.hoisly.launcher.ui.home

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced

/**
 * Window bounds of a node, read ON DEMAND (tap, drag start, unlock frame) instead of being pushed into state.
 *
 * `onGloballyPositioned { state = it.boundsInWindow() }` fires every frame while a page scrolls, for every icon and
 * widget on three pages, and each call writes a snapshot state. That made horizontal scrolling heavy and choppy.
 * [onPlaced] only fires when the node itself is placed differently inside its parent (not when an ancestor
 * scrolls), and the coordinates it hands over are live, so reading them later is always current.
 */
class WindowBounds {
    private var coords: LayoutCoordinates? = null

    fun attach(c: LayoutCoordinates) { coords = c }

    val rect: Rect
        get() = coords?.takeIf { it.isAttached }?.boundsInWindow() ?: Rect.Zero

    val origin: Offset get() = rect.topLeft
}

fun Modifier.trackWindowBounds(holder: WindowBounds): Modifier = onPlaced { holder.attach(it) }
