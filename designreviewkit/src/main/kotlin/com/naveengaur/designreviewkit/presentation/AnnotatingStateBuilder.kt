//
//  AnnotatingStateBuilder.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.presentation

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.naveengaur.designreviewkit.model.ReviewSession
import com.naveengaur.designreviewkit.typography.DesignTokenResolver
import java.util.UUID

/**
 * Derive the inspector's render models from a session — pure presentation
 * mapping with no business rules and no mutation beyond the shared image cache.
 */
internal object AnnotatingStateBuilder {

    /** Build the canvas render model for the active screen. */
    fun makeState(
        session: ReviewSession,
        activeScreenId: UUID?,
        selectedAnnotationId: UUID?,
        draftRect: Rect?,
        commentDraft: CommentDraft?,
        imageCache: ScreenImageCache,
        tokenResolver: DesignTokenResolver?,
    ): AnnotatingState {
        val screen = session.screens.firstOrNull { it.id == activeScreenId } ?: session.screens.lastOrNull()

        val pendingRect = (commentDraft?.target as? CommentDraft.Target.NewAnnotation)?.let { target ->
            PendingRectDisplay(normalizedRect = target.normalizedRect, severity = commentDraft.severity)
        }

        // Number every annotation in one pass; per-annotation lookups would be O(n²).
        val activeScreenIssues = session.numberedIssues.filter { it.screenId == screen?.id }

        return AnnotatingState(
            screenId = screen?.id,
            image = screen?.let { imageCache.image(it) },
            imageSizeDp = screen?.imageSizeDp ?: Size.Zero,
            annotations = activeScreenIssues.map { issue ->
                AnnotationDisplayItem(
                    id = issue.annotation.id,
                    normalizedRect = issue.annotation.normalizedRect,
                    severity = issue.annotation.severity,
                    number = issue.number,
                    isSelected = issue.annotation.id == selectedAnnotationId,
                )
            },
            draftRect = draftRect,
            pendingRect = pendingRect,
            thumbnails = if (session.screens.size > 1) {
                session.screens.map { thumbnailScreen ->
                    ThumbnailItem(
                        id = thumbnailScreen.id,
                        image = imageCache.image(thumbnailScreen),
                        isActive = thumbnailScreen.id == screen?.id,
                    )
                }
            } else {
                emptyList()
            },
            elementFrames = screen?.elementFrames ?: emptyList(),
            textElements = screen?.textElements ?: emptyList(),
            fontExtractionUnavailable = screen?.fontExtractionUnavailable ?: false,
            tokenResolver = tokenResolver,
        )
    }
}
