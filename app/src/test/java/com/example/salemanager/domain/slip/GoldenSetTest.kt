package com.example.salemanager.domain.slip

import com.example.salemanager.domain.model.PriceKind
import com.example.salemanager.domain.model.PriceRule
import com.example.salemanager.domain.model.PriceTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class GoldenSetTest {
    private val catalogJson =
        """[{"id":"p1","name":"Dây điện 2.5","aliases":["dd 2.5"],"units":[{"id":"roll","name":"cuộn","factor":1000},{"id":"m","name":"m","factor":100},{"id":"cm","name":"cm","factor":1}],"prices":[{"unitId":"m","tier":"RETAIL","kind":"FIXED","value":25000}]}]"""

    @Test
    fun `catalog parses units, aliases and prices`() {
        val p = GoldenSet.parseCatalog(catalogJson).single()
        assertEquals(listOf("dd 2.5"), p.aliases)
        assertEquals(3, p.units.size)
        assertEquals("roll", p.purchaseUnitId)
        assertEquals(PriceRule("m", PriceTier.RETAIL, PriceKind.FIXED, 25_000), p.prices.single())
    }

    @Test
    fun `truth converts natural quantities to base units`() {
        val c = GoldenSet.parseTruth(
            "01",
            """{"lines":[{"productId":"p1","qty":"1,5","unit":"m"}]}""",
            GoldenSet.parseCatalog(catalogJson),
        )
        assertEquals(SlipCase("01", listOf(TruthLine("p1", 150))), c)
    }

    @Test
    fun `a wrong answer key fails loudly`() {
        val cat = GoldenSet.parseCatalog(catalogJson)
        assertThrows(IllegalArgumentException::class.java) {
            GoldenSet.parseTruth("02", """{"lines":[{"productId":"zz","qty":"1","unit":"m"}]}""", cat)
        }
        assertThrows(IllegalArgumentException::class.java) {
            GoldenSet.parseTruth("03", """{"lines":[{"productId":"p1","qty":"0,005","unit":"m"}]}""", cat)
        }
    }
}
