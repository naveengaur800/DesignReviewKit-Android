//
//  InspectorEvent.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.presentation

import androidx.compose.ui.geometry.Rect
import com.naveengaur.designreviewkit.model.Severity
import java.util.UUID

/**
 * Transient canvas overlay tools, mutually exclusive with each other and
 * with annotating. Their readouts never enter the session or the report.
 */
internal enum class InspectorTool {
    MEASURE,
    TYPOGRAPHY,
}

/** Everything the inspector views can ask of the view model — the single event sink. */
internal sealed interface InspectorEvent {

    sealed interface Canvas : InspectorEvent {
        data class DrawingUpdated(val normalizedRect: Rect) : Canvas
        data object DrawingEnded : Canvas
        data class AnnotationTapped(val id: UUID) : Canvas
        data object EmptyAreaTapped : Canvas
        data class SelectedAnnotationFrameChanged(val normalizedRect: Rect) : Canvas
        data object EditCommentTapped : Canvas
        data object DeleteSelectedTapped : Canvas
    }

    sealed interface Toolbar : InspectorEvent {
        data object CloseTapped : Toolbar
        data object ExportTapped : Toolbar
        data class ToolToggled(val tool: InspectorTool) : Toolbar
        data object EndSessionConfirmed : Toolbar
        data class ThumbnailTapped(val screenId: UUID) : Toolbar
    }

    sealed interface CommentSheet : InspectorEvent {
        data class SeverityChanged(val severity: Severity) : CommentSheet
        data class SaveTapped(val text: String, val severity: Severity) : CommentSheet
        data object Dismissed : CommentSheet
    }

    sealed interface Export : InspectorEvent {
        data object PreviewDismissed : Export
        data object ErrorDismissed : Export
    }
}
