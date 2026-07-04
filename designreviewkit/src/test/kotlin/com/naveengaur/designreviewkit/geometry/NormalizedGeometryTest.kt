//
//  NormalizedGeometryTest.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.geometry

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Test

class NormalizedGeometryTest {

    @Test
    fun `normalize then denormalize round-trips`() {
        val frame = Rect(50f, 100f, 450f, 900f)
        val rect = Rect(90f, 300f, 250f, 500f)

        val roundTripped = rect.normalizedIn(frame).denormalizedIn(frame)

        assertEquals(rect.left, roundTripped.left, 0.001f)
        assertEquals(rect.top, roundTripped.top, 0.001f)
        assertEquals(rect.right, roundTripped.right, 0.001f)
        assertEquals(rect.bottom, roundTripped.bottom, 0.001f)
    }

    @Test
    fun `normalize maps frame corners to unit corners`() {
        val frame = Rect(10f, 20f, 210f, 420f)

        val normalized = frame.normalizedIn(frame)

        assertEquals(Rect(0f, 0f, 1f, 1f), normalized)
    }

    @Test
    fun `normalize against zero-size frame returns zero`() {
        val rect = Rect(0f, 0f, 100f, 100f)

        assertEquals(Rect.Zero, rect.normalizedIn(Rect(0f, 0f, 0f, 0f)))
        assertEquals(Rect.Zero, rect.normalizedIn(Rect(5f, 5f, 105f, 5f)))
    }

    @Test
    fun `aspectFit centers a wide image in a tall container`() {
        val container = Rect(0f, 0f, 100f, 200f)

        val fitted = aspectFitRect(Size(200f, 100f), container)

        assertEquals(Rect(0f, 75f, 100f, 125f), fitted)
    }

    @Test
    fun `aspectFit centers a tall image in a wide container`() {
        val container = Rect(0f, 0f, 200f, 100f)

        val fitted = aspectFitRect(Size(100f, 200f), container)

        assertEquals(Rect(75f, 0f, 125f, 100f), fitted)
    }

    @Test
    fun `aspectFit with degenerate inputs returns the container`() {
        val container = Rect(0f, 0f, 100f, 100f)
        val degenerateContainer = Rect(0f, 0f, 0f, 0f)

        assertEquals(container, aspectFitRect(Size(0f, 100f), container))
        assertEquals(degenerateContainer, aspectFitRect(Size(100f, 100f), degenerateContainer))
    }

    @Test
    fun `clamp keeps inside points unchanged and pulls outside points to the edge`() {
        val rect = Rect(10f, 10f, 90f, 90f)

        assertEquals(Offset(50f, 50f), Offset(50f, 50f).clampedTo(rect))
        assertEquals(Offset(10f, 90f), Offset(-5f, 120f).clampedTo(rect))
        assertEquals(Offset(90f, 10f), Offset(200f, -3f).clampedTo(rect))
    }
}
