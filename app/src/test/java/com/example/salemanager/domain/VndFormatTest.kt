package com.example.salemanager.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class VndFormatTest {
    @Test
    fun `thousand separators`() {
        assertEquals("0", VndFormat.format(0))
        assertEquals("230.000", VndFormat.format(230_000))
        assertEquals("1.250.000", VndFormat.format(1_250_000))
        assertEquals("-5.000", VndFormat.format(-5_000))
    }
}
