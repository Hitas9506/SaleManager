package com.example.salemanager.domain.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AliasGeneratorTest {
    @Test
    fun `suggests phrase shorthand and acronym for Vietnamese product name`() {
        val suggestions = AliasGenerator.suggest("Băng keo điện")
        assertTrue(suggestions.contains("bk điện"))
        assertTrue(suggestions.contains("bkd"))
    }

    @Test
    fun `suggests shorthand with numeric spec preserved`() {
        val suggestions = AliasGenerator.suggest("Dây điện Cadivi 2.5")
        assertTrue(suggestions.any { it.equals("dd Cadivi 2.5", ignoreCase = true) })
        assertTrue(suggestions.any { it.equals("ddc 2.5", ignoreCase = true) })
    }

    @Test
    fun `deduplicates against existing aliases and product name`() {
        val merged = AliasGenerator.mergeAliases(
            productName = "Băng keo điện",
            userAliases = listOf("Băng keo điện", "  bk điện ", "BK ĐIỆN", "băng keo nano"),
            includeAuto = true,
        )
        assertEquals(3, merged.size)
        assertFalse(merged.any { it.equals("Băng keo điện", ignoreCase = true) })
        assertTrue(merged.contains("băng keo nano"))
        assertTrue(merged.contains("bkd"))
    }
}
