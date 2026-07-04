//
//  ResizeHandle.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.presentation.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

/** Resize handles around a selected rectangle: four corners plus four edge midpoints. */
internal enum class ResizeHandle {
    TOP_LEFT, TOP, TOP_RIGHT,
    LEFT, RIGHT,
    BOTTOM_LEFT, BOTTOM, BOTTOM_RIGHT;

    private val movesLeftEdge: Boolean
        get() = this == TOP_LEFT || this == LEFT || this == BOTTOM_LEFT

    private val movesRightEdge: Boolean
        get() = this == TOP_RIGHT || this == RIGHT || this == BOTTOM_RIGHT

    private val movesTopEdge: Boolean
        get() = this == TOP_LEFT || this == TOP || this == TOP_RIGHT

    private val movesBottomEdge: Boolean
        get() = this == BOTTOM_LEFT || this == BOTTOM || this == BOTTOM_RIGHT

    /** Locate this handle on a rectangle's outline. */
    fun point(rect: Rect): Offset = when (this) {
        TOP_LEFT -> Offset(rect.left, rect.top)
        TOP -> Offset(rect.center.x, rect.top)
        TOP_RIGHT -> Offset(rect.right, rect.top)
        LEFT -> Offset(rect.left, rect.center.y)
        RIGHT -> Offset(rect.right, rect.center.y)
        BOTTOM_LEFT -> Offset(rect.left, rect.bottom)
        BOTTOM -> Offset(rect.center.x, rect.bottom)
        BOTTOM_RIGHT -> Offset(rect.right, rect.bottom)
    }

    /**
     * Resize [rect] by a drag [translation] on this handle, keeping each side at
     * least [minimumSide] and every edge inside [bounds].
     */
    fun resizing(rect: Rect, translation: Offset, minimumSide: Float, bounds: Rect): Rect {
        var left = rect.left
        var right = rect.right
        var top = rect.top
        var bottom = rect.bottom

        if (movesLeftEdge) {
            left = minOf(right - minimumSide, maxOf(bounds.left, left + translation.x))
        }
        if (movesRightEdge) {
            right = maxOf(left + minimumSide, minOf(bounds.right, right + translation.x))
        }
        if (movesTopEdge) {
            top = minOf(bottom - minimumSide, maxOf(bounds.top, top + translation.y))
        }
        if (movesBottomEdge) {
            bottom = maxOf(top + minimumSide, minOf(bounds.bottom, bottom + translation.y))
        }

        return Rect(left, top, right, bottom)
    }
}

/** Build a rect spanning two diagonal corners, whatever direction the drag went. */
internal fun rectFromCorners(corner: Offset, opposite: Offset): Rect = Rect(
    left = minOf(corner.x, opposite.x),
    top = minOf(corner.y, opposite.y),
    right = maxOf(corner.x, opposite.x),
    bottom = maxOf(corner.y, opposite.y),
)

/** Translate the rect, clamped so it stays entirely inside [bounds]. */
internal fun Rect.movedWithin(translation: Offset, bounds: Rect): Rect {
    val left = (left + translation.x).coerceIn(bounds.left, bounds.right - width)
    val top = (top + translation.y).coerceIn(bounds.top, bounds.bottom - height)
    return Rect(left, top, left + width, top + height)
}
