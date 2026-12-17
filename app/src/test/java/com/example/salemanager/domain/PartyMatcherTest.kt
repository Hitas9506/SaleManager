package com.example.salemanager.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PartyMatcherTest {
    private val items = listOf("Anh Ba", "Chị Tư", "Ba Hùng")

    @Test
    fun `contains match ignores accents and starts-with comes first`() {
        assertEquals(listOf("Ba Hùng", "Anh Ba"), PartyMatcher.search("ba", items, { it }))
        assertEquals(listOf("Chị Tư"), PartyMatcher.search("CHI tu", items, { it }))
    }

    @Test
    fun `blank query and limit`() {
        assertTrue(PartyMatcher.search("  ", items, { it }).isEmpty())
        assertEquals(1, PartyMatcher.search("a", items, { it }, limit = 1).size)
    }
}
