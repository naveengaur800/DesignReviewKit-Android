//
//  PdfReportGenerator.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.naveengaur.designreviewkit.geometry.aspectFitRect
import com.naveengaur.designreviewkit.geometry.clampedTo
import com.naveengaur.designreviewkit.geometry.denormalizedIn
import com.naveengaur.designreviewkit.model.CapturedScreen
import com.naveengaur.designreviewkit.model.DeviceMetadata
import com.naveengaur.designreviewkit.model.ReviewSession
import com.naveengaur.designreviewkit.model.Severity
import com.naveengaur.designreviewkit.presentation.ReportGenerating
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Render a review session into a landscape A4 PDF report.
 *
 * Document structure: a cover page with session metadata and severity counts,
 * then one page per issue — full screenshot on the left with this issue's rectangle
 * at full strength and siblings ghosted, commentary on the right. Long comments
 * continue on follow-on pages. Rectangles and badges are drawn vectorially from
 * stored geometry so they stay crisp at any zoom.
 */
internal class PdfReportGenerator(private val context: Context) : ReportGenerating {

    // MARK: - Layout (PDF points: 1/72 inch — landscape A4)

    private object PdfLayout {
        val pageRect = Rect(0f, 0f, 842f, 595f)
        const val MARGIN = 36f
        const val HEADER_HEIGHT = 48f
        const val FOOTER_HEIGHT = 26f
        const val COLUMN_GAP = 24f

        /** Fraction of the content width given to the screenshot column. */
        const val IMAGE_COLUMN_FRACTION = 0.45f
        const val META_ROW_HEIGHT = 22f
        const val GHOST_ALPHA = 0.25f

        val contentRect = Rect(
            MARGIN, MARGIN,
            pageRect.width - MARGIN, pageRect.height - MARGIN,
        )

        val bodyRect = Rect(
            contentRect.left,
            contentRect.top + HEADER_HEIGHT,
            contentRect.right,
            contentRect.bottom - FOOTER_HEIGHT,
        )

        val imageColumnRect = Rect(
            bodyRect.left,
            bodyRect.top,
            bodyRect.left + bodyRect.width * IMAGE_COLUMN_FRACTION - COLUMN_GAP / 2f,
            bodyRect.bottom,
        )

        val commentColumnRect = Rect(
            imageColumnRect.right + COLUMN_GAP,
            bodyRect.top,
            bodyRect.right,
            bodyRect.bottom,
        )
    }

    private sealed interface PageSpec {
        data object Cover : PageSpec
        data class Issue(
            val issue: ReviewSession.NumberedIssue,
            val textChunk: String,
            val isContinuation: Boolean,
        ) : PageSpec
    }

    // MARK: - Generation

    /** Render the session into a cache-directory PDF file and return it. */
    override suspend fun generateReport(session: ReviewSession): File = withContext(Dispatchers.Default) {
        require(session.issueCount > 0) { "Cannot generate a report for an empty session" }

        val issues = session.numberedIssues
        // One pass over the numbering; per-annotation lookups while drawing would be O(n²).
        val issueNumbers = issues.associate { it.annotation.id to it.number }
        val images = decodeImages(session, issues)
        val pages = buildPageSpecs(issues)
        val file = reportFile(session)

        val document = PdfDocument()
        try {
            for ((index, page) in pages.withIndex()) {
                val pageInfo = PdfDocument.PageInfo.Builder(
                    PdfLayout.pageRect.width.toInt(),
                    PdfLayout.pageRect.height.toInt(),
                    index + 1,
                ).create()
                val pdfPage = document.startPage(pageInfo)
                val canvas = pdfPage.canvas
                when (page) {
                    is PageSpec.Cover -> drawCoverPage(canvas, session)
                    is PageSpec.Issue -> drawIssuePage(canvas, page, session, images, issueNumbers)
                }
                drawFooter(canvas, session, pageNumber = index + 1, totalPages = pages.size)
                document.finishPage(pdfPage)
            }
            file.outputStream().use { document.writeTo(it) }
        } finally {
            document.close()
            images.values.forEach { it.recycle() }
        }
        file
    }

