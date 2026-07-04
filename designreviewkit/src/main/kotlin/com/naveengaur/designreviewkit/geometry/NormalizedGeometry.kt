//
//  NormalizedGeometry.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.geometry

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size

/*
 * Shared conversions between normalized (0…1) annotation space and concrete
 * coordinate spaces. The canvas, review thumbnails, and PDF all use these,
 * keeping one definition of how annotation geometry maps onto a frame.
 */

/** Convert a rect in [frame]'s coordinate space into unit coordinates relative to [frame]. */
internal fun Rect.normalizedIn(frame: Rect): Rect {
    if (frame.width <= 0f || frame.height <= 0f) return Rect.Zero
    return Rect(
        left = (left - frame.left) / frame.width,
        top = (top - frame.top) / frame.height,
        right = (left - frame.left + width) / frame.width,
        bottom = (top - frame.top + height) / frame.height,
    )
}

/** Convert a unit-coordinate rect into [frame]'s coordinate space. */
internal fun Rect.denormalizedIn(frame: Rect): Rect = Rect(
    left = frame.left + left * frame.width,
    top = frame.top + top * frame.height,
    right = frame.left + left * frame.width + width * frame.width,
    bottom = frame.top + top * frame.height + height * frame.height,
)

/** Center [size] within [container] at the largest scale that fits. */
internal fun aspectFitRect(size: Size, container: Rect): Rect {
    if (size.width <= 0f || size.height <= 0f || container.width <= 0f || container.height <= 0f) {
        return container
    }
    val scale = minOf(container.width / size.width, container.height / size.height)
    val fittedWidth = size.width * scale
    val fittedHeight = size.height * scale
    val left = container.left + (container.width - fittedWidth) / 2f
    val top = container.top + (container.height - fittedHeight) / 2f
    return Rect(left, top, left + fittedWidth, top + fittedHeight)
}

/**
 * Clamp the point inside [rect] — keeps badges and drag locations within
 * the rendered capture on both the canvas and the PDF.
 */
internal fun Offset.clampedTo(rect: Rect): Offset = Offset(
    x = x.coerceIn(rect.left, rect.right),
    y = y.coerceIn(rect.top, rect.bottom),
)
