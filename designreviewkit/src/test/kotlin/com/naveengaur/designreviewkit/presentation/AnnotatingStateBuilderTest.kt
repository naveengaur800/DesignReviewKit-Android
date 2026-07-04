//
//  AnnotatingStateBuilderTest.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.presentation

import androidx.compose.ui.geometry.Rect
import com.naveengaur.designreviewkit.makeAnnotation
import com.naveengaur.designreviewkit.makeScreen
import com.naveengaur.designreviewkit.makeSession
import com.naveengaur.designreviewkit.model.ReviewSession
import com.naveengaur.designreviewkit.model.Severity
import java.time.Instant
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnnotatingStateBuilderTest {

    private fun makeState(
        session: ReviewSession,
        activeScreenId: UUID? = null,
        selectedAnnotationId: UUID? = null,
        draftRect: Rect? = null,
        commentDraft: CommentDraft? = null,
    ) = AnnotatingStateBuilder.makeState(
        session = session,
        activeScreenId = activeScreenId,
        selectedAnnotationId = selectedAnnotationId,
        draftRect = draftRect,
        commentDraft = commentDraft,
        imageCache = ScreenImageCache { null },
        tokenResolver = null,
    )

    @Test
    fun `unknown active screen falls back to the last screen`() {
        val screens = listOf(makeScreen(), makeScreen())
        val state = makeState(makeSession(screens), activeScreenId = UUID.randomUUID())

        assertEquals(screens.last().id, state.screenId)
    }

    @Test
    fun `annotations filter to the active screen but keep session-wide numbers`() {
        val first = makeAnnotation(createdAt = Instant.ofEpochMilli(100))
        val second = makeAnnotation(createdAt = Instant.ofEpochMilli(200))
        val screenA = makeScreen(annotations = listOf(first))
        val screenB = makeScreen(annotations = listOf(second))
        val state = makeState(makeSession(listOf(screenA, screenB)), activeScreenId = screenB.id)

        assertEquals(1, state.annotations.size)
        assertEquals(2, state.annotations[0].number) // Session-wide number, not per-screen.
    }

    @Test
    fun `selection marks only the selected annotation`() {
        val target = makeAnnotation()
        val other = makeAnnotation()
        val screen = makeScreen(annotations = listOf(target, other))
        val state = makeState(
            makeSession(listOf(screen)),
            activeScreenId = screen.id,
            selectedAnnotationId = target.id,
        )

        assertEquals(listOf(true, false), state.annotations.sortedBy { it.id != target.id }.map { it.isSelected })
    }

    @Test
    fun `pending rect derives only from a new-annotation draft`() {
        val screen = makeScreen()
        val session = makeSession(listOf(screen))
        val rect = Rect(0.2f, 0.2f, 0.6f, 0.6f)

        val newDraft = CommentDraft(
            id = UUID.randomUUID(),
            title = "Issue #1",
            target = CommentDraft.Target.NewAnnotation(rect),
            text = "",
            severity = Severity.HIGH,
        )
        val stateWithNew = makeState(session, activeScreenId = screen.id, commentDraft = newDraft)
        assertEquals(rect, stateWithNew.pendingRect?.normalizedRect)
        assertEquals(Severity.HIGH, stateWithNew.pendingRect?.severity)

        val editDraft = newDraft.copy(target = CommentDraft.Target.ExistingAnnotation(UUID.randomUUID()))
        val stateWithEdit = makeState(session, activeScreenId = screen.id, commentDraft = editDraft)
        assertNull(stateWithEdit.pendingRect)
    }

    @Test
    fun `thumbnails appear only with more than one screen`() {
        val single = makeState(makeSession(listOf(makeScreen())))
        assertTrue(single.thumbnails.isEmpty())

        val screens = listOf(makeScreen(), makeScreen())
        val multiple = makeState(makeSession(screens), activeScreenId = screens[0].id)
        assertEquals(2, multiple.thumbnails.size)
        assertEquals(listOf(true, false), multiple.thumbnails.map { it.isActive })
    }
}