    // MARK: - Page Building

    private fun buildPageSpecs(issues: List<ReviewSession.NumberedIssue>): List<PageSpec> {
        val pages = mutableListOf<PageSpec>(PageSpec.Cover)

        val firstPageTextSize = Size(
            PdfLayout.commentColumnRect.width,
            PdfLayout.commentColumnRect.height - PdfLayout.META_ROW_HEIGHT,
        )
        val continuationTextSize = Size(PdfLayout.bodyRect.width, PdfLayout.bodyRect.height)

        for (issue in issues) {
            val chunks = TextPaginator.paginate(
                text = issue.annotation.comment,
                paint = commentPaint(),
                firstSize = firstPageTextSize,
                continuationSize = continuationTextSize,
            )
            for ((chunkIndex, chunk) in chunks.withIndex()) {
                pages.add(
                    PageSpec.Issue(
                        issue = issue,
                        textChunk = chunk,
                        isContinuation = chunkIndex > 0,
                    ),
                )
            }
        }

        return pages
    }

    private fun decodeImages(
        session: ReviewSession,
        issues: List<ReviewSession.NumberedIssue>,
    ): Map<UUID, Bitmap> {
        val screenIdsWithIssues = issues.map { it.screenId }.toSet()
        return session.screens
            .filter { it.id in screenIdsWithIssues }
            .associate { screen ->
                val bitmap = BitmapFactory.decodeByteArray(screen.imageData, 0, screen.imageData.size)
                    ?: error("Couldn't decode a captured screen")
                screen.id to bitmap
            }
    }

    // MARK: - Cover Page

    private fun drawCoverPage(canvas: Canvas, session: ReviewSession) {
        val content = PdfLayout.contentRect
        var cursorY = content.top + 40f

        cursorY += drawText(canvas, "Design Review", content.left, cursorY, textPaint(34f, Typeface.BOLD, Color.BLACK)) + 6f
        cursorY += drawText(canvas, session.appMetadata.name, content.left, cursorY, textPaint(21f, Typeface.BOLD, Color.DKGRAY)) + 4f
        cursorY += drawText(canvas, sessionDateString(session.startedAt), content.left, cursorY, textPaint(13f, Typeface.NORMAL, Color.GRAY)) + 36f

        val metadataRows = listOf(
            "Version" to "${session.appMetadata.version} (${session.appMetadata.build})",
            "Device" to session.deviceMetadata.model,
            "System" to session.deviceMetadata.system,
            "Screen" to screenSizeString(session.deviceMetadata),
        )
        for ((label, value) in metadataRows) {
            drawText(canvas, label, content.left, cursorY, textPaint(12f, Typeface.BOLD, Color.GRAY))
            drawText(canvas, value, content.left + 110f, cursorY, textPaint(12f, Typeface.NORMAL, Color.BLACK))
            cursorY += 22f
        }
        cursorY += 30f

        val screenCount = session.screens.count { it.annotations.isNotEmpty() }
        val screenWord = if (screenCount == 1) "screen" else "screens"
        val issueWord = if (session.issueCount == 1) "issue" else "issues"
        cursorY += drawText(
            canvas,
            "${session.issueCount} $issueWord across $screenCount $screenWord",
            content.left,
            cursorY,
            textPaint(17f, Typeface.BOLD, Color.BLACK),
        ) + 14f

        var chipX = content.left
        for (severity in Severity.reportOrder) {
            val count = session.count(severity)
            if (count == 0) continue
            val chipRect = drawChip(
                canvas,
                text = "$count ${severity.displayName}",
                color = severity.pdfColor.toInt(),
                topLeftX = chipX,
                topLeftY = cursorY,
            )
            chipX = chipRect.right + 10f
        }
    }

    // MARK: - Issue Page

