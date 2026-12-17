package com.example.salemanager.domain.import

import com.example.salemanager.domain.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StockImportPlannerTest {
    private val c = StockColumns(headerRows = 1, nameCol = 0, unitCol = 1, qtyCol = 2, costCol = 3)
    private val wire = Fixtures.wire(stockBase = 0, stockValue = 0)

    @Test
    fun `existing product gets an adjustment in its own unit`() {
        val rows = listOf(listOf("Tên", "ĐVT", "SL", "Giá"), listOf("Dây điện 2.5", "cuộn", "2", "200.000"))
        val p = StockImportPlanner.plan(rows, c, listOf(wire))
        val a = p.adjustments.single()
        assertEquals(2000L, a.deltaBase)
        assertEquals(400_000L, a.deltaValue)
    }

    @Test
    fun `unknown product becomes a single-unit product`() {
        val p = StockImportPlanner.plan(listOf(listOf("h"), listOf("Công tắc đôi", "cái", "10", "15.000")), c, emptyList())
        val n = p.newProducts.single().product
        assertEquals(10L, n.stockBase)
        assertEquals(150_000L, n.stockValue)
        assertEquals("cái", n.units.single().name)
    }

    @Test
    fun `bad rows are reported`() {
        val rows = listOf(
            listOf("h"),
            listOf("", "cái", "1", "1"),
            listOf("Dây điện 2.5", "cuộn", "0,5x", "1"),
            listOf("Dây điện 2.5", "tạ", "1", "1"),
        )
        val p = StockImportPlanner.plan(rows, c, listOf(wire))
        assertEquals(listOf(2, 3, 4), p.skipped.map { it.rowNumber })
        assertTrue(p.adjustments.isEmpty() && p.newProducts.isEmpty())
    }
}
