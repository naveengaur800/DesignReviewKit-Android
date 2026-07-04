//
//  Severity.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.model

import androidx.compose.ui.graphics.Color

/** Issue severity attached to every annotation's commentary. */
internal enum class Severity {
    LOW,
    MEDIUM,
    HIGH;

    /** Human-readable name shown in pickers, chips, and the PDF report. */
    val displayName: String
        get() = when (this) {
            LOW -> "Low"
            MEDIUM -> "Medium"
            HIGH -> "High"
        }

    /** Tint used for annotation strokes, number badges, and severity chips. */
    val color: Color
        get() = Color(pdfColor)

    /**
     * Light-resolved ARGB used on the PDF page, where a dark-themed device
     * must not tint the white page. Doubles as the canvas tint source so the
     * report and the canvas agree.
     */
    val pdfColor: Long
        get() = when (this) {
            LOW -> 0xFFFFCC00
            MEDIUM -> 0xFFFF9500
            HIGH -> 0xFFFF3B30
        }

    companion object {
        /** Order severities appear in report summaries: most severe first. */
        val reportOrder: List<Severity> = listOf(HIGH, MEDIUM, LOW)
    }
}
