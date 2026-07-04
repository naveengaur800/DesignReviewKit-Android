//
//  DemoDesignTokens.kt
//  DesignReviewKit Demo
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.demo

import com.naveengaur.designreviewkit.typography.DesignTokenResolver
import com.naveengaur.designreviewkit.typography.FontIdentity
import com.naveengaur.designreviewkit.typography.TextColor

/**
 * Demo design-token table: map the showcase screen's rendered values to
 * token names, demonstrating the kit's [DesignTokenResolver] hook.
 * Unmapped values fall back to raw readings (face, size, hex) in the card.
 */
object DemoDesignTokens : DesignTokenResolver {

    override fun colorName(color: TextColor): String? = when (color.hexString) {
        "#0088FF" -> "brandBlue"
        "#8F4C38" -> "accentClay"
        else -> null
    }

    override fun fontName(font: FontIdentity): String? = when {
        font.faceName == "cursive" && font.sizeSp == 15f -> "linkS"
        else -> null
    }
}
