//
//  RenderModels.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.presentation

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import com.naveengaur.designreviewkit.model.Severity
import com.naveengaur.designreviewkit.typography.CapturedTextElement
import com.naveengaur.designreviewkit.typography.DesignTokenResolver
import java.io.File
import java.util.UUID

/*
 * Render models: everything the inspector views need to draw, derived from the
 * session by [AnnotatingStateBuilder]. Views read these and dispatch events —
 * they never touch the session directly.
 */

/** The inspector's single view state. */
internal sealed interface InspectorViewState {
    data class Annotating(val state: AnnotatingState) : InspectorViewState
}

/** Everything the annotation canvas and its chrome need to render. */
internal data class AnnotatingState(
    /** Active screen identity; keys per-screen view state such as measurements. */
    val screenId: UUID?,
    /** `null` when the stored capture fails to decode; the canvas shows a placeholder. */
    val image: ImageBitmap?,
    val imageSizeDp: Size,
    val annotations: List<AnnotationDisplayItem>,
    /** Rubber-band rect while the designer is still dragging, in normalized coordinates. */
    val draftRect: Rect?,
    /** Committed rect awaiting its comment, recolored live as the sheet's severity changes. */
    val pendingRect: PendingRectDisplay?,
    val thumbnails: List<ThumbnailItem>,
    /** Element frames in unit coordinates, for measurement-mode edge snapping. */
    val elementFrames: List<Rect>,
    /** Text elements with resolved typography, for typography-mode inspection. */
    val textElements: List<CapturedTextElement>,
    /** Whether typography mode should explain missing Compose fonts with a banner. */
    val fontExtractionUnavailable: Boolean,
    /** Host mapping from readings to design-token names; `null` shows raw readings. */
    val tokenResolver: DesignTokenResolver?,
)

internal data class AnnotationDisplayItem(
    val id: UUID,
    val normalizedRect: Rect,
    val severity: Severity,
    val number: Int,
    val isSelected: Boolean,
)

/** Rect awaiting its comment, rendered beneath the comment sheet. */
internal data class PendingRectDisplay(
    val normalizedRect: Rect,
    val severity: Severity,
)

internal data class ThumbnailItem(
    val id: UUID,
    /** `null` when the stored capture fails to decode; the strip shows a placeholder. */
    val image: ImageBitmap?,
    val isActive: Boolean,
)

/** Comment sheet contents for a new or existing annotation. */
internal data class CommentDraft(
    val id: UUID,
    val title: String,
    val target: Target,
    val text: String,
    val severity: Severity,
) {
    sealed interface Target {
        data class NewAnnotation(val normalizedRect: Rect) : Target
        data class ExistingAnnotation(val id: UUID) : Target
    }
}

/** Generated PDF ready for preview and sharing. */
internal data class ExportedReport(val file: File)
