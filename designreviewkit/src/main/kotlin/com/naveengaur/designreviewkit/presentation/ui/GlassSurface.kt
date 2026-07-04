//
//  GlassSurface.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.presentation.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/*
 * The kit's floating-chrome look: translucent surfaces with a hairline border
 * and soft shadow, floating over the frozen capture. A RenderEffect blur
 * variant (API 31+) lands with the glass polish pass; this scrim version is
 * the universal fallback.
 */

/** Rounded glass container for floating controls and cards. */
@Composable
internal fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.border(
            width = 0.5.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
            shape = shape,
        ),
        shape = shape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        shadowElevation = 6.dp,
        content = content,
    )
}

/** Capsule glass bar holding a row of controls. */
@Composable
internal fun GlassBar(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    GlassSurface(modifier = modifier, shape = RoundedCornerShape(50)) {
        Row(verticalAlignment = Alignment.CenterVertically, content = content)
    }
}

/** Circular glass control container, the chrome-bar building block. */
@Composable
internal fun GlassCircle(
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.border(
            width = 0.5.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
            shape = CircleShape,
        ),
        shape = CircleShape,
        color = if (tint == Color.Unspecified) {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
        } else {
            tint
        },
        shadowElevation = 4.dp,
        content = content,
    )
}
