//
//  TextColor.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.typography

import androidx.annotation.ColorInt

/**
 * Resolved sRGB text color as drawn at capture time. Public as the
 * parameter of [DesignTokenResolver.colorName].
 */
data class TextColor(
    val red: Float,
    val green: Float,
    val blue: Float,
    val alpha: Float,
) {

    /**
     * Uppercase hex like "#1C1C1E", with an alpha pair appended only when
     * the color is translucent, e.g. "#3C3C4399". Components clamp into
     * sRGB range for the readout; the stored components stay exact, so the
     * swatch renders the true color.
     */
    val hexString: String
        get() {
            fun byte(value: Float): Int = (value.coerceIn(0f, 1f) * 255).toInt()
            val base = "#%02X%02X%02X".format(byte(red), byte(green), byte(blue))
            return if (alpha < 0.999f) base + "%02X".format(byte(alpha)) else base
        }

    companion object {
        /** Build from a packed ARGB color int as Android APIs report it. */
        fun fromArgb(@ColorInt argb: Int): TextColor = TextColor(
            red = ((argb shr 16) and 0xFF) / 255f,
            green = ((argb shr 8) and 0xFF) / 255f,
            blue = (argb and 0xFF) / 255f,
            alpha = ((argb shr 24) and 0xFF) / 255f,
        )
    }
}
