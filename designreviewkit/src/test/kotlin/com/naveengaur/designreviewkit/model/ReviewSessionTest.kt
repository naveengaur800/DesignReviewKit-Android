//
//  ReviewSessionTest.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.model

import com.naveengaur.designreviewkit.makeAnnotation
import com.naveengaur.designreviewkit.makeScreen
import com.naveengaur.designreviewkit.makeSession
import java.time.Instant
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReviewSessionTest {

    @Test
    fun `issues number across screens by creation time, not screen order`() {
        val first = makeAnnotation(createdAt = Instant.ofEpochMilli(100))
        val second = makeAnnotation(createdAt = Instant.ofEpochMilli(200))
        val third = makeAnnotation(createdAt = Instant.ofEpochMilli(300))
        // Screen order deliberately disagrees with creation order.
        val session = makeSession(
            screens = listOf(
                makeScreen(annotations = listOf(second)),
                makeScreen(annotations = listOf(first, third)),
            ),
        )

        val numbered = session.numberedIssues

        assertEquals(listOf(first.id, second.id, third.id), numbered.map { it.annotation.id })
        assertEquals(listOf(1, 2, 3), numbered.map { it.number })
        assertEquals(listOf(1, 0, 1), numbered.map { it.screenIndex })
    }

    @Test
    fun `deleting an annotation renumbers the rest`() {
        val first = makeAnnotation(createdAt = Instant.ofEpochMilli(100))
        val second = makeAnnotation(createdAt = Instant.ofEpochMilli(200))
        val third = makeAnnotation(createdAt = Instant.ofEpochMilli(300))
        val session = makeSession(screens = listOf(makeScreen(annotations = listOf(first, second, third))))

        val updated = session.removingAnnotation(second.id)

        assertEquals(listOf(1, 2), updated.numberedIssues.map { it.number })
        assertEquals(listOf(first.id, third.id), updated.numberedIssues.map { it.annotation.id })
        assertEquals(2, updated.issueNumber(third.id))
        assertNull(updated.issueNumber(second.id))
    }

    @Test
    fun `severity counts span all screens`() {
        val session = makeSession(
            screens = listOf(
                makeScreen(annotations = listOf(makeAnnotation(severity = Severity.HIGH))),
                makeScreen(
                    annotations = listOf(
                        makeAnnotation(severity = Severity.HIGH),
                        makeAnnotation(severity = Severity.LOW),
                    ),
                ),
            ),
        )

        assertEquals(2, session.count(Severity.HIGH))
        assertEquals(1, session.count(Severity.LOW))
        assertEquals(0, session.count(Severity.MEDIUM))
        assertEquals(3, session.issueCount)
    }

    @Test
    fun `updating an annotation transforms it in place`() {
        val annotation = makeAnnotation(comment = "Before")
        val session = makeSession(screens = listOf(makeScreen(annotations = listOf(annotation))))

        val updated = session.updatingAnnotation(annotation.id) { it.copy(comment = "After") }

        assertEquals("After", updated.annotation(annotation.id)?.comment)
    }

    @Test
    fun `adding an annotation targets the right screen`() {
        val target = makeScreen()
        val other = makeScreen()
        val session = makeSession(screens = listOf(other, target))
        val annotation = makeAnnotation()

        val updated = session.addingAnnotation(annotation, toScreenId = target.id)

        assertEquals(target.id, updated.screenContainingAnnotation(annotation.id)?.id)
        assertEquals(0, updated.screens[0].annotations.size)
    }

    @Test
    fun `adding to an unknown screen changes nothing`() {
        val session = makeSession(screens = listOf(makeScreen()))

        val updated = session.addingAnnotation(makeAnnotation(), toScreenId = UUID.randomUUID())

        assertEquals(0, updated.issueCount)
    }

    @Test
    fun `removing empty screens keeps annotated ones and reports evicted ids`() {
        val emptyA = makeScreen()
        val annotated = makeScreen(annotations = listOf(makeAnnotation()))
        val emptyB = makeScreen()
        val session = makeSession(screens = listOf(emptyA, annotated, emptyB))

        val (updated, removedIds) = session.removingEmptyScreens()

        assertEquals(listOf(annotated.id), updated.screens.map { it.id })
        assertEquals(listOf(emptyA.id, emptyB.id), removedIds)
    }

    @Test
    fun `removing empty screens from an all-empty session empties it`() {
        val session = makeSession(screens = listOf(makeScreen(), makeScreen()))

        val (updated, removedIds) = session.removingEmptyScreens()

        assertEquals(0, updated.screens.size)
        assertEquals(2, removedIds.size)
    }
}
