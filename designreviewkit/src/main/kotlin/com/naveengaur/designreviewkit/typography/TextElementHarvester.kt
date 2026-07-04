//
//  TextElementHarvester.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.typography

import android.graphics.Typeface
import android.text.Spanned
import android.text.TextPaint
import android.text.style.CharacterStyle
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.GenericFontFamily
import androidx.compose.ui.text.font.ResourceFont
import com.naveengaur.designreviewkit.capture.ComposeSemanticsAccess
import com.naveengaur.designreviewkit.geometry.normalizedIn
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Collect on-screen text elements with their resolved typography at capture
 * time, pairing the TextView tier with the Compose semantics tier.
 */
internal object TextElementHarvester {

    /** Text capture output for one screen. */
    data class Capture(
        val elements: List<CapturedTextElement>,
        /**
         * Whether Compose drew content this capture couldn't resolve text for —
         * the semantics-based extraction recovered nothing on this Compose version.
         */
        val fontExtractionUnavailable: Boolean,
    )

    /** Plenty for any real screen while bounding session memory. */
    private const val MAXIMUM_TEXT_ELEMENT_COUNT = 300
    private const val MAXIMUM_WALK_DEPTH = 50
    private const val MINIMUM_ELEMENT_SIDE = 1f

    /**
     * Capture the window's text elements in unit coordinates.
     *
     * @param resolveResourceName Map a font resource id to its entry name
     *   (e.g. `inter_bold`); `null` readings fall back to the family name.
     */
    fun harvest(
        rootView: View,
        density: Float,
        fontScale: Float,
        resolveResourceName: (Int) -> String? = { null },
    ): Capture {
        val windowBounds = Rect(0f, 0f, rootView.width.toFloat(), rootView.height.toFloat())
        if (windowBounds.width <= 0f || windowBounds.height <= 0f) {
            return Capture(elements = emptyList(), fontExtractionUnavailable = false)
        }

        val rawElements = mutableListOf<RawTextElement>()
        var composeRootSeen = false
        var composeTextCount = 0

        fun walk(view: View, depth: Int) {
            if (depth >= MAXIMUM_WALK_DEPTH) return
            if (view.visibility != View.VISIBLE || view.alpha <= 0.01f) return

            if (ComposeSemanticsAccess.isComposeRoot(view)) {
                composeRootSeen = true
                for (node in ComposeSemanticsAccess.semanticsNodes(view)) {
                    val raw = composeTextElement(node, resolveResourceName) ?: continue
                    rawElements.add(raw)
                    composeTextCount += 1
                }
                // Fall through: AndroidView interop hosts classic views as
                // children of the Compose root — they still need the View tier.
            } else if (view is TextView && !view.text.isNullOrEmpty()) {
                rawElements.add(textViewElement(view, density, fontScale))
            }

            if (view is ViewGroup) {
                for (index in 0 until view.childCount) {
                    walk(view.getChildAt(index), depth + 1)
                }
            }
        }
        walk(rootView, depth = 0)

        // Canary: Compose rendered but extraction recovered no text — typography
        // mode shows one explanatory banner instead of N empty cards. A genuinely
        // text-free Compose screen also trips this; harmless, as the banner only
        // appears in typography mode where there is nothing to inspect anyway.
        val fontExtractionUnavailable = composeRootSeen && composeTextCount == 0

        val elements = mutableListOf<CapturedTextElement>()
        val seenKeys = mutableSetOf<String>()
        for (raw in rawElements) {
            if (elements.size >= MAXIMUM_TEXT_ELEMENT_COUNT) break
            if (!raw.frame.overlaps(windowBounds)) continue
            if (raw.frame.width < MINIMUM_ELEMENT_SIDE || raw.frame.height < MINIMUM_ELEMENT_SIDE) continue
            if (raw.string.isBlank()) continue

            val key = "${raw.frame.left.roundToInt()}|${raw.frame.top.roundToInt()}|" +
                "${raw.frame.width.roundToInt()}|${raw.frame.height.roundToInt()}|${raw.string}"
            if (!seenKeys.add(key)) continue

            elements.add(
                CapturedTextElement(
                    id = UUID.randomUUID(),
                    normalizedRect = raw.frame.normalizedIn(windowBounds),
                    string = raw.string,
                    fonts = raw.fonts,
                ),
            )
        }

        return Capture(elements = elements, fontExtractionUnavailable = fontExtractionUnavailable)
    }

    private data class RawTextElement(
        val frame: Rect,
        val string: String,
        val fonts: List<FontIdentity>,
    )

    // MARK: - TextView Tier

    private fun textViewElement(textView: TextView, density: Float, fontScale: Float): RawTextElement {
        val location = IntArray(2)
        textView.getLocationInWindow(location)
        val frame = Rect(
            location[0].toFloat(),
            location[1].toFloat(),
            location[0] + textView.width.toFloat(),
            location[1] + textView.height.toFloat(),
        )
        return RawTextElement(
            frame = frame,
            string = textView.text.toString(),
            fonts = fontIdentities(textView, density, fontScale),
        )
    }

