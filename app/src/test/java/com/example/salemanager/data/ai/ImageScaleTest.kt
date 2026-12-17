package com.example.salemanager.data.ai

import org.junit.Assert.assertEquals
import org.junit.Test

class ImageScaleTest {
    @Test
    fun `large landscape and portrait shrink to the max edge`() {
        assertEquals(1024 to 768, ImageScale.targetSize(4000, 3000))
        assertEquals(256 to 1024, ImageScale.targetSize(1000, 4000))
    }

    @Test
    fun `small images are not enlarged`() {
        assertEquals(800 to 600, ImageScale.targetSize(800, 600))
    }

    @Test
    fun `an edge never becomes zero`() {
        assertEquals(1 to 1024, ImageScale.targetSize(1, 5000))
    }
}
