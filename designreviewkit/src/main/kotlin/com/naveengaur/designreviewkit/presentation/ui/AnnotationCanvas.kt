//
//  AnnotationCanvas.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.presentation.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitDragOrCancellation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.naveengaur.designreviewkit.geometry.aspectFitRect
import com.naveengaur.designreviewkit.geometry.clampedTo
import com.naveengaur.designreviewkit.geometry.denormalizedIn
import com.naveengaur.designreviewkit.geometry.normalizedIn
import com.naveengaur.designreviewkit.model.Severity
import com.naveengaur.designreviewkit.presentation.AnnotatingState
import com.naveengaur.designreviewkit.presentation.AnnotationDisplayItem
import com.naveengaur.designreviewkit.presentation.InspectorEvent
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Frozen screenshot with annotation rectangles, drawn and edited by touch.
 *
 * Gesture rules:
 * - Drag on empty canvas: draw a new rectangle (anchor-drag marquee).
 * - Tap a rectangle: select it; repeat taps cycle through overlapping rects.
 * - Drag inside the selected rectangle: move it.
 * - Drag a selection handle: resize it.
 * - Tap empty canvas: deselect.
 */
@Composable
internal fun AnnotationCanvas(
    state: AnnotatingState,
    screenshot: @Composable (imageFrame: Rect) -> Unit,
    dispatch: (InspectorEvent.Canvas) -> Unit,
    modifier: Modifier = Modifier,
    gesturesEnabled: Boolean = true,
) {
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var isDragInProgress by remember { mutableStateOf(false) }

    val imageFrame = aspectFitRect(
        size = state.imageSizeDp,
        container = Rect(0f, 0f, canvasSize.width.toFloat(), canvasSize.height.toFloat()),
    )

    val density = androidx.compose.ui.platform.LocalDensity.current.density
    val metrics = remember(density) { CanvasMetrics(density) }
    val textMeasurer = rememberTextMeasurer()

    val gestureModifier = if (gesturesEnabled) {
        Modifier.pointerInput(state.annotations, imageFrame) {
            annotationGestures(
                annotations = { state.annotations },
                imageFrame = imageFrame,
                metrics = metrics,
                dispatch = dispatch,
                onDragStateChanged = { isDragInProgress = it },
            )
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { canvasSize = it }
            .then(gestureModifier),
    ) {
        screenshot(imageFrame)

        Canvas(modifier = Modifier.fillMaxSize()) {
            for (item in state.annotations) {
                val rect = item.normalizedRect.denormalizedIn(imageFrame)
                drawAnnotationRect(rect, item.severity.color, item.isSelected, metrics)
            }
            state.draftRect?.let { draft ->
                drawAnnotationRect(draft.denormalizedIn(imageFrame), Severity.LOW.color, false, metrics)
            }
            state.pendingRect?.let { pending ->
                drawAnnotationRect(
                    pending.normalizedRect.denormalizedIn(imageFrame),
                    pending.severity.color,
                    false,
                    metrics,
                )
            }
            for (item in state.annotations) {
                val rect = item.normalizedRect.denormalizedIn(imageFrame)
                val badgeCenter = Offset(rect.left, rect.top).clampedTo(
                    Rect(
                        imageFrame.left + metrics.badgeRadius,
                        imageFrame.top + metrics.badgeRadius,
                        imageFrame.right - metrics.badgeRadius,
                        imageFrame.bottom - metrics.badgeRadius,
                    ),
                )
                drawNumberBadge(item.number, badgeCenter, item.severity.color, metrics, textMeasurer)
            }
            state.annotations.firstOrNull { it.isSelected }?.let { selected ->
                val rect = selected.normalizedRect.denormalizedIn(imageFrame)
                for (handle in ResizeHandle.entries) {
                    val center = handle.point(rect)
                    drawCircle(Color.White, radius = metrics.handleRadius, center = center)
                    drawCircle(
                        Color(0xFFC7C7CC),
                        radius = metrics.handleRadius,
                        center = center,
                        style = Stroke(width = 1f * density),
                    )
                }
            }
        }

        val selected = state.annotations.firstOrNull { it.isSelected }
        if (selected != null && !isDragInProgress && gesturesEnabled) {
            val rect = selected.normalizedRect.denormalizedIn(imageFrame)
            SelectionActionBar(
                position = actionBarPosition(rect, imageFrame, metrics),
                onEditComment = { dispatch(InspectorEvent.Canvas.EditCommentTapped) },
                onDelete = { dispatch(InspectorEvent.Canvas.DeleteSelectedTapped) },
            )
        }
    }
}

/** Pixel-resolved gesture and drawing constants (source values in dp). */
internal class CanvasMetrics(density: Float) {
    val handleHitRadius = 22f * density
    val rectHitSlop = 12f * density
    val minimumSideInView = 16f * density
    val badgeRadius = 12f * density
    val cornerRadius = 4f * density
    val handleRadius = 6f * density
    val strokeWidth = 2f * density
    val selectedStrokeWidth = 2.5f * density
    val moveHitInset = 8f * density
    val actionBarClearance = 30f * density
}

// MARK: - Gestures

private sealed interface DragMode {
    data class Drawing(val anchor: Offset) : DragMode
    data class Moving(val originalRect: Rect) : DragMode
    data class Resizing(val handle: ResizeHandle, val originalRect: Rect) : DragMode
    data object Ignored : DragMode
}

/**
 * One detector for the whole canvas: taps and all three drag modes resolve from
 * the down position, so they can't race each other for touch slop.
 */
private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.annotationGestures(
    annotations: () -> List<AnnotationDisplayItem>,
    imageFrame: Rect,
    metrics: CanvasMetrics,
    dispatch: (InspectorEvent.Canvas) -> Unit,
    onDragStateChanged: (Boolean) -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown()
        val mode = determineMode(down.position, annotations(), imageFrame, metrics)

        var drag = awaitTouchSlopOrCancellation(down.id) { change, _ ->
            change.consume()
        }

        if (drag == null) {
            // Slop never tripped: a tap. (Cancelled gestures land here too; tap
            // handling on a stale position is harmless.)
            handleTap(down.position, annotations(), imageFrame, metrics, dispatch)
            return@awaitEachGesture
        }

        onDragStateChanged(true)
        var totalTranslation = drag.position - down.position

        fun dispatchDrag() {
            when (mode) {
                is DragMode.Drawing -> {
                    val current = (mode.anchor + totalTranslation).clampedTo(imageFrame)
                    val rect = rectFromCorners(mode.anchor, current)
                    dispatch(InspectorEvent.Canvas.DrawingUpdated(rect.normalizedIn(imageFrame)))
                }

                is DragMode.Moving -> {
                    val moved = mode.originalRect.movedWithin(totalTranslation, imageFrame)
                    dispatch(InspectorEvent.Canvas.SelectedAnnotationFrameChanged(moved.normalizedIn(imageFrame)))
                }

                is DragMode.Resizing -> {
                    val resized = mode.handle.resizing(
                        mode.originalRect,
                        totalTranslation,
                        metrics.minimumSideInView,
                        imageFrame,
                    )
                    dispatch(InspectorEvent.Canvas.SelectedAnnotationFrameChanged(resized.normalizedIn(imageFrame)))
                }

                is DragMode.Ignored -> Unit
            }
        }
        dispatchDrag()

        while (true) {
            val change = awaitDragOrCancellation(drag!!.id) ?: break
            if (change.changedToUpIgnoreConsumed()) break
            change.consume()
            totalTranslation += change.position - change.previousPosition
            drag = change
            dispatchDrag()
        }

        if (mode is DragMode.Drawing) {
            dispatch(InspectorEvent.Canvas.DrawingEnded)
        }
        onDragStateChanged(false)
    }
}

