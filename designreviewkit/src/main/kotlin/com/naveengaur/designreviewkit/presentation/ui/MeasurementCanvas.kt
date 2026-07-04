//
//  MeasurementCanvas.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.presentation.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.naveengaur.designreviewkit.geometry.aspectFitRect
import com.naveengaur.designreviewkit.geometry.clampedTo
import com.naveengaur.designreviewkit.geometry.denormalizedIn
import com.naveengaur.designreviewkit.measurement.ElementSpacingCalculator
import com.naveengaur.designreviewkit.measurement.ElementSpacingReadout
import com.naveengaur.designreviewkit.measurement.SpacingMeasurement
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/**
 * Distance-measuring overlay: drag between two points to read the gap in
 * screenshot dp. Endpoints snap to nearby element edges — a red guide
 * lights up along the snapped edge, with a haptic tick, so it's clear the
 * drag has landed exactly on it. Near-axis drags lock to the axis.
 * Long-press an element for a glass menu; choosing Spacing flashes the
 * distances from its edges to the nearest neighboring elements (or its
 * container), fading on their own.
 *
 * Measurements are transient tooling — they live only in this composable's
 * state and never enter the session, the annotations, or the PDF report.
 */
@Composable
internal fun MeasurementCanvas(
    imageSizeDp: Size,
    elementFrames: List<Rect>,
    modifier: Modifier = Modifier,
) {
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var measurement by remember { mutableStateOf<Measurement?>(null) }
    var spacingReadout by remember { mutableStateOf<ElementSpacingReadout?>(null) }
    var pendingSpacingMenu by remember { mutableStateOf<PendingSpacingMenu?>(null) }

    val density = LocalDensity.current.density
    val haptics = LocalHapticFeedback.current
    val textMeasurer = rememberTextMeasurer()
    val accent = MaterialTheme.colorScheme.primary

    val imageFrame = aspectFitRect(
        size = imageSizeDp,
        container = Rect(0f, 0f, canvasSize.width.toFloat(), canvasSize.height.toFloat()),
    )
    val metrics = remember(density) { MeasureMetrics(density) }
    // Convert from on-screen distance to true capture dp: the card renders
    // the screenshot scaled down, the designer cares about dp.
    val dpPerViewPx = if (imageFrame.width > 0f) imageSizeDp.width / imageFrame.width else 1f

    // Let the readout breathe, then fade it out on its own.
    LaunchedEffect(spacingReadout) {
        if (spacingReadout == null) return@LaunchedEffect
        delay(2_500)
        spacingReadout = null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { canvasSize = it }
            .pointerInput(elementFrames, imageFrame) {
                awaitEachGesture {
                    val down = awaitFirstDown()

                    // Race touch slop against the long-press timeout: holding
                    // still long-presses, moving measures, lifting early taps.
                    val slopOutcome = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        val change = awaitTouchSlopOrCancellation(down.id) { c, _ -> c.consume() }
                        if (change != null) SlopOutcome.DragStarted(change) else SlopOutcome.Lifted
                    }

                    when (slopOutcome) {
                        null -> {
                            // Timed out with the finger still within slop: long press.
                            val elementRects = elementFrames.map { it.denormalizedIn(imageFrame) }
                            val readout = ElementSpacingCalculator.readout(
                                location = down.position,
                                elementRects = elementRects,
                                bounds = imageFrame,
                                dpPerViewPx = dpPerViewPx,
                            )
                            if (readout != null) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                pendingSpacingMenu = PendingSpacingMenu(down.position, readout)
                            }
                            drag(down.id) { it.consume() }
                        }

                        is SlopOutcome.Lifted -> pendingSpacingMenu = null

                        is SlopOutcome.DragStarted -> {
                            pendingSpacingMenu = null
                            val snapTargets = elementFrames.map { it.denormalizedIn(imageFrame) }

                            fun updateMeasurement(position: Offset) {
                                val startSnap = snapped(down.position.clampedTo(imageFrame), snapTargets, metrics)
                                var endSnap = snapped(position.clampedTo(imageFrame), snapTargets, metrics)
                                endSnap = applyAxisLock(endSnap, startSnap.point, metrics)

                                val guides = listOfNotNull(
                                    startSnap.verticalEdgeGuide, startSnap.horizontalEdgeGuide,
                                    endSnap.verticalEdgeGuide, endSnap.horizontalEdgeGuide,
                                )
                                // Tick when a new edge engages, so reaching an edge is felt, not just seen.
                                if (guides.isNotEmpty() && guides != measurement?.guides) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                measurement = Measurement(startSnap.point, endSnap.point, guides)
                            }

                            updateMeasurement(slopOutcome.change.position)
                            drag(slopOutcome.change.id) { change ->
                                change.consume()
                                updateMeasurement(change.position)
                            }
                        }
                    }
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            spacingReadout?.let { readout ->
                drawRect(
                    color = accent.copy(alpha = 0.7f),
                    topLeft = readout.elementRect.topLeft,
                    size = readout.elementRect.size,
                    style = Stroke(width = 1f * density),
                )
                for (spacing in readout.measurements) {
                    drawCaliperLine(spacing.start, spacing.end, accent, 1f * density, metrics)
                    drawDistanceLabel(
                        text = spacing.dp.roundToInt().toString(),
                        center = spacingLabelCenter(spacing, metrics),
                        color = accent.copy(alpha = 0.9f),
                        textMeasurer = textMeasurer,
                        density = density,
                    )
                }
            }

            measurement?.let { current ->
                for (guide in current.guides) {
                    drawLine(
                        color = Color.Red.copy(alpha = 0.8f),
                        start = guide.start,
                        end = guide.end,
                        strokeWidth = 1f * density,
                    )
                }
                drawCaliperLine(current.start, current.end, accent, 1.5f * density, metrics)

                val viewDistance = hypot(current.end.x - current.start.x, current.end.y - current.start.y)
                val captureDp = (viewDistance * dpPerViewPx).roundToInt()
                drawDistanceLabel(
                    text = "$captureDp dp",
                    center = Offset(
                        (current.start.x + current.end.x) / 2f,
                        (current.start.y + current.end.y) / 2f - metrics.labelLift,
                    ),
                    color = accent,
                    textMeasurer = textMeasurer,
                    density = density,
                )
            }
        }

        pendingSpacingMenu?.let { menu ->
            SpacingMenuButton(
                position = menuPosition(menu.location, imageFrame, metrics),
                onTap = {
                    spacingReadout = menu.readout
                    pendingSpacingMenu = null
                },
            )
        }
    }
}

