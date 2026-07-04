//
//  CapturedScreen.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.model

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.naveengaur.designreviewkit.typography.CapturedTextElement
import java.time.Instant
import java.util.UUID

/**
 * One frozen screenshot of the host app plus the annotations drawn on it.
 *
 * Future inspection modes (e.g. accessibility) extend this with their own
 * captured element lists.
 */
@Suppress("ArrayInDataClass") // Screens are identified by [id]; imageData equality is irrelevant.
internal data class CapturedScreen(
    val id: UUID,

    /** JPEG-compressed capture; decode on demand to keep multi-screen sessions memory-bounded. */
    val imageData: ByteArray,

    /** Capture size in dp; pairs with normalized annotation rects for any target space. */
    val imageSizeDp: Size,

    /** Display density at capture time; converts stored px geometry back into dp. */
    val density: Float,

    val capturedAt: Instant,

    val annotations: List<Annotation>,

    /**
     * Frames of the window's views and Compose semantics nodes at capture time,
     * in unit coordinates. Measurement mode snaps to these edges.
     */
    val elementFrames: List<Rect>,

    /**
     * Text elements with their resolved typography at capture time, in unit
     * coordinates. Typography mode outlines and inspects these.
     */
    val textElements: List<CapturedTextElement>,

    /**
     * Whether Compose drew text this capture couldn't resolve fonts for —
     * the semantics-based extraction found nothing where content exists.
     */
    val fontExtractionUnavailable: Boolean,
)
