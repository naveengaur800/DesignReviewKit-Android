//
//  FontIdentity.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.typography

/**
 * A resolved font as it was actually drawn: face, family, size, and ink after
 * style resolution. Public as the parameter of [DesignTokenResolver.fontName].
 *
 * Hosts construct these directly to unit-test their [DesignTokenResolver]
 * implementations.
 */
data class FontIdentity(
    /**
     * Best-effort face name: a font resource entry like `inter_bold`, a
     * system family like `sans-serif-medium`, or a downloadable-font family
     * name. Classic-View text falls back to a family-class reading — Android
     * exposes no public face name on a [android.graphics.Typeface].
     */
    val faceName: String,

    val familyName: String,

    /** Text size in sp as rendered (px ÷ (density × fontScale)). */
    val sizeSp: Float,

    /** Android font weight 100–900 when known, `null` otherwise. */
    val weight: Int?,

    val isItalic: Boolean,

    /**
     * Flat fill color of the run as rendered; `null` when none was recorded.
     * Compose text drawn through a color producer (e.g. `LocalContentColor`)
     * reports no color rather than a guess.
     */
    val color: TextColor?,
) {

    /**
     * Face name in designer language: resource entries like `inter_bold`
     * read as "Inter Bold"; system family names stay verbatim because their
     * concrete face is device-dependent.
     */
    val displayName: String
        get() = when {
            faceName.contains('_') ->
                faceName.split('_')
                    .filter { it.isNotEmpty() }
                    .joinToString(" ") { part -> part.replaceFirstChar { it.uppercaseChar() } }
            else -> faceName
        }

    /**
     * Compose the card row, substituting host token names when resolved:
     * a font name replaces the face-and-size reading, a color name replaces
     * the hex — e.g. "headingM · brandBlue".
     */
    internal fun rowSummary(fontName: String?, colorName: String?): String {
        val parts = mutableListOf(fontName ?: faceAndSize)
        color?.let { parts.add(colorName ?: it.hexString) }
        return parts.joinToString(" · ")
    }

    /**
     * Compose the copy line, keeping raw readings beside token names for
     * precision — e.g. "headingM (Inter Bold · 19sp) · brandBlue (#0088FF)".
     */
    internal fun copySummary(fontName: String?, colorName: String?): String {
        val parts = mutableListOf(
            fontName?.let { "$it ($faceAndSize)" } ?: faceAndSize
        )
        color?.let { c -> parts.add(colorName?.let { "$it (${c.hexString})" } ?: c.hexString) }
        return parts.joinToString(" · ")
    }

    private val faceAndSize: String
        get() = "$displayName · $formattedSize"

    private val formattedSize: String
        get() = if (sizeSp == sizeSp.toInt().toFloat()) {
            "${sizeSp.toInt()}sp"
        } else {
            "%.1fsp".format(sizeSp)
        }

    /**
     * Copy with [fallback] substituted when the run recorded no color —
     * TextView runs without an explicit span color render with the view's color.
     */
    internal fun fillingMissingColor(fallback: TextColor?): FontIdentity =
        if (color != null) this else copy(color = fallback)
}
