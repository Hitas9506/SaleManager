package com.example.salemanager.domain.catalog

import org.junit.Assert.assertEquals
import org.junit.Test

class TierPricingTest {
    @Test
    fun `derive rounds to 100 and never goes below it`() {
        assertEquals(22_500L, TierPricing.derive(25_000, -1000))
        assertEquals(24_000L, TierPricing.derive(25_300, -500))
        assertEquals(26_300L, TierPricing.derive(25_000, +500))
        assertEquals(100L, TierPricing.derive(100, -9000))
    }
}
