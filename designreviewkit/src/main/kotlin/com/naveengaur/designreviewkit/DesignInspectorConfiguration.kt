//
//  DesignInspectorConfiguration.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit

import com.naveengaur.designreviewkit.typography.DesignTokenResolver

/** Host-supplied behavior switches for [DesignInspector]. */
class DesignInspectorConfiguration(
    /** Master switch — hosts that gate the tool at runtime (feature flag) set this once. */
    val isEnabled: Boolean = true,

    /**
     * Map typography-mode readings to the host's design-token names;
     * `null` shows raw readings (face, size, hex) everywhere.
     */
    val tokenResolver: DesignTokenResolver? = null,
)
