//
//  FontIdentityTest.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.typography

import org.junit.Assert.assertEquals
import org.junit.Test

class FontIdentityTest {

    private fun identity(
        faceName: String = "inter_bold",
        sizeSp: Float = 19f,
        color: TextColor? = TextColor.fromArgb(0xFF0088FF.toInt()),
    ) = FontIdentity(
        faceName = faceName,
        familyName = "inter",
        sizeSp = sizeSp,
        weight = 700,
        isItalic = false,
        color = color,
    )

    @Test
    fun `resource face names humanize, system families stay verbatim`() {
        assertEquals("Inter Bold", identity(faceName = "inter_bold").displayName)
        assertEquals("sans-serif-medium", identity(faceName = "sans-serif-medium").displayName)
        assertEquals("Roboto", identity(faceName = "Roboto").displayName)
    }

    @Test
    fun `row summary shows raw readings when no tokens resolve`() {
        assertEquals(
            "Inter Bold · 19sp · #0088FF",
            identity().rowSummary(fontName = null, colorName = null),
        )
    }

    @Test
    fun `row summary substitutes token names for raw readings`() {
        assertEquals(
            "headingM · brandBlue",
            identity().rowSummary(fontName = "headingM", colorName = "brandBlue"),
        )
    }

    @Test
    fun `row summary omits the color part when none was recorded`() {
        assertEquals(
            "Inter Bold · 19sp",
            identity(color = null).rowSummary(fontName = null, colorName = null),
        )
    }

    @Test
    fun `copy summary keeps raw readings beside token names`() {
        assertEquals(
            "headingM (Inter Bold · 19sp) · brandBlue (#0088FF)",
            identity().copySummary(fontName = "headingM", colorName = "brandBlue"),
        )
    }

    @Test
    fun `fractional sizes format with one decimal`() {
        assertEquals(
            "Inter Bold · 16.5sp",
            identity(sizeSp = 16.5f, color = null).rowSummary(fontName = null, colorName = null),
        )
    }

    @Test
    fun `filling missing color substitutes only when absent`() {
        val fallback = TextColor.fromArgb(0xFF112233.toInt())

        assertEquals(fallback, identity(color = null).fillingMissingColor(fallback).color)
        assertEquals(
            TextColor.fromArgb(0xFF0088FF.toInt()),
            identity().fillingMissingColor(fallback).color,
        )
    }
}