    private fun drawIssuePage(
        canvas: Canvas,
        spec: PageSpec.Issue,
        session: ReviewSession,
        images: Map<UUID, Bitmap>,
        issueNumbers: Map<UUID, Int>,
    ) {
        val issue = spec.issue
        val content = PdfLayout.contentRect

        var headerTitle = "Issue #${issue.number} · Screen ${issue.screenIndex + 1}"
        if (spec.isContinuation) headerTitle += " · continued"
        drawText(canvas, headerTitle, content.left, content.top + 8f, textPaint(20f, Typeface.BOLD, Color.BLACK))
        drawChip(
            canvas,
            text = issue.annotation.severity.displayName.uppercase(),
            color = issue.annotation.severity.pdfColor.toInt(),
            topRightX = content.right,
            topLeftY = content.top + 10f,
        )

        if (spec.isContinuation) {
            drawCommentChunk(canvas, spec.textChunk, PdfLayout.bodyRect)
            return
        }

        val screen = session.screens.firstOrNull { it.id == issue.screenId }
        val image = images[issue.screenId]
        if (screen != null && image != null) {
            drawScreenshot(canvas, image, screen, issue.annotation.id, issueNumbers)
        }

        val commentColumn = PdfLayout.commentColumnRect
        drawText(
            canvas,
            "Captured ${captureTimeString(issue, session)}",
            commentColumn.left,
            commentColumn.top,
            textPaint(11f, Typeface.NORMAL, Color.GRAY),
        )
        drawCommentChunk(
            canvas,
            spec.textChunk,
            Rect(
                commentColumn.left,
                commentColumn.top + PdfLayout.META_ROW_HEIGHT,
                commentColumn.right,
                commentColumn.bottom,
            ),
        )
    }

