//
//  TextPaginator.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.pdf

import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.geometry.Size
import kotlin.math.max

/**
 * Split text into chunks that fit the first page's comment column, then
 * full-width continuation pages, using [StaticLayout]'s line metrics.
 */
internal object TextPaginator {

    /** Build the layout every page of the report draws comments with. */
    fun layout(text: CharSequence, paint: TextPaint, width: Int): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, max(width, 1))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(4f, 1f)
            .setIncludePad(false)
            .build()

    /**
     * Split [text] at line boundaries so each chunk's laid-out height fits its
     * page: the first chunk in [firstSize], the rest in [continuationSize].
     */
    fun paginate(text: String, paint: TextPaint, firstSize: Size, continuationSize: Size): List<String> {
        if (text.isEmpty()) return listOf(text)

        val chunks = mutableListOf<String>()
        var remaining = text
        var frameSize = firstSize

        while (remaining.isNotEmpty()) {
            val layout = layout(remaining, paint, frameSize.width.toInt())
            val lastFittingLine = lastLineFitting(layout, frameSize.height)
            if (lastFittingLine < 0) break

            val chunkEnd = layout.getLineEnd(lastFittingLine)
            chunks.add(remaining.substring(0, chunkEnd))
            remaining = remaining.substring(chunkEnd)
            frameSize = continuationSize
        }

        return chunks.ifEmpty { listOf(text) }
    }

    /** Index of the last line whose bottom fits within [height], or -1. */
    private fun lastLineFitting(layout: StaticLayout, height: Float): Int {
        for (line in layout.lineCount - 1 downTo 0) {
            if (layout.getLineBottom(line) <= height) return line
        }
        return -1
    }
}
