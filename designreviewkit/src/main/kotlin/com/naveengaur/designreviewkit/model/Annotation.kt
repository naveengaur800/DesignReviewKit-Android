//
//  Annotation.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.model

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.naveengaur.designreviewkit.geometry.denormalizedIn
import java.time.Instant
import java.util.UUID

/** User-drawn rectangle with its commentary. */
internal data class Annotation(
    val id: UUID,

    /**
     * Rect in unit coordinates (0…1) relative to the captured screenshot.
     * One normalized source of truth drives the canvas, review thumbnails, and PDF.
     */
    val normalizedRect: Rect,

    val severity: Severity,

    /** Commentary text. Non-empty by construction — an annotation only exists once its comment is saved. */
    val comment: String,

    /** Creation time; orders annotations into session-wide issue numbers. */
    val createdAt: Instant,
) {

    /** Convert the normalized rect into a concrete coordinate space (image px, view px, or PDF points). */
    fun rectIn(size: Size): Rect =
        normalizedRect.denormalizedIn(Rect(0f, 0f, size.width, size.height))
}