    private fun drawCommentChunk(canvas: Canvas, chunk: String, frame: Rect) {
        val layout = TextPaginator.layout(chunk, commentPaint(), frame.width.toInt())
        canvas.save()
        canvas.translate(frame.left, frame.top)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawScreenshot(
        canvas: Canvas,
        image: Bitmap,
        screen: CapturedScreen,
        focusedAnnotationId: UUID,
        issueNumbers: Map<UUID, Int>,
    ) {
        val imageRect = aspectFitRect(screen.imageSizeDp, PdfLayout.imageColumnRect)
        canvas.drawBitmap(
            image,
            null,
            RectF(imageRect.left, imageRect.top, imageRect.right, imageRect.bottom),
            Paint(Paint.FILTER_BITMAP_FLAG),
        )

        for (annotation in screen.annotations) {
            val isFocused = annotation.id == focusedAnnotationId
            val alpha = if (isFocused) 1f else PdfLayout.GHOST_ALPHA
            val rect = annotation.normalizedRect.denormalizedIn(imageRect)
            val color = annotation.severity.pdfColor.toInt()
            val rectF = RectF(rect.left, rect.top, rect.right, rect.bottom)

            canvas.drawRoundRect(
                rectF, 3f, 3f,
                fillPaint(color, alpha * 0.08f),
            )
            canvas.drawRoundRect(
                rectF, 3f, 3f,
                strokePaint(color, alpha, width = if (isFocused) 1.8f else 1.2f),
            )

            issueNumbers[annotation.id]?.let { number ->
                drawBadge(canvas, number, color, alpha, corner = rect.topLeft, bounds = imageRect)
            }
        }
    }

    private fun drawBadge(
        canvas: Canvas,
        number: Int,
        color: Int,
        alpha: Float,
        corner: androidx.compose.ui.geometry.Offset,
        bounds: Rect,
    ) {
        val diameter = 16f
        val radius = diameter / 2f
        val center = corner.clampedTo(
            Rect(bounds.left + radius, bounds.top + radius, bounds.right - radius, bounds.bottom - radius),
        )

        canvas.drawCircle(center.x, center.y, radius, fillPaint(color, alpha))

        val paint = textPaint(9f, Typeface.BOLD, Color.WHITE).apply {
            this.alpha = (alpha * 255).toInt()
        }
        val text = number.toString()
        val textWidth = paint.measureText(text)
        val textHeight = paint.descent() - paint.ascent()
        canvas.drawText(
            text,
            center.x - textWidth / 2f,
            center.y - textHeight / 2f - paint.ascent(),
            paint,
        )
    }

    // MARK: - Footer

    private fun drawFooter(canvas: Canvas, session: ReviewSession, pageNumber: Int, totalPages: Int) {
        val paint = textPaint(9f, Typeface.NORMAL, Color.GRAY)
        val text = "${session.appMetadata.name} — Design Review · Page $pageNumber of $totalPages"
        val width = paint.measureText(text)
        canvas.drawText(
            text,
            PdfLayout.pageRect.center.x - width / 2f,
            PdfLayout.pageRect.bottom - PdfLayout.MARGIN + 10f - paint.ascent(),
            paint,
        )
    }

    // MARK: - Drawing Helpers

    /** Draw single-line text with its top at [y] and return the line height. */
    private fun drawText(canvas: Canvas, text: String, x: Float, y: Float, paint: TextPaint): Float {
        canvas.drawText(text, x, y - paint.ascent(), paint)
        return paint.descent() - paint.ascent()
    }

    private fun drawChip(
        canvas: Canvas,
        text: String,
        color: Int,
        topLeftY: Float,
        topLeftX: Float? = null,
        topRightX: Float? = null,
    ): Rect {
        val paint = textPaint(11f, Typeface.BOLD, Color.WHITE)
        val textWidth = paint.measureText(text)
        val textHeight = paint.descent() - paint.ascent()
        val chipWidth = textWidth + 18f
        val chipHeight = textHeight + 8f
        val left = topLeftX ?: ((topRightX ?: 0f) - chipWidth)

        val chip = Rect(left, topLeftY, left + chipWidth, topLeftY + chipHeight)
        canvas.drawRoundRect(
            RectF(chip.left, chip.top, chip.right, chip.bottom),
            chipHeight / 2f, chipHeight / 2f,
            fillPaint(color, 1f),
        )
        canvas.drawText(text, chip.left + 9f, chip.top + 4f - paint.ascent(), paint)
        return chip
    }

    private fun textPaint(size: Float, style: Int, color: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.textSize = size
        this.typeface = Typeface.create(Typeface.SANS_SERIF, style)
        this.color = color
    }

    private fun commentPaint() = textPaint(13f, Typeface.NORMAL, Color.rgb(38, 38, 38))

    private fun fillPaint(color: Int, alpha: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        this.alpha = (alpha * 255).toInt()
        style = Paint.Style.FILL
    }

    private fun strokePaint(color: Int, alpha: Float, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        this.alpha = (alpha * 255).toInt()
        style = Paint.Style.STROKE
        strokeWidth = width
    }

    // MARK: - Formatting

    private fun sessionDateString(instant: Instant): String =
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.LONG, FormatStyle.SHORT)
            .withZone(ZoneId.systemDefault())
            .format(instant)

    private fun captureTimeString(issue: ReviewSession.NumberedIssue, session: ReviewSession): String {
        val screen = session.screens.firstOrNull { it.id == issue.screenId } ?: return "—"
        return DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
            .withZone(ZoneId.systemDefault())
            .format(screen.capturedAt)
    }

    private fun screenSizeString(metadata: DeviceMetadata): String {
        val width = metadata.screenSizeDp.width.toInt()
        val height = metadata.screenSizeDp.height.toInt()
        return "$width × $height dp @${"%.2f".format(metadata.density)}x"
    }

    private fun reportFile(session: ReviewSession): File {
        val timestamp = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm")
            .withZone(ZoneId.systemDefault())
            .format(Instant.now())
        val sanitizedAppName = session.appMetadata.name
            .split(Regex("[^A-Za-z0-9]+"))
            .filter { it.isNotEmpty() }
            .joinToString("-")

        val directory = File(context.cacheDir, "design_reports").apply { mkdirs() }
        return File(directory, "DesignReview-$sanitizedAppName-$timestamp.pdf")
    }
}
