package com.example.salemanager.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class PayPresetsTest {
    @Test
    fun `full and rounded half when balance is large enough`() {
        assertEquals(listOf(205_000L, 102_000L), PayPresets.options(205_000L))
    }

    @Test
    fun `only full amount when half rounds below a thousand`() {
        assertEquals(listOf(1_500L), PayPresets.options(1_500L))
    }

    @Test
    fun `empty for zero or negative balance`() {
        assertEquals(emptyList<Long>(), PayPresets.options(0L))
        assertEquals(emptyList<Long>(), PayPresets.options(-5_000L))
    }
}
