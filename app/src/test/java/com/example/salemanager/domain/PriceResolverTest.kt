package com.example.salemanager.domain

import com.example.salemanager.domain.model.Cost
import com.example.salemanager.domain.model.PriceKind
import com.example.salemanager.domain.model.PriceRule
import com.example.salemanager.domain.model.PriceTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PriceResolverTest {
    private fun wire(cost: Long = 200_000) = Fixtures.wire().copy(
        currentCost = Cost("roll", cost),
        prices = listOf(
            PriceRule("m", PriceTier.RETAIL, PriceKind.MARKUP_BP, 2500),
            PriceRule("m", PriceTier.WALK_IN, PriceKind.MARKUP_BP, 3000),
            PriceRule("roll", PriceTier.RETAIL, PriceKind.FIXED, 230_000),
        ),
    )

    @Test
    fun `markup on the current cost`() {
        assertEquals(25_000L, PriceResolver.price(wire(), "m", PriceTier.RETAIL))
        assertEquals(26_000L, PriceResolver.price(wire(), "m", PriceTier.WALK_IN))
    }

    @Test
    fun `fixed price ignores cost changes and markup follows them`() {
        val up = wire(cost = 240_000)
        assertEquals(230_000L, PriceResolver.price(up, "roll", PriceTier.RETAIL))
        assertEquals(30_000L, PriceResolver.price(up, "m", PriceTier.RETAIL))
    }

    @Test
    fun `markup rounds to 100 dong`() {
        assertEquals(25_400L, PriceResolver.price(wire(cost = 203_300), "m", PriceTier.RETAIL))
    }

    @Test
    fun `no rule means no price`() {
        assertNull(PriceResolver.price(wire(), "roll", PriceTier.CONTRACTOR))
    }

    @Test
    fun `markup without a known cost means no price`() {
        assertNull(PriceResolver.price(wire().copy(currentCost = null), "m", PriceTier.RETAIL))
    }
}