/**
 * Resolve what a drag starting at [start] means: resize when it lands on a
 * selection handle, move when inside the selected rect, draw on empty canvas.
 */
private fun determineMode(
    start: Offset,
    annotations: List<AnnotationDisplayItem>,
    imageFrame: Rect,
    metrics: CanvasMetrics,
): DragMode {
    val selected = annotations.firstOrNull { it.isSelected }
    if (selected != null) {
        val rect = selected.normalizedRect.denormalizedIn(imageFrame)

        ResizeHandle.entries.firstOrNull { handle ->
            val point = handle.point(rect)
            hypot(point.x - start.x, point.y - start.y) <= metrics.handleHitRadius
        }?.let { return DragMode.Resizing(handle = it, originalRect = rect) }

        val expanded = Rect(
            rect.left - metrics.moveHitInset,
            rect.top - metrics.moveHitInset,
            rect.right + metrics.moveHitInset,
            rect.bottom + metrics.moveHitInset,
        )
        if (expanded.contains(start)) return DragMode.Moving(originalRect = rect)
    }

    if (!imageFrame.contains(start)) return DragMode.Ignored
    return DragMode.Drawing(anchor = start)
}

private fun handleTap(
    location: Offset,
    annotations: List<AnnotationDisplayItem>,
    imageFrame: Rect,
    metrics: CanvasMetrics,
    dispatch: (InspectorEvent.Canvas) -> Unit,
) {
    // Topmost first: later-created annotations render above earlier ones.
    val candidates = annotations.reversed().filter { item ->
        val rect = item.normalizedRect.denormalizedIn(imageFrame)
        Rect(
            rect.left - metrics.rectHitSlop,
            rect.top - metrics.rectHitSlop,
            rect.right + metrics.rectHitSlop,
            rect.bottom + metrics.rectHitSlop,
        ).contains(location)
    }

    if (candidates.isEmpty()) {
        dispatch(InspectorEvent.Canvas.EmptyAreaTapped)
        return
    }

    // Tapping the already-selected annotation cycles to the one beneath it.
    val selectedIndex = candidates.indexOfFirst { it.isSelected }
    val next = if (selectedIndex >= 0) {
        candidates[(selectedIndex + 1) % candidates.size]
    } else {
        candidates.first()
    }
    dispatch(InspectorEvent.Canvas.AnnotationTapped(next.id))
}

