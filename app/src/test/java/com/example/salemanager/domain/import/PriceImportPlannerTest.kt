package com.example.salemanager.domain.import

import com.example.salemanager.domain.Fixtures
import com.example.salemanager.domain.model.Cost
import com.example.salemanager.domain.model.PriceKind
import com.example.salemanager.domain.model.PriceRule
import com.example.salemanager.domain.model.PriceTier
import com.example.salemanager.domain.model.Supplier
import org.junit.Assert.assertEquals
import org.junit.Test

class PriceImportPlannerTest {
    private val sup = Supplier("s1", "Cadivi")
    private val wire = Fixtures.wire().copy(
        supplierCodes = mapOf("s1" to "D25"),
        prices = listOf(
            PriceRule("m", PriceTier.RETAIL, PriceKind.MARKUP_BP, 2500),
            PriceRule("roll", PriceTier.RETAIL, PriceKind.FIXED, 230_000),
        ),
    )

    @Test
    fun `matches by supplier code and previews only markup prices`() {
        val p = PriceImportPlanner.plan(listOf(ImportRow(3, "D25", "x", 220_000, "")), sup, listOf(wire))
        val c = p.changes.single()
        assertEquals(MatchKey.SUPPLIER_CODE, c.matchedBy)
        assertEquals(Cost("roll", 220_000), c.newCost)
        assertEquals(listOf(PricePreview("m", PriceTier.RETAIL, 25_000, 27_500)), c.previews)
    }

    @Test
    fun `falls back to normalized name and reports unmatched`() {
        val rows = listOf(
            ImportRow(3, "ZZ", "  DÂY   điện 2.5 ", 220_000, ""),
            ImportRow(4, "QQ", "Lạ", 1_000, ""),
        )
        val p = PriceImportPlanner.plan(rows, sup, listOf(wire.copy(supplierCodes = emptyMap())))
        assertEquals(MatchKey.NAME, p.changes.single().matchedBy)
        assertEquals(listOf(4), p.unmatched.map { it.rowNumber })
    }

    @Test
    fun `unit column picks a matching unit otherwise purchase unit`() {
        val byUnit = PriceImportPlanner.plan(listOf(ImportRow(3, "D25", "", 2_200, "m")), sup, listOf(wire)).changes.single()
        assertEquals(Cost("m", 2_200), byUnit.newCost)
        val fallback = PriceImportPlanner.plan(listOf(ImportRow(3, "D25", "", 220_000, "kg")), sup, listOf(wire)).changes.single()
        assertEquals("roll", fallback.newCost.unitId)
    }
}
