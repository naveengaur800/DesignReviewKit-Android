//
//  DesignTokenResolver.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.typography

/**
 * Map resolved rendering values to the host's design-system names.
 *
 * Supply a resolver through [com.naveengaur.designreviewkit.DesignInspectorConfiguration.tokenResolver]
 * and typography mode shows your token names in place of raw readings:
 * `headingM · brandBlue` instead of `Inter Bold · 19sp · #0088FF`.
 * The copy affordance keeps both forms for precision.
 *
 * Implement only the mappings you have — every method defaults to `null`,
 * which falls back to the raw reading for that value.
 */
interface DesignTokenResolver {

    /**
     * @return The host's name for a rendered text color
     *   (e.g. `#0088FF` → "brandBlue"), or `null` when it matches no token.
     */
    fun colorName(color: TextColor): String? = null

    /**
     * @return The host's name for a rendered font
     *   (e.g. `Inter Bold · 19sp` → "headingM"), or `null` when it
     *   matches no token.
     */
    fun fontName(font: FontIdentity): String? = null
}