// MARK: - Drawing

private fun DrawScope.drawAnnotationRect(
    rect: Rect,
    color: Color,
    isSelected: Boolean,
    metrics: CanvasMetrics,
) {
    val corner = CornerRadius(metrics.cornerRadius, metrics.cornerRadius)
    drawRoundRect(
        color = color.copy(alpha = 0.08f),
        topLeft = rect.topLeft,
        size = Size(rect.width, rect.height),
        cornerRadius = corner,
    )
    drawRoundRect(
        color = color,
        topLeft = rect.topLeft,
        size = Size(rect.width, rect.height),
        cornerRadius = corner,
        style = Stroke(width = if (isSelected) metrics.selectedStrokeWidth else metrics.strokeWidth),
    )
}

private fun DrawScope.drawNumberBadge(
    number: Int,
    center: Offset,
    color: Color,
    metrics: CanvasMetrics,
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
) {
    drawCircle(color = color, radius = metrics.badgeRadius, center = center)
    val layout = textMeasurer.measure(
        text = number.toString(),
        style = TextStyle(color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold),
    )
    drawText(
        textLayoutResult = layout,
        topLeft = Offset(
            center.x - layout.size.width / 2f,
            center.y - layout.size.height / 2f,
        ),
    )
}

// MARK: - Selection Action Bar

private fun actionBarPosition(rect: Rect, imageFrame: Rect, metrics: CanvasMetrics): Offset {
    val aboveY = rect.top - metrics.actionBarClearance
    val y = if (aboveY > imageFrame.top + metrics.handleHitRadius) aboveY else rect.bottom + metrics.actionBarClearance
    val x = rect.center.x.coerceIn(imageFrame.left + 70f, imageFrame.right - 70f)
    return Offset(x, y)
}

@Composable
private fun SelectionActionBar(
    position: Offset,
    onEditComment: () -> Unit,
    onDelete: () -> Unit,
) {
    GlassBar(
        modifier = Modifier.offsetToCenter(position),
    ) {
        IconButton(onClick = onEditComment) {
            Icon(
                Icons.Default.Edit,
                contentDescription = "Edit Comment",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        VerticalDivider(modifier = Modifier.height(18.dp))
        IconButton(onClick = onDelete) {
            Icon(
                Icons.Default.Delete,
                contentDescription = "Delete",
                tint = MaterialTheme.colorScheme.error,
            )
        }
    }
}