// MARK: - State Types

private data class Measurement(
    val start: Offset,
    val end: Offset,
    val guides: List<EdgeGuide>,
)

/** The full element edge an endpoint snapped onto, drawn as a guide line. */
private data class EdgeGuide(
    val start: Offset,
    val end: Offset,
)

/**
 * A snapped endpoint plus the edges that captured it, per axis, so axis
 * locking can revoke one without losing the other.
 */
private data class SnapResult(
    val point: Offset,
    val verticalEdgeGuide: EdgeGuide?,
    val horizontalEdgeGuide: EdgeGuide?,
)

/** Long-press result staged behind the glass menu. */
private data class PendingSpacingMenu(
    val location: Offset,
    val readout: ElementSpacingReadout,
)

/** What ended the slop race: a drag began, or the finger lifted (tap). */
private sealed interface SlopOutcome {
    data class DragStarted(val change: androidx.compose.ui.input.pointer.PointerInputChange) : SlopOutcome
    data object Lifted : SlopOutcome
}

private class MeasureMetrics(density: Float) {
    val snapDistance = 8f * density
    val axisLockTolerance = 10f * density
    val endTickLength = 10f * density
    val labelLift = 18f * density
    val labelSideShift = 16f * density
    val labelVerticalLift = 11f * density
    val menuLift = 44f * density
    val menuInsetX = 60f * density
    val menuInsetY = 30f * density
}

// MARK: - Snapping

/**
 * Snap each axis independently to the nearest element edge within range,
 * recording the captured edge so it can be drawn as a guide.
 */
private fun snapped(point: Offset, targets: List<Rect>, metrics: MeasureMetrics): SnapResult {
    var snappedX = point.x
    var snappedY = point.y
    var verticalGuide: EdgeGuide? = null
    var horizontalGuide: EdgeGuide? = null
    var nearestX = metrics.snapDistance
    var nearestY = metrics.snapDistance

    for (target in targets) {
        if (point.y >= target.top - metrics.snapDistance && point.y <= target.bottom + metrics.snapDistance) {
            for (edgeX in floatArrayOf(target.left, target.right)) {
                if (abs(edgeX - point.x) < nearestX) {
                    nearestX = abs(edgeX - point.x)
                    snappedX = edgeX
                    verticalGuide = EdgeGuide(Offset(edgeX, target.top), Offset(edgeX, target.bottom))
                }
            }
        }
        if (point.x >= target.left - metrics.snapDistance && point.x <= target.right + metrics.snapDistance) {
            for (edgeY in floatArrayOf(target.top, target.bottom)) {
                if (abs(edgeY - point.y) < nearestY) {
                    nearestY = abs(edgeY - point.y)
                    snappedY = edgeY
                    horizontalGuide = EdgeGuide(Offset(target.left, edgeY), Offset(target.right, edgeY))
                }
            }
        }
    }
    return SnapResult(Offset(snappedX, snappedY), verticalGuide, horizontalGuide)
}

