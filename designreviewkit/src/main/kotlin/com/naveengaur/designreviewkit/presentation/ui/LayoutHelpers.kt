//
//  LayoutHelpers.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.presentation.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt

/** Position a composable so its center lands on [position] within the parent Box. */
internal fun Modifier.offsetToCenter(position: Offset): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(0, 0) {
            placeable.place(
                IntOffset(
                    (position.x - placeable.width / 2f).roundToInt(),
                    (position.y - placeable.height / 2f).roundToInt(),
                ),
            )
        }
    }
