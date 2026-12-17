package com.example.salemanager.domain.import

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyParserTest {
    @Test
    fun `common Vietnamese price formats`() {
        listOf("230.000", "230,000", "230000", " 230.000đ ", "230 000").forEach {
            assertEquals(it, 230_000L, MoneyParser.parse(it))
        }
        assertEquals(1_250_000L, MoneyParser.parse("1.250.000"))
    }

    @Test
    fun `rejects blank text and decimals`() {
        listOf("", "  ", "liên hệ", "230.000,5").forEach {
            assertNull(it, MoneyParser.parse(it))
        }
    }
}