/**
 * Hold the line to an axis when the drag is nearly horizontal or vertical.
 * A coordinate the lock overrides loses its guide — a visible guide always
 * means the endpoint sits exactly on that edge.
 */
private fun applyAxisLock(snap: SnapResult, start: Offset, metrics: MeasureMetrics): SnapResult {
    val deltaX = abs(snap.point.x - start.x)
    val deltaY = abs(snap.point.y - start.y)

    return when {
        deltaY < metrics.axisLockTolerance && deltaX > metrics.axisLockTolerance && snap.point.y != start.y ->
            snap.copy(point = Offset(snap.point.x, start.y), horizontalEdgeGuide = null)

        deltaX < metrics.axisLockTolerance && deltaY > metrics.axisLockTolerance && snap.point.x != start.x ->
            snap.copy(point = Offset(start.x, snap.point.y), verticalEdgeGuide = null)

        else -> snap
    }
}

// MARK: - Drawing

/** Caliper-style line: the measured span with perpendicular ticks at both ends. */
private fun DrawScope.drawCaliperLine(
    start: Offset,
    end: Offset,
    color: Color,
    strokeWidth: Float,
    metrics: MeasureMetrics,
) {
    drawLine(color = color, start = start, end = end, strokeWidth = strokeWidth)

    val deltaX = end.x - start.x
    val deltaY = end.y - start.y
    val length = maxOf(hypot(deltaX, deltaY), 0.001f)
    val halfTick = metrics.endTickLength / 2f
    val tick = Offset(-deltaY / length * halfTick, deltaX / length * halfTick)
    for (endpoint in listOf(start, end)) {
        drawLine(
            color = color,
            start = Offset(endpoint.x - tick.x, endpoint.y - tick.y),
            end = Offset(endpoint.x + tick.x, endpoint.y + tick.y),
            strokeWidth = strokeWidth,
        )
    }
}

private fun DrawScope.drawDistanceLabel(
    text: String,
    center: Offset,
    color: Color,
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
    density: Float,
) {
    val layout = textMeasurer.measure(
        text = text,
        style = TextStyle(
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
        ),
    )
    val paddingX = 6f * density
    val paddingY = 2f * density
    val capsuleSize = Size(layout.size.width + paddingX * 2, layout.size.height + paddingY * 2)
    val topLeft = Offset(center.x - capsuleSize.width / 2f, center.y - capsuleSize.height / 2f)
    drawRoundRect(
        color = color,
        topLeft = topLeft,
        size = capsuleSize,
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(capsuleSize.height / 2f),
    )
    drawText(
        textLayoutResult = layout,
        topLeft = Offset(topLeft.x + paddingX, topLeft.y + paddingY),
    )
}

private fun spacingLabelCenter(spacing: SpacingMeasurement, metrics: MeasureMetrics): Offset {
    val isHorizontal = abs(spacing.end.x - spacing.start.x) >= abs(spacing.end.y - spacing.start.y)
    return Offset(
        (spacing.start.x + spacing.end.x) / 2f + if (isHorizontal) 0f else metrics.labelSideShift,
        (spacing.start.y + spacing.end.y) / 2f + if (isHorizontal) -metrics.labelVerticalLift else 0f,
    )
}

// MARK: - Spacing Menu

/** Float the menu just above the finger, clamped inside the capture. */
private fun menuPosition(pressLocation: Offset, imageFrame: Rect, metrics: MeasureMetrics): Offset =
    Offset(pressLocation.x, pressLocation.y - metrics.menuLift).clampedTo(
        Rect(
            imageFrame.left + metrics.menuInsetX,
            imageFrame.top + metrics.menuInsetY,
            imageFrame.right - metrics.menuInsetX,
            imageFrame.bottom - metrics.menuInsetY,
        ),
    )

@Composable
private fun SpacingMenuButton(position: Offset, onTap: () -> Unit) {
    GlassBar(modifier = Modifier.offsetToCenter(position)) {
        androidx.compose.material3.TextButton(onClick = onTap) {
            Icon(
                Icons.Default.Straighten,
                contentDescription = null,
                modifier = Modifier.padding(end = 6.dp),
                tint = MaterialTheme.colorScheme.onSurface,
            )
            Text("Spacing", color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
