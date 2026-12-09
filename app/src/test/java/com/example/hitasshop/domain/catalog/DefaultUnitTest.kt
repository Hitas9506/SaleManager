package com.example.hitasshop.domain.catalog

import com.example.hitasshop.domain.Fixtures
import com.example.hitasshop.domain.model.PriceTier
import org.junit.Assert.assertEquals
import org.junit.Test

class DefaultUnitTest {
    @Test
    fun `smallest priced unit wins, else smallest unit`() {
        val wire = Fixtures.wire()
        assertEquals("m", DefaultUnit.pick(wire, PriceTier.RETAIL).id)
        assertEquals("cm", DefaultUnit.pick(wire, PriceTier.CONTRACTOR).id)
        assertEquals("cm", DefaultUnit.pick(wire.copy(prices = emptyList()), PriceTier.RETAIL).id)
    }
}
