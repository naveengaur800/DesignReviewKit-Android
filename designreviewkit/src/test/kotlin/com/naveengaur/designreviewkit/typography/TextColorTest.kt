//
//  TextColorTest.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.typography

import org.junit.Assert.assertEquals
import org.junit.Test

class TextColorTest {

    @Test
    fun `opaque colors read as six-digit uppercase hex`() {
        assertEquals("#0088FF", TextColor.fromArgb(0xFF0088FF.toInt()).hexString)
        assertEquals("#000000", TextColor.fromArgb(0xFF000000.toInt()).hexString)
        assertEquals("#FFFFFF", TextColor.fromArgb(0xFFFFFFFF.toInt()).hexString)
    }

    @Test
    fun `translucent colors append the alpha pair`() {
        assertEquals("#3C3C4399", TextColor.fromArgb(0x993C3C43.toInt()).hexString)
    }

    @Test
    fun `out-of-range components clamp into sRGB for the readout`() {
        assertEquals("#FF0000", TextColor(red = 1.2f, green = -0.1f, blue = 0f, alpha = 1f).hexString)
    }

    @Test
    fun `fromArgb decomposes channels`() {
        val color = TextColor.fromArgb(0x80FF8040.toInt())

        assertEquals(1f, color.red, 0.005f)
        assertEquals(0.5f, color.green, 0.005f)
        assertEquals(0.25f, color.blue, 0.005f)
        assertEquals(0.5f, color.alpha, 0.005f)
    }
}
