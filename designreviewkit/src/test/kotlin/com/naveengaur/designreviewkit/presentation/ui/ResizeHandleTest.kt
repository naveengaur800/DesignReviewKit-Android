//
//  ResizeHandleTest.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.presentation.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Test

class ResizeHandleTest {

    private val rect = Rect(100f, 100f, 200f, 160f)
    private val bounds = Rect(0f, 0f, 400f, 400f)

    @Test
    fun `handles locate on the rectangle outline`() {
        assertEquals(Offset(100f, 100f), ResizeHandle.TOP_LEFT.point(rect))
        assertEquals(Offset(150f, 100f), ResizeHandle.TOP.point(rect))
        assertEquals(Offset(200f, 130f), ResizeHandle.RIGHT.point(rect))
        assertEquals(Offset(150f, 160f), ResizeHandle.BOTTOM.point(rect))
        assertEquals(Offset(100f, 130f), ResizeHandle.LEFT.point(rect))
        assertEquals(Offset(200f, 160f), ResizeHandle.BOTTOM_RIGHT.point(rect))
    }

    @Test
    fun `corner drag moves both of its edges`() {
        val resized = ResizeHandle.BOTTOM_RIGHT.resizing(
            rect,
            translation = Offset(30f, 20f),
            minimumSide = 16f,
            bounds = bounds,
        )

        assertEquals(Rect(100f, 100f, 230f, 180f), resized)
    }

    @Test
    fun `edge drag moves only its edge`() {
        val resized = ResizeHandle.TOP.resizing(
            rect,
            translation = Offset(50f, -20f), // horizontal component must be ignored
            minimumSide = 16f,
            bounds = bounds,
        )

        assertEquals(Rect(100f, 80f, 200f, 160f), resized)
    }

    @Test
    fun `resize clamps at the minimum side instead of inverting`() {
        val resized = ResizeHandle.RIGHT.resizing(
            rect,
            translation = Offset(-200f, 0f),
            minimumSide = 16f,
            bounds = bounds,
        )

        assertEquals(116f, resized.right, 0.001f)
        assertEquals(16f, resized.width, 0.001f)
    }

    @Test
    fun `resize clamps to the bounds`() {
        val resized = ResizeHandle.BOTTOM_RIGHT.resizing(
            rect,
            translation = Offset(500f, 500f),
            minimumSide = 16f,
            bounds = bounds,
        )

        assertEquals(400f, resized.right, 0.001f)
        assertEquals(400f, resized.bottom, 0.001f)
    }

    @Test
    fun `rect from corners spans any drag direction`() {
        assertEquals(
            Rect(10f, 20f, 50f, 80f),
            rectFromCorners(Offset(50f, 20f), Offset(10f, 80f)),
        )
    }

    @Test
    fun `move clamps inside the bounds`() {
        val moved = rect.movedWithin(Offset(1_000f, -1_000f), bounds)

        assertEquals(Rect(300f, 0f, 400f, 60f), moved)
    }
}
