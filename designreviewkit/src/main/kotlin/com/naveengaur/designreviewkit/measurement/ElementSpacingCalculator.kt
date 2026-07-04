//
//  ElementSpacingCalculator.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.measurement

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

/**
 * One side's spacing readout: the span from the pressed element's edge to the
 * nearest thing in that direction, valued in capture dp.
 */
internal data class SpacingMeasurement(
    val start: Offset,
    val end: Offset,
    val dp: Float,
)

/**
 * The spacing readout for a long-pressed element: its outline and the measured
 * distances from each edge to the nearest neighbor or container edge.
 */
internal data class ElementSpacingReadout(
    val elementRect: Rect,
    val measurements: List<SpacingMeasurement>,
)

/**
 * Resolve a long-press into outward spacing over the captured element frames:
 * what a designer means by "how far is this from the things around it".
 */
internal object ElementSpacingCalculator {

    /** Spacing thinner than this is touching, not a gap worth labeling. */
    private const val MINIMUM_SPACING_DP = 2f

    /** A neighbor must face the element across at least this much to count. */
    private const val MINIMUM_FACING_OVERLAP = 8f

    /**
     * A container counts as the pressed element's own shell (a button capsule
     * around its label) only when every edge sits within this many dp.
     */
    private const val MAXIMUM_SNUG_SHELL_INSET_DP = 48f

    /**
     * Build the readout for the element under [location].
     *
     * @param location Press point in view coordinates.
     * @param elementRects Element frames in view coordinates.
     * @param bounds The full capture rect — the implicit outermost container, so
     *   elements with nothing beside them measure to the screen edge.
     * @param dpPerViewPx Conversion from view distance to capture dp.
     * @return The readout, or `null` when nothing measurable is under the press.
     */
    fun readout(
        location: Offset,
        elementRects: List<Rect>,
        bounds: Rect,
        dpPerViewPx: Float,
    ): ElementSpacingReadout? {
        val element = pressedElement(location, elementRects, dpPerViewPx) ?: return null

        val measurements = spacingMeasurements(element, elementRects, bounds, dpPerViewPx)
        if (measurements.isEmpty()) return null
        return ElementSpacingReadout(elementRect = element, measurements = measurements)
    }

    /**
     * The element the press means: the smallest rect under the finger, promoted
     * to its snug shell when one exists — pressing a button's text targets the
     * button capsule, while pressing a card's bare text stays on the text
     * (the card is a container, not the element's own shell).
     */
    private fun pressedElement(
        location: Offset,
        rects: List<Rect>,
        dpPerViewPx: Float,
    ): Rect? {
        val pressed = rects
            .filter { it.contains(location) }
            .sortedBy { it.width * it.height }
        val smallest = pressed.firstOrNull() ?: return null

        val maximumInset = MAXIMUM_SNUG_SHELL_INSET_DP / dpPerViewPx.coerceAtLeast(0.001f)
        val snugShells = pressed.filter { shell ->
            strictlyContains(shell, smallest) &&
                smallest.left - shell.left <= maximumInset &&
                shell.right - smallest.right <= maximumInset &&
                smallest.top - shell.top <= maximumInset &&
                shell.bottom - smallest.bottom <= maximumInset
        }
        // The outermost snug shell is the element's visual boundary.
        return snugShells.maxByOrNull { it.width * it.height } ?: smallest
    }

    /**
     * Whether [candidate] sits inside [container] and is meaningfully smaller —
     * near-identical frames are duplicates of the same element, not content.
     */
    private fun strictlyContains(container: Rect, candidate: Rect): Boolean {
        if (container == candidate) return false
        val isMeaningfullySmaller = container.width - candidate.width > 0.5f ||
            container.height - candidate.height > 0.5f
        val expanded = Rect(
            container.left - 0.25f,
            container.top - 0.25f,
            container.right + 0.25f,
            container.bottom + 0.25f,
        )
        return isMeaningfullySmaller &&
            expanded.left <= candidate.left && expanded.top <= candidate.top &&
            expanded.right >= candidate.right && expanded.bottom >= candidate.bottom
    }

    // MARK: - Outward Measurement

    /**
     * Measure each side's gap to the first edge in that direction: a facing
     * neighbor's near edge, or the containing element's inner edge when
     * nothing sits between.
     */
    private fun spacingMeasurements(
        element: Rect,
        rects: List<Rect>,
        bounds: Rect,
        dpPerViewPx: Float,
    ): List<SpacingMeasurement> {
        val containers = rects.filter { strictlyContains(it, element) }.toMutableList()
        if (strictlyContains(bounds, element)) {
            containers.add(bounds)
        }
        val measurements = mutableListOf<SpacingMeasurement>()

        fun appendIfMeaningful(distance: Float?, start: Offset, direction: Offset) {
            if (distance == null) return
            val dp = distance * dpPerViewPx
            if (dp < MINIMUM_SPACING_DP) return
            val end = Offset(start.x + direction.x * distance, start.y + direction.y * distance)
            measurements.add(SpacingMeasurement(start = start, end = end, dp = dp))
        }

        fun verticalOverlap(rect: Rect): Float =
            minOf(rect.bottom, element.bottom) - maxOf(rect.top, element.top)

        fun horizontalOverlap(rect: Rect): Float =
            minOf(rect.right, element.right) - maxOf(rect.left, element.left)

        val leading = (
            rects.mapNotNull { other ->
                if (other.right <= element.left + 0.5f && verticalOverlap(other) >= MINIMUM_FACING_OVERLAP) {
                    element.left - other.right
                } else {
                    null
                }
            } + containers.map { element.left - it.left }
            ).filter { it >= 0f }.minOrNull()
        appendIfMeaningful(
            distance = leading,
            start = Offset(element.left, element.center.y),
            direction = Offset(-1f, 0f),
        )

        val trailing = (
            rects.mapNotNull { other ->
                if (other.left >= element.right - 0.5f && verticalOverlap(other) >= MINIMUM_FACING_OVERLAP) {
                    other.left - element.right
                } else {
                    null
                }
            } + containers.map { it.right - element.right }
            ).filter { it >= 0f }.minOrNull()
        appendIfMeaningful(
            distance = trailing,
            start = Offset(element.right, element.center.y),
            direction = Offset(1f, 0f),
        )

        val top = (
            rects.mapNotNull { other ->
                if (other.bottom <= element.top + 0.5f && horizontalOverlap(other) >= MINIMUM_FACING_OVERLAP) {
                    element.top - other.bottom
                } else {
                    null
                }
            } + containers.map { element.top - it.top }
            ).filter { it >= 0f }.minOrNull()
        appendIfMeaningful(
            distance = top,
            start = Offset(element.center.x, element.top),
            direction = Offset(0f, -1f),
        )

        val bottom = (
            rects.mapNotNull { other ->
                if (other.top >= element.bottom - 0.5f && horizontalOverlap(other) >= MINIMUM_FACING_OVERLAP) {
                    other.top - element.bottom
                } else {
                    null
                }
            } + containers.map { it.bottom - element.bottom }
            ).filter { it >= 0f }.minOrNull()
        appendIfMeaningful(
            distance = bottom,
            start = Offset(element.center.x, element.bottom),
            direction = Offset(0f, 1f),
        )

        return measurements
    }
}
