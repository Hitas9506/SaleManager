package com.example.salemanager.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MarkupPercentMathTest {
    @Test
    fun `converts whole and decimal percentages to basis points`() {
        assertEquals(2500L, MarkupPercentMath.percentToBasisPoints("25"))
        assertEquals(150L, MarkupPercentMath.percentToBasisPoints("1.5"))
        assertEquals(150L, MarkupPercentMath.percentToBasisPoints("1,5"))
        assertEquals(1275L, MarkupPercentMath.percentToBasisPoints("12.75"))
        assertEquals(2500L, MarkupPercentMath.percentToBasisPoints("25%"))
    }

    @Test
    fun `rejects non-positive or invalid percentages`() {
        assertNull(MarkupPercentMath.percentToBasisPoints(""))
        assertNull(MarkupPercentMath.percentToBasisPoints("."))
        assertNull(MarkupPercentMath.percentToBasisPoints("0"))
        assertNull(MarkupPercentMath.percentToBasisPoints("-5"))
        assertNull(MarkupPercentMath.percentToBasisPoints("abc"))
    }

    @Test
    fun `sanitizes and formats basis points cleanly`() {
        assertEquals("25", MarkupPercentMath.sanitizePercentInput("25abc"))
        assertEquals("1.55", MarkupPercentMath.sanitizePercentInput("1.559"))
        assertEquals("1,52", MarkupPercentMath.sanitizePercentInput("1,5.2"))

        assertEquals("25", MarkupPercentMath.formatBasisPoints(2500L))
        assertEquals("1.5", MarkupPercentMath.formatBasisPoints(150L))
        assertEquals("12.75", MarkupPercentMath.formatBasisPoints(1275L))
    }
}
