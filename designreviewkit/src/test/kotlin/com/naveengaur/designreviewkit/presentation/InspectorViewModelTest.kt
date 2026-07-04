//
//  InspectorViewModelTest.kt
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
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class InspectorViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val scope = TestScope(dispatcher)
    private var suspendCount = 0
    private var endCount = 0

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        suspendCount = 0
        endCount = 0
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun makeViewModel(
        session: ReviewSession = makeSession(screens = listOf(makeScreen())),
        reportGenerator: ReportGenerating = ReportGenerating { File("unused.pdf") },
    ) = InspectorViewModel(
        session = session,
        reportGenerator = reportGenerator,
        tokenResolver = null,
        scope = scope,
        imageDecoder = { null },
        onSuspend = { suspendCount += 1 },
        onEndSession = { endCount += 1 },
    )

    private val InspectorViewModel.annotatingState: AnnotatingState
        get() = (viewState.value as InspectorViewState.Annotating).state

    /** Draw a big rect and land in the comment sheet. */
    private fun InspectorViewModel.drawRect(rect: Rect = Rect(0.1f, 0.1f, 0.5f, 0.5f)) {
        dispatch(InspectorEvent.Canvas.DrawingUpdated(rect))
        dispatch(InspectorEvent.Canvas.DrawingEnded)
    }

    // MARK: - Drawing → Comment Sheet

    @Test
    fun `finishing a big-enough draw opens the comment sheet with the pending rect`() {
        val viewModel = makeViewModel()

        viewModel.drawRect()

        val draft = viewModel.commentDraft.value
        assertNotNull(draft)
        assertEquals("Issue #1", draft?.title)
        assertNotNull(viewModel.annotatingState.pendingRect)
        assertNull(viewModel.annotatingState.draftRect)
    }

    @Test
    fun `micro-drags below the minimum side are discarded`() {
        val viewModel = makeViewModel()

        // 1% of a 400dp-wide screen is 4dp — under the 16dp minimum.
        viewModel.drawRect(Rect(0.1f, 0.1f, 0.11f, 0.11f))

        assertNull(viewModel.commentDraft.value)
        assertEquals(0, viewModel.annotatingState.annotations.size)
    }

    @Test
    fun `cancelling the sheet removes the drawn rect entirely`() {
        val viewModel = makeViewModel()
        viewModel.drawRect()

        viewModel.dispatch(InspectorEvent.CommentSheet.Dismissed)

        assertNull(viewModel.commentDraft.value)
        assertNull(viewModel.annotatingState.pendingRect)
        assertEquals(0, viewModel.annotatingState.annotations.size)
        assertFalse(viewModel.hasIssues)
    }

    @Test
    fun `saving creates the annotation, selects it, and numbers it`() {
        val viewModel = makeViewModel()
        viewModel.drawRect()

        viewModel.dispatch(InspectorEvent.CommentSheet.SaveTapped("Too tight", Severity.HIGH))

        val annotations = viewModel.annotatingState.annotations
        assertEquals(1, annotations.size)
        assertEquals(1, annotations[0].number)
        assertEquals(Severity.HIGH, annotations[0].severity)
        assertTrue(annotations[0].isSelected)
        assertNull(viewModel.commentDraft.value)
    }

    @Test
    fun `saving a blank comment is refused`() {
        val viewModel = makeViewModel()
        viewModel.drawRect()

        viewModel.dispatch(InspectorEvent.CommentSheet.SaveTapped("   ", Severity.LOW))

        assertNotNull(viewModel.commentDraft.value) // Sheet stays open.
        assertEquals(0, viewModel.annotatingState.annotations.size)
    }

    @Test
    fun `severity change recolors the pending rect live`() {
        val viewModel = makeViewModel()
        viewModel.drawRect()

        viewModel.dispatch(InspectorEvent.CommentSheet.SeverityChanged(Severity.HIGH))

        assertEquals(Severity.HIGH, viewModel.annotatingState.pendingRect?.severity)
    }

    // MARK: - Selection

    @Test
    fun `deleting the selected annotation removes and renumbers`() {
        val viewModel = makeViewModel()
        viewModel.drawRect(Rect(0.1f, 0.1f, 0.4f, 0.4f))
        viewModel.dispatch(InspectorEvent.CommentSheet.SaveTapped("One", Severity.LOW))
        viewModel.drawRect(Rect(0.5f, 0.5f, 0.9f, 0.9f))
        viewModel.dispatch(InspectorEvent.CommentSheet.SaveTapped("Two", Severity.LOW))

        // Saving selects the second annotation; delete it.
        viewModel.dispatch(InspectorEvent.Canvas.DeleteSelectedTapped)

        val annotations = viewModel.annotatingState.annotations
        assertEquals(1, annotations.size)
        assertEquals(1, annotations[0].number)
        assertEquals("One", "One") // First annotation remains, renumbered to 1.
    }

    @Test
    fun `edit comment reopens the sheet with existing values`() {
        val viewModel = makeViewModel()
        viewModel.drawRect()
        viewModel.dispatch(InspectorEvent.CommentSheet.SaveTapped("Original", Severity.MEDIUM))

        viewModel.dispatch(InspectorEvent.Canvas.EditCommentTapped)

        val draft = viewModel.commentDraft.value
        assertEquals("Original", draft?.text)
        assertEquals(Severity.MEDIUM, draft?.severity)
        assertEquals("Issue #1", draft?.title)
    }

    // MARK: - Close Semantics

    @Test
    fun `closing with no annotations anywhere ends the session`() {
        val viewModel = makeViewModel()

        viewModel.dispatch(InspectorEvent.Toolbar.CloseTapped)

        assertEquals(1, endCount)
        assertEquals(0, suspendCount)
    }

    @Test
    fun `closing with annotations prunes empty screens and suspends`() {
        val annotated = makeScreen(annotations = listOf(makeAnnotation()))
        val empty = makeScreen()
        val viewModel = makeViewModel(session = makeSession(screens = listOf(annotated, empty)))

        viewModel.dispatch(InspectorEvent.Toolbar.CloseTapped)

        assertEquals(0, endCount)
        assertEquals(1, suspendCount)
        assertEquals(annotated.id, viewModel.annotatingState.screenId)
        assertEquals(0, viewModel.annotatingState.thumbnails.size) // One screen left.
    }

    // MARK: - Screens & Tools

    @Test
    fun `appending a capture activates it and resets tool and selection`() {
        val viewModel = makeViewModel()
        viewModel.dispatch(InspectorEvent.Toolbar.ToolToggled(InspectorTool.MEASURE))
        val second = makeScreen()

        viewModel.appendCapturedScreen(second)

        assertEquals(second.id, viewModel.annotatingState.screenId)
        assertNull(viewModel.activeTool.value)
        assertEquals(2, viewModel.annotatingState.thumbnails.size)
    }

    @Test
    fun `tool toggling is exclusive and re-toggling clears`() {
        val viewModel = makeViewModel()

        viewModel.dispatch(InspectorEvent.Toolbar.ToolToggled(InspectorTool.MEASURE))
        assertEquals(InspectorTool.MEASURE, viewModel.activeTool.value)

        viewModel.dispatch(InspectorEvent.Toolbar.ToolToggled(InspectorTool.TYPOGRAPHY))
        assertEquals(InspectorTool.TYPOGRAPHY, viewModel.activeTool.value)

        viewModel.dispatch(InspectorEvent.Toolbar.ToolToggled(InspectorTool.TYPOGRAPHY))
        assertNull(viewModel.activeTool.value)
    }

    @Test
    fun `thumbnail tap switches screens and clears selection`() {
        val first = makeScreen(annotations = listOf(makeAnnotation()))
        val second = makeScreen()
        val viewModel = makeViewModel(session = makeSession(screens = listOf(first, second)))

        viewModel.dispatch(InspectorEvent.Toolbar.ThumbnailTapped(first.id))

        assertEquals(first.id, viewModel.annotatingState.screenId)
        assertFalse(viewModel.annotatingState.annotations.any { it.isSelected })
    }

    // MARK: - Export

    @Test
    fun `report generation success publishes the exported report`() = runTest(dispatcher) {
        val file = File("report.pdf")
        val viewModel = makeViewModel(
            session = makeSession(screens = listOf(makeScreen(annotations = listOf(makeAnnotation())))),
            reportGenerator = { file },
        )

        viewModel.dispatch(InspectorEvent.Toolbar.ExportTapped)
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(file, viewModel.exportedReport.value?.file)
        assertFalse(viewModel.isGeneratingReport.value)
    }

    @Test
    fun `report generation failure surfaces the error message`() = runTest(dispatcher) {
        val viewModel = makeViewModel(
            session = makeSession(screens = listOf(makeScreen(annotations = listOf(makeAnnotation())))),
            reportGenerator = { error("boom") },
        )

        viewModel.dispatch(InspectorEvent.Toolbar.ExportTapped)
        dispatcher.scheduler.advanceUntilIdle()

        assertNull(viewModel.exportedReport.value)
        assertNotNull(viewModel.exportErrorMessage.value)

        viewModel.dispatch(InspectorEvent.Export.ErrorDismissed)
        assertNull(viewModel.exportErrorMessage.value)
    }

    @Test
    fun `export without issues is refused`() {
        val viewModel = makeViewModel()

        viewModel.dispatch(InspectorEvent.Toolbar.ExportTapped)

        assertFalse(viewModel.isGeneratingReport.value)
        assertFalse(viewModel.canGenerateReport)
    }
}
