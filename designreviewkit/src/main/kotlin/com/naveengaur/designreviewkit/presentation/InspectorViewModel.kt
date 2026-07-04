//
//  InspectorViewModel.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.presentation

import android.util.Log
import androidx.compose.ui.geometry.Rect
import com.naveengaur.designreviewkit.geometry.denormalizedIn
import com.naveengaur.designreviewkit.model.Annotation
import com.naveengaur.designreviewkit.model.CapturedScreen
import com.naveengaur.designreviewkit.model.ReviewSession
import com.naveengaur.designreviewkit.model.Severity
import com.naveengaur.designreviewkit.typography.DesignTokenResolver
import java.io.File
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Generate the session's PDF report; injected so the view model stays JVM-testable. */
internal fun interface ReportGenerating {
    suspend fun generateReport(session: ReviewSession): File
}

/**
 * The inspector's single event sink and state owner.
 *
 * A plain class, deliberately not an androidx ViewModel: it must outlive
 * activities (sessions span navigation and rotation) and is owned by
 * [com.naveengaur.designreviewkit.DesignInspector].
 */
internal class InspectorViewModel(
    session: ReviewSession,
    private val reportGenerator: ReportGenerating,
    private val tokenResolver: DesignTokenResolver?,
    private val scope: CoroutineScope,
    imageDecoder: ImageDecoding = BitmapImageDecoder,
    private val onSuspend: () -> Unit,
    private val onEndSession: () -> Unit,
) {

    // MARK: - Published State

    private val _viewState: MutableStateFlow<InspectorViewState>
    val viewState: StateFlow<InspectorViewState> get() = _viewState.asStateFlow()

    /** Comment sheet contents; `null` while the sheet is hidden. */
    private val _commentDraft = MutableStateFlow<CommentDraft?>(null)
    val commentDraft: StateFlow<CommentDraft?> get() = _commentDraft.asStateFlow()

    /** Active overlay tool on the canvas; `null` while annotating. */
    private val _activeTool = MutableStateFlow<InspectorTool?>(null)
    val activeTool: StateFlow<InspectorTool?> get() = _activeTool.asStateFlow()

    private val _isGeneratingReport = MutableStateFlow(false)
    val isGeneratingReport: StateFlow<Boolean> get() = _isGeneratingReport.asStateFlow()

    /** Generated PDF awaiting preview; `null` once the preview is dismissed. */
    private val _exportedReport = MutableStateFlow<ExportedReport?>(null)
    val exportedReport: StateFlow<ExportedReport?> get() = _exportedReport.asStateFlow()

    /** Export failure message for the error alert; `null` while no error is shown. */
    private val _exportErrorMessage = MutableStateFlow<String?>(null)
    val exportErrorMessage: StateFlow<String?> get() = _exportErrorMessage.asStateFlow()

    // MARK: - Private State

    private var session: ReviewSession = session
    private var activeScreenId: UUID? = session.screens.lastOrNull()?.id
    private var selectedAnnotationId: UUID? = null
    private var draftNormalizedRect: Rect? = null

    private val imageCache = ScreenImageCache(imageDecoder)

    init {
        _viewState = MutableStateFlow(
            InspectorViewState.Annotating(makeState()),
        )
    }

    // MARK: - Session Entry Points (DesignInspector)

    /**
     * Append a fresh capture when the host trigger re-enters annotate mode.
     * Each entry is a new screen; the session accumulates them until ended.
     */
    fun appendCapturedScreen(screen: CapturedScreen) {
        session = session.appendingScreen(screen)
        activeScreenId = screen.id
        selectedAnnotationId = null
        draftNormalizedRect = null
        _activeTool.value = null
        syncViewState()
    }

    // MARK: - Derived Flags

    val hasIssues: Boolean
        get() = session.issueCount > 0

    /** Whether an export can start — there must be something to report and no export in flight. */
    val canGenerateReport: Boolean
        get() = hasIssues && !_isGeneratingReport.value

    // MARK: - Dispatch

    fun dispatch(event: InspectorEvent) {
        when (event) {
            is InspectorEvent.Canvas -> handleCanvasEvent(event)
            is InspectorEvent.Toolbar -> handleToolbarEvent(event)
            is InspectorEvent.CommentSheet -> handleCommentSheetEvent(event)
            is InspectorEvent.Export -> handleExportEvent(event)
        }
    }

    // MARK: - Canvas Handlers

    private fun handleCanvasEvent(event: InspectorEvent.Canvas) {
        when (event) {
            is InspectorEvent.Canvas.DrawingUpdated -> {
                draftNormalizedRect = event.normalizedRect
                // Hot path (every drag frame): touch only the draft rect rather than
                // re-deriving the full state, which sorts and renumbers all annotations.
                mutateAnnotatingState { it.copy(draftRect = event.normalizedRect) }
            }

            is InspectorEvent.Canvas.DrawingEnded -> commitDraftRect()

            is InspectorEvent.Canvas.AnnotationTapped -> {
                selectedAnnotationId = event.id
                syncViewState()
            }

            is InspectorEvent.Canvas.EmptyAreaTapped -> {
                selectedAnnotationId = null
                syncViewState()
            }

            is InspectorEvent.Canvas.SelectedAnnotationFrameChanged ->
                moveSelectedAnnotation(event.normalizedRect)

            is InspectorEvent.Canvas.EditCommentTapped -> presentCommentSheetForSelection()

            is InspectorEvent.Canvas.DeleteSelectedTapped -> deleteSelectedAnnotation()
        }
    }

    /**
     * Hot path (every move/resize drag frame): write the session's source of
     * truth, then patch just the selected display item instead of re-deriving.
     */
    private fun moveSelectedAnnotation(normalizedRect: Rect) {
        val id = selectedAnnotationId ?: return
        session = session.updatingAnnotation(id) { it.copy(normalizedRect = normalizedRect) }
        mutateAnnotatingState { state ->
            state.copy(
                annotations = state.annotations.map { item ->
                    if (item.isSelected) item.copy(normalizedRect = normalizedRect) else item
                },
            )
        }
    }

    private fun commitDraftRect() {
        val rect = draftNormalizedRect ?: return
        draftNormalizedRect = null

        val screen = activeScreen
        if (screen == null) {
            syncViewState()
            return
        }

        val rectInScreenDp = rect.denormalizedIn(
            Rect(0f, 0f, screen.imageSizeDp.width, screen.imageSizeDp.height),
        )
        val meetsMinimumSize = rectInScreenDp.width >= MINIMUM_ANNOTATION_SIDE_DP &&
            rectInScreenDp.height >= MINIMUM_ANNOTATION_SIDE_DP

        if (meetsMinimumSize) {
            _commentDraft.value = CommentDraft(
                id = UUID.randomUUID(),
                title = "Issue #${session.issueCount + 1}",
                target = CommentDraft.Target.NewAnnotation(normalizedRect = rect),
                text = "",
                severity = Severity.LOW,
            )
        }
        syncViewState()
    }

    private fun presentCommentSheetForSelection() {
        val id = selectedAnnotationId ?: return
        val annotation = session.annotation(id) ?: return
        val number = session.issueNumber(id) ?: return
        _commentDraft.value = CommentDraft(
            id = UUID.randomUUID(),
            title = "Issue #$number",
            target = CommentDraft.Target.ExistingAnnotation(id = id),
            text = annotation.comment,
            severity = annotation.severity,
        )
    }

    private fun deleteSelectedAnnotation() {
        val id = selectedAnnotationId ?: return
        session = session.removingAnnotation(id)
        selectedAnnotationId = null
        syncViewState()
    }

    // MARK: - Toolbar Handlers

    private fun handleToolbarEvent(event: InspectorEvent.Toolbar) {
        when (event) {
            is InspectorEvent.Toolbar.CloseTapped -> closeInspector()

            is InspectorEvent.Toolbar.ExportTapped -> generateReport()

            is InspectorEvent.Toolbar.ToolToggled ->
                _activeTool.value = if (_activeTool.value == event.tool) null else event.tool

            is InspectorEvent.Toolbar.EndSessionConfirmed -> onEndSession()

            is InspectorEvent.Toolbar.ThumbnailTapped -> {
                activeScreenId = event.screenId
                selectedAnnotationId = null
                syncViewState()
            }
        }
    }

    private fun closeInspector() {
        selectedAnnotationId = null
        _activeTool.value = null
        val (prunedSession, removedIds) = session.removingEmptyScreens()
        session = prunedSession
        imageCache.removeImages(removedIds)

        if (session.screens.isEmpty()) {
            // Nothing was annotated anywhere — drop the whole session so the
            // next trigger starts fresh instead of resuming an empty one.
            onEndSession()
            return
        }
        if (session.screens.none { it.id == activeScreenId }) {
            activeScreenId = session.screens.lastOrNull()?.id
        }
        syncViewState()
        onSuspend()
    }

    // MARK: - Comment Sheet Handlers

    private fun handleCommentSheetEvent(event: InspectorEvent.CommentSheet) {
        when (event) {
            is InspectorEvent.CommentSheet.SeverityChanged -> {
                _commentDraft.value = _commentDraft.value?.copy(severity = event.severity)
                syncViewState()
            }

            is InspectorEvent.CommentSheet.SaveTapped -> saveComment(event.text, event.severity)

            is InspectorEvent.CommentSheet.Dismissed -> {
                // Cancelling a new annotation removes its rect entirely — the invariant
                // that every annotation has a comment is enforced here.
                _commentDraft.value = null
                syncViewState()
            }
        }
    }

    private fun saveComment(text: String, severity: Severity) {
        val draft = _commentDraft.value ?: return
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return

        when (val target = draft.target) {
            is CommentDraft.Target.NewAnnotation -> {
                val screenId = activeScreenId
                if (screenId != null) {
                    val annotation = Annotation(
                        id = UUID.randomUUID(),
                        normalizedRect = target.normalizedRect,
                        severity = severity,
                        comment = trimmed,
                        createdAt = Instant.now(),
                    )
                    session = session.addingAnnotation(annotation, toScreenId = screenId)
                    selectedAnnotationId = annotation.id
                }
            }

            is CommentDraft.Target.ExistingAnnotation -> {
                selectedAnnotationId = target.id
                session = session.updatingAnnotation(target.id) {
                    it.copy(comment = trimmed, severity = severity)
                }
            }
        }

        _commentDraft.value = null
        syncViewState()
    }

    // MARK: - Export Handlers

    private fun handleExportEvent(event: InspectorEvent.Export) {
        when (event) {
            is InspectorEvent.Export.PreviewDismissed -> _exportedReport.value = null
            is InspectorEvent.Export.ErrorDismissed -> _exportErrorMessage.value = null
        }
    }

    private fun generateReport() {
        if (!canGenerateReport) return
        _isGeneratingReport.value = true

        val sessionSnapshot = session
        scope.launch {
            runCatching { reportGenerator.generateReport(sessionSnapshot) }
                .onSuccess { _exportedReport.value = ExportedReport(file = it) }
                .onFailure { error ->
                    Log.e(TAG, "Report generation failed", error)
                    _exportErrorMessage.value = "Couldn't generate the report. Please try again."
                }
            _isGeneratingReport.value = false
        }
    }

    // MARK: - State Derivation

    private val activeScreen: CapturedScreen?
        get() = session.screens.firstOrNull { it.id == activeScreenId }

    private fun makeState(): AnnotatingState = AnnotatingStateBuilder.makeState(
        session = session,
        activeScreenId = activeScreenId,
        selectedAnnotationId = selectedAnnotationId,
        draftRect = draftNormalizedRect,
        commentDraft = _commentDraft.value,
        imageCache = imageCache,
        tokenResolver = tokenResolver,
    )

    private fun syncViewState() {
        _viewState.value = InspectorViewState.Annotating(makeState())
    }

    /**
     * Patch the current render model in place — for hot paths (drag frames) where
     * a full [syncViewState] re-derivation would be wasted work per frame.
     */
    private fun mutateAnnotatingState(mutate: (AnnotatingState) -> AnnotatingState) {
        val current = _viewState.value as? InspectorViewState.Annotating ?: return
        _viewState.value = InspectorViewState.Annotating(mutate(current.state))
    }

    private companion object {
        /** Discard committed rects smaller than this in screenshot dp (filters accidental micro-drags). */
        const val MINIMUM_ANNOTATION_SIDE_DP = 16f
        const val TAG = "DesignReviewKit"
    }
}