    /**
     * Read the view's per-run typography by replaying each run's spans onto a
     * copy of its paint — one mechanism for every span type — falling back to
     * the view's plain font and color.
     */
    private fun fontIdentities(textView: TextView, density: Float, fontScale: Float): List<FontIdentity> {
        val text = textView.text
        val scaledDensity = density * fontScale

        fun identity(paint: TextPaint): FontIdentity {
            val typeface = paint.typeface ?: Typeface.DEFAULT
            return FontIdentity(
                faceName = faceName(typeface),
                familyName = familyName(typeface),
                sizeSp = paint.textSize / scaledDensity,
                weight = typeface.weight.takeIf { it > 0 },
                isItalic = typeface.isItalic,
                color = TextColor.fromArgb(paint.color),
            )
        }

        // TextPaint.set(TextPaint) carries the density field — dip-based spans
        // multiply by it, and the Paint copy constructor silently drops it.
        fun paintCopy() = TextPaint().apply {
            set(textView.paint)
            color = textView.currentTextColor
        }

        if (text !is Spanned) return listOf(identity(paintCopy()))

        val identities = mutableListOf<FontIdentity>()
        var runStart = 0
        while (runStart < text.length) {
            val runEnd = text.nextSpanTransition(runStart, text.length, CharacterStyle::class.java)
            val paint = paintCopy()
            for (span in text.getSpans(runStart, runEnd, CharacterStyle::class.java)) {
                span.updateDrawState(paint)
            }
            val runIdentity = identity(paint)
            if (runIdentity !in identities) identities.add(runIdentity)
            runStart = runEnd
        }
        return identities.ifEmpty { listOf(identity(paintCopy())) }
    }

    /**
     * Best-effort face reading for a [Typeface] — Android exposes no public
     * face name, so system faces degrade to a family-class guess.
     */
    private fun faceName(typeface: Typeface): String = when {
        typeface == Typeface.MONOSPACE -> "monospace"
        typeface == Typeface.SERIF -> "serif"
        else -> "sans-serif"
    }

    private fun familyName(typeface: Typeface): String = faceName(typeface)

    // MARK: - Compose Tier

    /** Resolve a semantics node's rendered text and per-run typography, or `null` for non-text nodes. */
    private fun composeTextElement(
        node: androidx.compose.ui.semantics.SemanticsNode,
        resolveResourceName: (Int) -> String?,
    ): RawTextElement? {
        val config = node.config
        if (config.getOrNull(SemanticsProperties.Text).isNullOrEmpty() &&
            config.getOrNull(SemanticsProperties.EditableText) == null
        ) {
            return null
        }

        val layout = runCatching {
            val results = mutableListOf<TextLayoutResult>()
            val invoked = config.getOrNull(SemanticsActions.GetTextLayoutResult)
                ?.action?.invoke(results) ?: false
            if (invoked) results.firstOrNull() else null
        }.getOrNull()

        val bounds = node.boundsInWindow
        val frame = Rect(bounds.left, bounds.top, bounds.right, bounds.bottom)

        if (layout == null) {
            val string = config.getOrNull(SemanticsProperties.Text)
                ?.joinToString(" ") { it.text }
                ?: config.getOrNull(SemanticsProperties.EditableText)?.text
                ?: return null
            return RawTextElement(frame = frame, string = string, fonts = emptyList())
        }

        val annotated = layout.layoutInput.text
        val baseStyle = layout.layoutInput.style

        val identities = mutableListOf<FontIdentity>()
        fun appendIdentity(style: TextStyle, span: SpanStyle?) {
            val fontSize = span?.fontSize?.takeIf { it.isSp } ?: style.fontSize.takeIf { it.isSp }
            // No resolvable size means no meaningful reading; the element still
            // lists, and the card explains "Font unavailable".
            if (fontSize == null) return
            val fontFamily = span?.fontFamily ?: style.fontFamily
            val weight = (span?.fontWeight ?: style.fontWeight)?.weight
            val isItalic = (span?.fontStyle ?: style.fontStyle) == FontStyle.Italic
            val rawColor = span?.color?.takeIf { it.isSpecified } ?: style.color
            val identity = FontIdentity(
                faceName = fontFamilyName(fontFamily, resolveResourceName),
                familyName = fontFamilyName(fontFamily, resolveResourceName),
                sizeSp = fontSize.value,
                weight = weight,
                isItalic = isItalic,
                // Compose text drawn through a color producer reports no color;
                // the card omits the swatch rather than guessing.
                color = rawColor.takeIf { it.isSpecified }?.let {
                    TextColor(it.red, it.green, it.blue, it.alpha)
                },
            )
            if (identity !in identities) identities.add(identity)
        }

        appendIdentity(baseStyle, span = null)
        for (range in annotated.spanStyles) {
            appendIdentity(baseStyle, span = range.item)
        }

        return RawTextElement(frame = frame, string = annotated.text, fonts = identities)
    }

    /**
     * Designer-facing family reading: font resources resolve to their entry
     * name; system families keep their generic name.
     */
    private fun fontFamilyName(family: FontFamily?, resolveResourceName: (Int) -> String?): String =
        when (family) {
            null, FontFamily.Default -> "sans-serif"
            is GenericFontFamily -> family.name
            is FontListFontFamily ->
                (family.fonts.firstOrNull() as? ResourceFont)?.let { resolveResourceName(it.resId) }
                    ?: "custom"
            else -> family.toString()
        }
}
