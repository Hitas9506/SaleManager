package com.example.salemanager.domain.import

import com.example.salemanager.domain.Fixtures
import com.example.salemanager.domain.model.ColumnMapping
import com.example.salemanager.domain.model.Cost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportValidatorTest {
    private val m = ColumnMapping(1, 0, 1, 2, null)
    private val wire = Fixtures.wire()
    private val current = mapOf("p1" to wire)
    private val parsedOk = ParseResult(listOf(ImportRow(2, "D25", "x", 220_000, "")), emptyList())

    private fun change(row: Int, old: Cost? = wire.currentCost) = PriceChange(
        product = wire,
        row = ImportRow(row, "D25", "x", 220_000, ""),
        newCost = Cost("roll", 220_000),
        oldCost = old,
        previews = emptyList(),
        matchedBy = MatchKey.SUPPLIER_CODE,
    )

    @Test
    fun `empty sheet and nothing approved`() {
        assertEquals(
            listOf(ImportBlocker.EmptySheet),
            ImportValidator.priceBlockers(ParseResult(emptyList(), emptyList()), emptyList(), m, 3, emptyMap()).take(1),
        )
        assertTrue(
            ImportBlocker.NothingApproved in
                ImportValidator.priceBlockers(parsedOk, emptyList(), m, 3, current),
        )
    }

    @Test
    fun `bad mapping is rejected`() {
        assertTrue(
            ImportValidator.priceBlockers(parsedOk, listOf(change(2)), m.copy(priceCol = 0), 3, current)
                .any { it is ImportBlocker.BadMapping },
        )
        assertTrue(
            ImportValidator.priceBlockers(parsedOk, listOf(change(2)), m.copy(priceCol = 9), 3, current)
                .any { it is ImportBlocker.BadMapping },
        )
    }

    @Test
    fun `two rows hitting one product are a duplicate target`() {
        assertEquals(
            listOf(ImportBlocker.DuplicateTarget("p1", listOf(3, 4))),
            ImportValidator.priceBlockers(parsedOk, listOf(change(3), change(4)), m, 3, current),
        )
    }

    @Test
    fun `product changed after the preview is stale`() {
        val moved = wire.copy(currentCost = Cost("roll", 240_000))
        assertEquals(
            listOf(ImportBlocker.StaleProduct("p1")),
            ImportValidator.priceBlockers(parsedOk, listOf(change(3)), m, 3, mapOf("p1" to moved)),
        )
    }

    @Test
    fun `more than 450 writes is blocked`() {
        val many = (1..450).map { idx ->
            val p = wire.copy(id = "p$idx")
            PriceChange(
                product = p,
                row = ImportRow(idx + 1, "C$idx", "x", 220_000, ""),
                newCost = Cost("roll", 220_000),
                oldCost = p.currentCost,
                previews = emptyList(),
                matchedBy = MatchKey.SUPPLIER_CODE,
            )
        }
        val manyCurrent = many.associate { it.product.id to it.product }
        assertTrue(
            ImportValidator.priceBlockers(parsedOk, many, m, 3, manyCurrent)
                .any { it is ImportBlocker.TooManyWrites },
        )
    }

    @Test
    fun `stock blockers enforce empty, duplicate target, and 450 write limit`() {
        val cols = StockColumns(1, 0, 1, 2, 3)
        assertEquals(
            listOf(ImportBlocker.EmptySheet),
            ImportValidator.stockBlockers(StockPlan(emptyList(), emptyList(), emptyList()), cols, 4).take(1),
        )
        val adj1 = StockAdjustment("p1", 10, 100, StockRow(2, "A", "cái", 10, 10))
        val adj2 = StockAdjustment("p1", 20, 200, StockRow(3, "A", "cái", 20, 10))
        assertEquals(
            listOf(ImportBlocker.DuplicateTarget("p1", listOf(2, 3))),
            ImportValidator.stockBlockers(StockPlan(listOf(adj1, adj2), emptyList(), emptyList()), cols, 4),
        )
        val tooMany = (1..226).map { idx ->
            StockAdjustment("p$idx", 10, 100, StockRow(idx + 1, "P$idx", "cái", 10, 10))
        }
        assertTrue(
            ImportValidator.stockBlockers(StockPlan(tooMany, emptyList(), emptyList()), cols, 4)
                .any { it is ImportBlocker.TooManyWrites },
        )
    }
}
