//
//  ElementFrameHarvester.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.capture

import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.naveengaur.designreviewkit.geometry.normalizedIn
import kotlin.math.roundToInt

/**
 * Collect the frames of visibly rendered elements, in unit coordinates,
 * so measurement mode can snap to and measure between real edges.
 *
 * Two tiers, deduplicated:
 * - Views that draw something themselves (text, images, controls, filled
 *   backgrounds, hairline dividers) — clear layout containers would produce
 *   lines that point at nothing.
 * - Compose semantics nodes carrying content or interaction — Compose
 *   renders through its own node tree, invisible to the View walk.
 */
internal object ElementFrameHarvester {

    /** Bound the hierarchy walk: plenty for any real screen, cheap to snap against. */
    private const val MAXIMUM_ELEMENT_COUNT = 600
    private const val MINIMUM_ELEMENT_SIDE_DP = 4f

    /**
     * Admit hairlines (dividers, separators) despite their sub-dp thickness —
     * they're edges designers measure to — as long as they're long enough to be real rules.
     */
    private const val MINIMUM_HAIRLINE_THICKNESS_DP = 0.3f
    private const val MINIMUM_HAIRLINE_LENGTH_DP = 12f
    private const val MAXIMUM_WALK_DEPTH = 50

    /** Harvest normalized element frames from [rootView]'s tree (Views and Compose). */
    fun harvest(rootView: View, density: Float): List<Rect> {
        val windowBounds = Rect(0f, 0f, rootView.width.toFloat(), rootView.height.toFloat())
        if (windowBounds.width <= 0f || windowBounds.height <= 0f) return emptyList()

        val frames = mutableListOf<Rect>()
        val seenFrameKeys = mutableSetOf<String>()

        val minimumSidePx = MINIMUM_ELEMENT_SIDE_DP * density
        val minimumHairlineThicknessPx = MINIMUM_HAIRLINE_THICKNESS_DP * density
        val minimumHairlineLengthPx = MINIMUM_HAIRLINE_LENGTH_DP * density

        fun appendIfMeaningful(frame: Rect) {
            if (frames.size >= MAXIMUM_ELEMENT_COUNT) return
            if (!frame.overlaps(windowBounds) || frame == windowBounds) return

            val isRegularElement = frame.width >= minimumSidePx && frame.height >= minimumSidePx
            val isHairline = minOf(frame.width, frame.height) >= minimumHairlineThicknessPx &&
                maxOf(frame.width, frame.height) >= minimumHairlineLengthPx
            if (!isRegularElement && !isHairline) return

            val key = "${frame.left.roundToInt()}|${frame.top.roundToInt()}|" +
                "${frame.width.roundToInt()}|${frame.height.roundToInt()}"
            if (!seenFrameKeys.add(key)) return
            frames.add(frame)
        }

        fun frameInWindow(view: View): Rect {
            val location = IntArray(2)
            view.getLocationInWindow(location)
            return Rect(
                location[0].toFloat(),
                location[1].toFloat(),
                location[0] + view.width.toFloat(),
                location[1] + view.height.toFloat(),
            )
        }

        fun rendersContent(view: View): Boolean {
            if (view is TextView || view is ImageView) return true
            if (view.isClickable || view.isFocusable) return true
            val background = view.background ?: return false
            return if (background is ColorDrawable) {
                background.color.ushr(24) > 12 // alpha > ~0.05
            } else {
                true // Gradient, shape, and image backgrounds draw by nature.
            }
        }

        fun harvestSemantics(composeRoot: View) {
            for (node in ComposeSemanticsAccess.semanticsNodes(composeRoot)) {
                if (frames.size >= MAXIMUM_ELEMENT_COUNT) return
                if (isMeaningfulSemanticsNode(node)) {
                    val bounds = node.boundsInWindow
                    appendIfMeaningful(Rect(bounds.left, bounds.top, bounds.right, bounds.bottom))
                }
            }
        }

        fun walk(view: View, depth: Int) {
            if (depth >= MAXIMUM_WALK_DEPTH || frames.size >= MAXIMUM_ELEMENT_COUNT) return
            if (view.visibility != View.VISIBLE || view.alpha <= 0.01f) return

            if (ComposeSemanticsAccess.isComposeRoot(view)) {
                harvestSemantics(view)
                // Keep walking: AndroidView interop hosts classic views as
                // children of the Compose root.
            } else if (view !== rootView && rendersContent(view)) {
                appendIfMeaningful(frameInWindow(view))
            }
            if (view is ViewGroup) {
                for (index in 0 until view.childCount) {
                    walk(view.getChildAt(index), depth + 1)
                }
            }
        }

        walk(rootView, depth = 0)

        return frames.map { it.normalizedIn(windowBounds) }
    }

    /**
     * Whether a semantics node marks something a designer would measure to:
     * content (text, images by description), interaction, or a leaf that
     * occupies real space — Compose attaches no semantics to plain decoration,
     * so leaves are the closest public signal for drawn boxes.
     */
    private fun isMeaningfulSemanticsNode(node: SemanticsNode): Boolean {
        val config = node.config
        val carriesContent = config.getOrNull(SemanticsProperties.Text) != null ||
            config.getOrNull(SemanticsProperties.EditableText) != null ||
            config.getOrNull(SemanticsProperties.ContentDescription) != null ||
            config.getOrNull(SemanticsProperties.Role) != null ||
            config.getOrNull(SemanticsProperties.ProgressBarRangeInfo) != null ||
            config.getOrNull(SemanticsActions.OnClick) != null
        return carriesContent || node.children.isEmpty()
    }
}
