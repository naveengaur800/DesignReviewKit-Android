//
//  InspectorRoot.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.presentation.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.naveengaur.designreviewkit.geometry.aspectFitRect
import com.naveengaur.designreviewkit.presentation.AnnotatingState
import com.naveengaur.designreviewkit.presentation.InspectorEvent
import com.naveengaur.designreviewkit.presentation.InspectorTool
import com.naveengaur.designreviewkit.presentation.InspectorViewModel
import com.naveengaur.designreviewkit.presentation.InspectorViewState

/**
 * Screenshot-editor layout: the frozen capture sits as a rounded card on a neutral
 * backdrop with the controls in clear space, so every pixel of the capture —
 * including the host's app bar — is annotatable.
 *
 * Entry mirrors the platform screenshot affordance: the capture appears full-bleed,
 * pixel-aligned with the live UI (the screen "freezes"), then springs down into
 * the card while backdrop and chrome fade in.
 */
@Composable
internal fun InspectorRoot(viewModel: InspectorViewModel) {
    val viewState by viewModel.viewState.collectAsState()
    when (val current = viewState) {
        is InspectorViewState.Annotating -> AnnotatingBody(viewModel, current.state)
    }
}

@Composable
private fun AnnotatingBody(viewModel: InspectorViewModel, state: AnnotatingState) {
    val activeTool by viewModel.activeTool.collectAsState()
    val commentDraft by viewModel.commentDraft.collectAsState()
    val isGeneratingReport by viewModel.isGeneratingReport.collectAsState()
    val exportErrorMessage by viewModel.exportErrorMessage.collectAsState()
    val exportedReport by viewModel.exportedReport.collectAsState()

    var hasEntered by remember { mutableStateOf(false) }
    var isEndSessionConfirmationPresented by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { hasEntered = true }
    val entryProgress by animateFloatAsState(
        targetValue = if (hasEntered) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "inspectorEntry",
    )

    // Back = close (suspend), matching ✕; the sheet's own dialog handles its dismissal.
    BackHandler(enabled = true) {
        viewModel.dispatch(InspectorEvent.Toolbar.CloseTapped)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = entryProgress }
                .background(MaterialTheme.colorScheme.surfaceContainer),
        )

        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            ChromeBar(
                activeTool = activeTool,
                canGenerateReport = viewModel.canGenerateReport,
                onEvent = viewModel::dispatch,
                onEndSessionRequested = { isEndSessionConfirmationPresented = true },
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .padding(top = 4.dp)
                    .graphicsLayer { alpha = entryProgress },
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 14.dp, bottom = if (state.thumbnails.isEmpty()) 24.dp else 10.dp),
            ) {
                CardEntryTransition(state = state, entryProgress = entryProgress) {
                    AnnotationCanvas(
                        state = state,
                        screenshot = { imageFrame -> ScreenshotCard(state, imageFrame) },
                        dispatch = { viewModel.dispatch(it) },
                        modifier = Modifier.fillMaxSize(),
                        gesturesEnabled = activeTool == null,
                    )

                    // Tool overlays get fresh state per screen — a readout on
                    // one capture means nothing over another.
                    when (activeTool) {
                        InspectorTool.MEASURE -> androidx.compose.runtime.key(state.screenId) {
                            MeasurementCanvas(
                                imageSizeDp = state.imageSizeDp,
                                elementFrames = state.elementFrames,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        InspectorTool.TYPOGRAPHY -> androidx.compose.runtime.key(state.screenId) {
                            TypographyCanvas(
                                imageSizeDp = state.imageSizeDp,
                                textElements = state.textElements,
                                isExtractionUnavailable = state.fontExtractionUnavailable,
                                tokenResolver = state.tokenResolver,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        null -> Unit
                    }
                }
            }

            if (state.thumbnails.isNotEmpty()) {
                ThumbnailStrip(
                    thumbnails = state.thumbnails,
                    onThumbnailTap = { viewModel.dispatch(InspectorEvent.Toolbar.ThumbnailTapped(it)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .graphicsLayer { alpha = entryProgress },
                )
            }
        }

        if (isGeneratingReport) {
            GeneratingOverlay()
        }

        exportedReport?.let { report ->
            ReportPreview(
                file = report.file,
                onDone = { viewModel.dispatch(InspectorEvent.Export.PreviewDismissed) },
            )
        }
    }

    commentDraft?.let { draft ->
        CommentSheet(
            draft = draft,
            onSeverityChange = { viewModel.dispatch(InspectorEvent.CommentSheet.SeverityChanged(it)) },
            onSave = { text, severity ->
                viewModel.dispatch(InspectorEvent.CommentSheet.SaveTapped(text, severity))
            },
            onCancel = { viewModel.dispatch(InspectorEvent.CommentSheet.Dismissed) },
        )
    }

    exportErrorMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { viewModel.dispatch(InspectorEvent.Export.ErrorDismissed) },
            title = { Text("Export Failed") },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { viewModel.dispatch(InspectorEvent.Export.ErrorDismissed) }) {
                    Text("OK")
                }
            },
        )
    }

    if (isEndSessionConfirmationPresented) {
        AlertDialog(
            onDismissRequest = { isEndSessionConfirmationPresented = false },
            title = { Text("End session?") },
            text = { Text("All screens and annotations will be discarded. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    isEndSessionConfirmationPresented = false
                    viewModel.dispatch(InspectorEvent.Toolbar.EndSessionConfirmed)
                }) {
                    Text("End Session", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { isEndSessionConfirmationPresented = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

// MARK: - Entry Transition

/**
 * Scale and shift the card so the capture starts pixel-aligned with the live
 * UI (the capture's dp size is the window's size), then springs into place.
 */
@Composable
private fun CardEntryTransition(
    state: AnnotatingState,
    entryProgress: Float,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current.density
    var cardBoundsInWindow by remember { mutableStateOf(Rect.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { cardBoundsInWindow = it.boundsInWindow() }
            .graphicsLayer {
                val imageSizePx = androidx.compose.ui.geometry.Size(
                    state.imageSizeDp.width * density,
                    state.imageSizeDp.height * density,
                )
                val fitted = aspectFitRect(imageSizePx, cardBoundsInWindow)
                if (fitted.height > 0f && cardBoundsInWindow.height > 0f) {
                    val entryScale = imageSizePx.height / fitted.height
                    val entryOffsetY = imageSizePx.height / 2f - fitted.center.y
                    val progress = entryProgress
                    scaleX = entryScale + (1f - entryScale) * progress
                    scaleY = scaleX
                    translationY = entryOffsetY * (1f - progress)
                }
            },
    ) {
        content()
    }
}

// MARK: - Screenshot Card

@Composable
private fun ScreenshotCard(state: AnnotatingState, imageFrame: Rect) {
    val density = LocalDensity.current
    val widthDp = with(density) { imageFrame.width.toDp() }
    val heightDp = with(density) { imageFrame.height.toDp() }
    val offsetX = with(density) { imageFrame.left.toDp() }
    val offsetY = with(density) { imageFrame.top.toDp() }

    Box(
        modifier = Modifier
            .padding(start = offsetX, top = offsetY)
            .size(widthDp, heightDp)
            .shadow(elevation = 18.dp, shape = RoundedCornerShape(16.dp), clip = false)
            .clip(RoundedCornerShape(16.dp)),
    ) {
        if (state.image != null) {
            Image(
                bitmap = state.image,
                contentDescription = "Frozen capture",
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            // Decode failure: keep the canvas usable with a visible placeholder
            // rather than silently rendering nothing.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Couldn't load capture",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// MARK: - Chrome

/**
 * ✕ and end-session leading; tools, export, and ✓ trailing, in clear space
 * beside the card. Annotations save as they're made, so ✓ simply confirms and
 * closes — there is no explicit save.
 */
@Composable
private fun ChromeBar(
    activeTool: InspectorTool?,
    canGenerateReport: Boolean,
    onEvent: (InspectorEvent) -> Unit,
    onEndSessionRequested: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChromeIcon(
            icon = Icons.Default.Close,
            contentDescription = "Close Inspector",
            onClick = { onEvent(InspectorEvent.Toolbar.CloseTapped) },
        )
        Spacer(modifier = Modifier.size(10.dp))
        ChromeIcon(
            icon = Icons.AutoMirrored.Filled.Logout,
            contentDescription = "End Session",
            isDestructive = true,
            onClick = onEndSessionRequested,
        )

        Spacer(modifier = Modifier.weight(1f))

        ChromeIcon(
            icon = Icons.Default.Straighten,
            contentDescription = "Measure Distances",
            isProminent = activeTool == InspectorTool.MEASURE,
            onClick = { onEvent(InspectorEvent.Toolbar.ToolToggled(InspectorTool.MEASURE)) },
        )
        Spacer(modifier = Modifier.size(10.dp))
        ChromeIcon(
            icon = Icons.Default.TextFields,
            contentDescription = "Inspect Fonts",
            isProminent = activeTool == InspectorTool.TYPOGRAPHY,
            onClick = { onEvent(InspectorEvent.Toolbar.ToolToggled(InspectorTool.TYPOGRAPHY)) },
        )
        Spacer(modifier = Modifier.size(10.dp))
        ChromeIcon(
            icon = Icons.Default.Description,
            contentDescription = "Generate PDF Report",
            isEnabled = canGenerateReport,
            onClick = { onEvent(InspectorEvent.Toolbar.ExportTapped) },
        )
        Spacer(modifier = Modifier.size(10.dp))
        ChromeIcon(
            icon = Icons.Default.Check,
            contentDescription = "Done Annotating",
            isProminent = true,
            onClick = { onEvent(InspectorEvent.Toolbar.CloseTapped) },
        )
    }
}

/** Circular glass control; the prominent variant tints with the accent color. */
@Composable
private fun ChromeIcon(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    isProminent: Boolean = false,
    isEnabled: Boolean = true,
    isDestructive: Boolean = false,
) {
    val tint = when {
        isProminent && isEnabled -> Color.White
        isDestructive -> MaterialTheme.colorScheme.error
        isEnabled -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
    }
    GlassCircle(
        tint = if (isProminent && isEnabled) MaterialTheme.colorScheme.primary else Color.Unspecified,
    ) {
        IconButton(onClick = onClick, enabled = isEnabled, modifier = Modifier.size(38.dp)) {
            Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(19.dp))
        }
    }
}

@Composable
private fun GeneratingOverlay() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.2f)),
        contentAlignment = Alignment.Center,
    ) {
        GlassSurface(shape = RoundedCornerShape(14.dp)) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator()
                Spacer(modifier = Modifier.size(12.dp))
                Text("Generating report…", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
