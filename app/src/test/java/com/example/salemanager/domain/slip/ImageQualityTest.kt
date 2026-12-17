package com.example.salemanager.domain.slip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageQualityTest {
    private fun flat(v: Int, w: Int = 400, h: Int = 300) = IntArray(w * h) { v }

    private fun checker(w: Int = 400, h: Int = 300) =
        IntArray(w * h) { if ((it % w + it / w) % 2 == 0) 255 else 0 }

    @Test
    fun `tiny image is too small`() {
        assertEquals(QualityIssue.TOO_SMALL, ImageQuality.assess(flat(128, 100, 100), 100, 100).issue)
    }

    @Test
    fun `dark image is too dark`() {
        assertEquals(QualityIssue.TOO_DARK, ImageQuality.assess(flat(20), 400, 300).issue)
    }

    @Test
    fun `flat mid gray has no detail so it counts as blurry`() {
        assertEquals(QualityIssue.TOO_BLURRY, ImageQuality.assess(flat(128), 400, 300).issue)
    }

    @Test
    fun `sharp detailed image passes`() {
        assertTrue(ImageQuality.assess(checker(), 400, 300).ok)
    }
}
