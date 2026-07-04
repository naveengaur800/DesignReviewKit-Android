//
//  CapturedTextElement.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.typography

import androidx.compose.ui.geometry.Rect
import java.util.UUID

/** One rendered text element captured with the screen, for typography mode. */
internal data class CapturedTextElement(
    val id: UUID,

    /** Frame in unit coordinates relative to the capture. */
    val normalizedRect: Rect,

    /** The string as rendered at capture time. */
    val string: String,

    /**
     * Resolved fonts, one per distinct styled run in run order.
     * Empty when the element was detected but its font couldn't be extracted.
     */
    val fonts: List<FontIdentity>,
)
