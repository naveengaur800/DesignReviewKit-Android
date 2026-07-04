//
//  ReviewSession.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.model

import java.time.Instant
import java.util.UUID

/** One feedback session: every screen the designer captured and annotated, plus report metadata. */
internal data class ReviewSession(
    val startedAt: Instant,
    val appMetadata: AppMetadata,
    val deviceMetadata: DeviceMetadata,
    val screens: List<CapturedScreen>,
) {

    /** An annotation paired with its session-wide issue number and owning screen. */
    data class NumberedIssue(
        val number: Int,
        val screenId: UUID,
        val screenIndex: Int,
        val annotation: Annotation,
    )

    /**
     * Order every annotation across all screens by creation time and number them 1…n.
     * Numbers are always derived, never stored — deleting an annotation renumbers automatically.
     */
    val numberedIssues: List<NumberedIssue>
        get() = screens
            .flatMapIndexed { index, screen ->
                screen.annotations.map { Triple(index, screen.id, it) }
            }
            .sortedBy { (_, _, annotation) -> annotation.createdAt }
            .mapIndexed { offset, (screenIndex, screenId, annotation) ->
                NumberedIssue(
                    number = offset + 1,
                    screenId = screenId,
                    screenIndex = screenIndex,
                    annotation = annotation,
                )
            }

    val issueCount: Int
        get() = screens.sumOf { it.annotations.size }

    /** @return The session-wide issue number for an annotation, or `null` if it no longer exists. */
    fun issueNumber(annotationId: UUID): Int? =
        numberedIssues.firstOrNull { it.annotation.id == annotationId }?.number

    fun count(severity: Severity): Int =
        screens.sumOf { screen -> screen.annotations.count { it.severity == severity } }

    // MARK: - Lookups

    /** @return The annotation with [id], or `null` if it no longer exists. */
    fun annotation(id: UUID): Annotation? =
        screens.asSequence()
            .mapNotNull { screen -> screen.annotations.firstOrNull { it.id == id } }
            .firstOrNull()

    /** @return The screen an annotation lives on, or `null` if it no longer exists. */
    fun screenContainingAnnotation(id: UUID): CapturedScreen? =
        screens.firstOrNull { screen -> screen.annotations.any { it.id == id } }

    fun screen(id: UUID): CapturedScreen? = screens.firstOrNull { it.id == id }

    // MARK: - Mutations (value semantics: each returns the updated session)

    /** Append a freshly captured screen. */
    fun appendingScreen(screen: CapturedScreen): ReviewSession =
        copy(screens = screens + screen)

    /** Add an annotation to a screen. */
    fun addingAnnotation(annotation: Annotation, toScreenId: UUID): ReviewSession =
        copy(screens = screens.map { screen ->
            if (screen.id == toScreenId) screen.copy(annotations = screen.annotations + annotation) else screen
        })

    /** Transform an annotation wherever it lives. */
    fun updatingAnnotation(id: UUID, transform: (Annotation) -> Annotation): ReviewSession =
        copy(screens = screens.map { screen ->
            screen.copy(annotations = screen.annotations.map { if (it.id == id) transform(it) else it })
        })

    /**
     * Remove an annotation wherever it lives. Issue numbers renumber automatically
     * because they're always derived from creation order.
     */
    fun removingAnnotation(id: UUID): ReviewSession =
        copy(screens = screens.map { screen ->
            screen.copy(annotations = screen.annotations.filterNot { it.id == id })
        })

    /**
     * Remove annotation-less screens so accidental captures don't linger.
     *
     * @return The updated session and the IDs of the removed screens, for cache eviction.
     */
    fun removingEmptyScreens(): Pair<ReviewSession, List<UUID>> {
        val emptyScreenIds = screens.filter { it.annotations.isEmpty() }.map { it.id }
        return copy(screens = screens.filter { it.annotations.isNotEmpty() }) to emptyScreenIds
    }
}
