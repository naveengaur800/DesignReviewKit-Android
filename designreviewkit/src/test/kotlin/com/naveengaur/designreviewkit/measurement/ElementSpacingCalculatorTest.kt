//
//  ElementSpacingCalculatorTest.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.measurement

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ElementSpacingCalculatorTest {

    private val bounds = Rect(0f, 0f, 400f, 800f)

    @Test
    fun `press outside every element yields nothing`() {
        val readout = ElementSpacingCalculator.readout(
            location = Offset(390f, 790f),
            elementRects = listOf(Rect(100f, 100f, 200f, 150f)),
            bounds = bounds,
            dpPerViewPx = 1f,
        )

        assertNull(readout)
    }

    @Test
    fun `press resolves to the smallest rect under the finger`() {
        val small = Rect(100f, 100f, 200f, 150f)
        val card = Rect(0f, 0f, 400f, 400f) // far beyond the snug-shell inset

        val readout = ElementSpacingCalculator.readout(
            location = Offset(150f, 125f),
            elementRects = listOf(card, small),
            bounds = bounds,
            dpPerViewPx = 1f,
        )

        assertEquals(small, readout?.elementRect)
    }

    @Test
    fun `press on a label promotes to its snug button shell`() {
        val label = Rect(120f, 110f, 180f, 130f)
        val capsule = Rect(100f, 100f, 200f, 140f) // every edge within 48dp of the label

        val readout = ElementSpacingCalculator.readout(
            location = Offset(150f, 120f),
            elementRects = listOf(capsule, label),
            bounds = bounds,
            dpPerViewPx = 1f,
        )

        assertEquals(capsule, readout?.elementRect)
    }

    @Test
    fun `facing neighbor wins over the container edge`() {
        val element = Rect(100f, 100f, 200f, 150f)
        val neighbor = Rect(250f, 100f, 350f, 150f) // 50 to the right, fully facing

        val readout = ElementSpacingCalculator.readout(
            location = Offset(150f, 125f),
            elementRects = listOf(element, neighbor),
            bounds = bounds,
            dpPerViewPx = 1f,
        )

        assertNotNull(readout)
        val trailing = readout!!.measurements.first { it.start == Offset(element.right, element.center.y) }
        assertEquals(50f, trailing.dp, 0.001f)
        assertEquals(Offset(250f, 125f), trailing.end)
    }

    @Test
    fun `neighbor without enough facing overlap is ignored`() {
        val element = Rect(100f, 100f, 200f, 150f)
        // Only 5 units of vertical overlap — below the 8-unit facing minimum.
        val slivered = Rect(250f, 145f, 350f, 300f)

        val readout = ElementSpacingCalculator.readout(
            location = Offset(150f, 125f),
            elementRects = listOf(element, slivered),
            bounds = bounds,
            dpPerViewPx = 1f,
        )

        assertNotNull(readout)
        val trailing = readout!!.measurements.first { it.start == Offset(element.right, element.center.y) }
        // Falls back to the screen edge: 400 - 200 = 200.
        assertEquals(200f, trailing.dp, 0.001f)
    }

    @Test
    fun `element with no neighbors measures to the screen edges`() {
        val element = Rect(100f, 100f, 200f, 150f)

        val readout = ElementSpacingCalculator.readout(
            location = Offset(150f, 125f),
            elementRects = listOf(element),
            bounds = bounds,
            dpPerViewPx = 1f,
        )

        assertNotNull(readout)
        val distances = readout!!.measurements.map { it.dp }.sorted()
        // Left 100, top 100, right 200, bottom 650.
        assertEquals(listOf(100f, 100f, 200f, 650f), distances)
    }

    @Test
    fun `touching gaps below the 2dp minimum are dropped`() {
        val element = Rect(100f, 100f, 200f, 150f)
        val flush = Rect(200.5f, 100f, 300f, 150f) // 0.5 gap — touching

        val readout = ElementSpacingCalculator.readout(
            location = Offset(150f, 125f),
            elementRects = listOf(element, flush),
            bounds = bounds,
            dpPerViewPx = 1f,
        )

        assertNotNull(readout)
        val trailing = readout!!.measurements.filter { it.start == Offset(element.right, element.center.y) }
        // The flush neighbor is the nearest edge on that side; its sub-2dp gap means
        // "touching", so the side reports nothing rather than skipping to a farther edge.
        assertEquals(0, trailing.size)
    }

    @Test
    fun `distances convert view px into capture dp`() {
        val element = Rect(100f, 100f, 200f, 150f)
        val neighbor = Rect(300f, 100f, 350f, 150f) // 100 view px to the right

        val readout = ElementSpacingCalculator.readout(
            location = Offset(150f, 125f),
            elementRects = listOf(element, neighbor),
            bounds = bounds,
            dpPerViewPx = 0.5f, // rendered at 2× the capture's dp size
        )

        assertNotNull(readout)
        val trailing = readout!!.measurements.first { it.start == Offset(element.right, element.center.y) }
        assertEquals(50f, trailing.dp, 0.001f)
        // Endpoints stay in view coordinates for drawing.
        assertEquals(Offset(300f, 125f), trailing.end)
    }
}
