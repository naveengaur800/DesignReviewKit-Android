//
//  TypographyCanvas.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.presentation.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.naveengaur.designreviewkit.geometry.aspectFitRect
import com.naveengaur.designreviewkit.geometry.denormalizedIn
import com.naveengaur.designreviewkit.typography.CapturedTextElement
import com.naveengaur.designreviewkit.typography.DesignTokenResolver
import com.naveengaur.designreviewkit.typography.FontIdentity
import com.naveengaur.designreviewkit.typography.TextColor
import java.util.UUID
import kotlinx.coroutines.delay

/**
 * Font-revealing overlay: every captured text element is outlined; tapping one
 * presents a glass card with its resolved fonts and a copy affordance for
 * carrying the identity into an annotation comment. Overlapping elements
 * cycle on repeated taps, smallest first.
 *
 * Font readouts are transient tooling — they live only in this composable's
 * state and never enter the session, the annotations, or the PDF report.
 */
@Composable
internal fun TypographyCanvas(
    imageSizeDp: Size,
    textElements: List<CapturedTextElement>,
    isExtractionUnavailable: Boolean,
    tokenResolver: DesignTokenResolver?,
    modifier: Modifier = Modifier,
) {
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var selectedElementId by remember { mutableStateOf<UUID?>(null) }
    var didCopy by remember { mutableStateOf(false) }
    var copyCount by remember { mutableIntStateOf(0) }
    var cardSize by remember { mutableStateOf(IntSize.Zero) }

    val density = LocalDensity.current.density
    val haptics = LocalHapticFeedback.current
    val outline = Color(0xFF5E5CE6) // Indigo, matching the iOS kit.

    val imageFrame = aspectFitRect(
        size = imageSizeDp,
        container = Rect(0f, 0f, canvasSize.width.toFloat(), canvasSize.height.toFloat()),
    )

    /*
     * The element's on-canvas rect, clipped to the capture: elements straddling
     * the capture edge mid-scroll must not draw or hit-test over the chrome.
     * Null when nothing of the element is visible.
     */
    fun displayRect(element: CapturedTextElement): Rect? {
        val rect = element.normalizedRect.denormalizedIn(imageFrame)
        if (!rect.overlaps(imageFrame)) return null
        return rect.intersect(imageFrame)
    }

    // Show the copy confirmation briefly, then restore the affordance.
    LaunchedEffect(copyCount) {
        if (copyCount == 0) return@LaunchedEffect
        delay(1_200)
        didCopy = false
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { canvasSize = it }
            .pointerInput(textElements, imageFrame) {
                detectTapGestures { location ->
                    // Select the smallest text element under the tap; repeated taps
                    // cycle through overlapping elements, and clear space dismisses.
                    val candidates = textElements
                        .mapNotNull { element -> displayRect(element)?.let { element to it } }
                        .filter { (_, rect) -> rect.contains(location) }
                        .sortedBy { (_, rect) -> rect.width * rect.height }

                    didCopy = false
                    if (candidates.isEmpty()) {
                        selectedElementId = null
                        return@detectTapGestures
                    }
                    val currentIndex = candidates.indexOfFirst { it.first.id == selectedElementId }
                    selectedElementId = when {
                        currentIndex < 0 -> candidates[0].first.id
                        candidates.size == 1 -> null
                        else -> candidates[(currentIndex + 1) % candidates.size].first.id
                    }
                    if (selectedElementId != null) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            for (element in textElements) {
                val rect = displayRect(element) ?: continue
                if (rect.width <= 0.5f || rect.height <= 0.5f) continue
                val isSelected = element.id == selectedElementId
                if (isSelected) {
                    drawRect(outline.copy(alpha = 0.08f), topLeft = rect.topLeft, size = rect.size)
                }
                drawRect(
                    color = outline.copy(alpha = if (isSelected) 1f else 0.55f),
                    topLeft = rect.topLeft,
                    size = rect.size,
                    style = Stroke(width = (if (isSelected) 1.5f else 1f) * density),
                )
            }
        }

        textElements.firstOrNull { it.id == selectedElementId }?.let { element ->
            displayRect(element)?.let { rect ->
                FontCard(
                    element = element,
                    tokenResolver = tokenResolver,
                    didCopy = didCopy,
                    onCopy = { summary ->
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        didCopy = true
                        copyCount += 1
                        summary
                    },
                    modifier = Modifier
                        .onSizeChanged { cardSize = it }
                        .offsetToCenter(
                            cardPosition(
                                elementRect = rect,
                                imageFrame = imageFrame,
                                cardSize = cardSize,
                                density = density,
                            ),
                        ),
                )
            }
        }

        if (isExtractionUnavailable) {
            UnavailableBanner(
                modifier = Modifier.offsetToCenter(
                    Offset(imageFrame.center.x, imageFrame.top + 28f * density),
                ),
            )
        }
    }
}

// MARK: - Font Card

@Composable
private fun FontCard(
    element: CapturedTextElement,
    tokenResolver: DesignTokenResolver?,
    didCopy: Boolean,
    onCopy: (String) -> String,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current

    fun tokenNames(font: FontIdentity): Pair<String?, String?> {
        if (tokenResolver == null) return null to null
        return tokenResolver.fontName(font) to font.color?.let { tokenResolver.colorName(it) }
    }

    GlassSurface(modifier = modifier.widthIn(max = 300.dp), shape = RoundedCornerShape(14.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f, fill = false)) {
                if (element.fonts.isEmpty()) {
                    Text(
                        "Font unavailable",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    for (font in element.fonts) {
                        val (fontToken, colorToken) = tokenNames(font)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            font.color?.let { color ->
                                ColorSwatch(color)
                            }
                            Text(
                                font.rowSummary(fontName = fontToken, colorName = colorToken),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                modifier = Modifier.padding(start = if (font.color != null) 6.dp else 0.dp),
                            )
                        }
                    }
                }
                Text(
                    "“${element.string}”",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }

            if (element.fonts.isNotEmpty()) {
                IconButton(
                    onClick = {
                        val summary = element.fonts.joinToString(" | ") { font ->
                            val (fontToken, colorToken) = tokenNames(font)
                            font.copySummary(fontName = fontToken, colorName = colorToken)
                        } + " — “${element.string.take(60)}”"
                        clipboard.setText(AnnotatedString(onCopy(summary)))
                    },
                    modifier = Modifier.size(26.dp),
                ) {
                    Icon(
                        if (didCopy) Icons.Default.Check else Icons.Default.ContentCopy,
                        contentDescription = "Copy Font Summary",
                        tint = if (didCopy) Color(0xFF34C759) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
    }
}

/** Rendered ink of a run; the ring keeps near-white swatches visible on glass. */
@Composable
private fun ColorSwatch(color: TextColor) {
    Box(
        modifier = Modifier
            .size(10.dp)
            .background(
                Color(color.red, color.green, color.blue, color.alpha),
                CircleShape,
            )
            .border(0.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f), CircleShape),
    )
}

/**
 * Float the card above the element's visible portion, keeping the whole card
 * inside the capture using its measured size, and flipping below the element
 * when there's no room above — the card never crops at an edge and never
 * covers the text it describes.
 */
private fun cardPosition(
    elementRect: Rect,
    imageFrame: Rect,
    cardSize: IntSize,
    density: Float,
): Offset {
    val cardSpacing = 12f * density
    val edgeMargin = 8f * density
    val estimated = Size(300f * density, 62f * density)
    val size = if (cardSize == IntSize.Zero) estimated else Size(cardSize.width.toFloat(), cardSize.height.toFloat())
    val halfWidth = size.width / 2f
    val halfHeight = size.height / 2f

    // A capture narrower than the card centers it horizontally.
    val minX = imageFrame.left + halfWidth + edgeMargin
    val maxX = imageFrame.right - halfWidth - edgeMargin
    val x = if (minX <= maxX) elementRect.center.x.coerceIn(minX, maxX) else imageFrame.center.x

    val topEdgeIfAbove = elementRect.top - cardSpacing - size.height
    val y = if (topEdgeIfAbove >= imageFrame.top + edgeMargin) {
        elementRect.top - cardSpacing - halfHeight
    } else {
        minOf(
            elementRect.bottom + cardSpacing + halfHeight,
            imageFrame.bottom - halfHeight - edgeMargin,
        )
    }
    return Offset(x, y)
}

// MARK: - Extraction Banner

@Composable
private fun UnavailableBanner(modifier: Modifier = Modifier) {
    GlassBar(modifier = modifier) {
        Icon(
            Icons.Default.Warning,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 14.dp).size(16.dp),
        )
        Text(
            "Font extraction isn't available on this Compose version",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 6.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        )
    }
}
