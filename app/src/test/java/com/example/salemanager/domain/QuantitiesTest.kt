package com.example.salemanager.domain

import com.example.salemanager.domain.model.UnitDef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuantitiesTest {
    private val units = Fixtures.wire().units

    @Test
    fun `parse metres to cm`() {
        assertEquals(250L, Quantities.parse("2.5", 100))
    }

    @Test
    fun `parse accepts Vietnamese decimal comma`() {
        assertEquals(150L, Quantities.parse("1,5", 100))
    }

    @Test
    fun `parse whole rolls`() {
        assertEquals(3000L, Quantities.parse("3", 1000))
    }

    @Test
    fun `parse trims spaces`() {
        assertEquals(2L, Quantities.parse(" 2 ", 1))
    }

    @Test
    fun `parse rejects fractions of a base unit`() {
        assertNull(Quantities.parse("0,005", 100))
    }

    @Test
    fun `parse rejects zero negative blank and text`() {
        listOf("0", "-1", "", "abc").forEach {
            assertNull(it, Quantities.parse(it, 100))
        }
    }

    @Test
    fun `format splits into units largest first`() {
        assertEquals("2 cuộn 4 m 30 cm", Quantities.format(2430, units))
        assertEquals("1 cuộn", Quantities.format(1000, units))
    }

    @Test
    fun `format zero and negative`() {
        assertEquals("0 cm", Quantities.format(0, units))
        assertEquals("-2 m 50 cm", Quantities.format(-250, units))
    }

    @Test
    fun `format single unit`() {
        assertEquals("15 cái", Quantities.format(15, listOf(UnitDef("u", "cái", 1))))
    }

    @Test
    fun `roll to metre conversion`() {
        val units = listOf(
            UnitDef("cm", "cm", 1L),
            UnitDef("m", "m", 100L),
            UnitDef("roll", "cuộn", 1000L),
        )
        // 1 cuộn = 1000 cm = 10 mét
        assertEquals(1000L, Quantities.parse("1", 1000))
        assertEquals("1 cuộn", Quantities.format(1000, units))
        // 2.5m = 250 cm; 230.000đ/cuộn × 2.5m = 57.500đ
        assertEquals(250L, Quantities.parse("2.5", 100))
        assertEquals(57_500L, LineMath.lineTotal(230_000, 250, 1000))
    }
}
