package com.example.salemanager.domain

import com.example.salemanager.domain.model.Cost
import com.example.salemanager.domain.model.Supplier
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class PurchaseBuilderTest {
    private val now = Instant.parse("2026-12-05T03:00:00Z")
    private val products = mapOf("p1" to Fixtures.wire(stockBase = 0, stockValue = 0).copy(currentCost = null))
    private val s1 = Supplier("s1", "Cadivi")
    private fun ok(o: PurchaseOutcome) = o as PurchaseOutcome.Ok

    @Test
    fun `purchase adds stock value and records unpaid part as supplier debt`() {
        val d = PurchaseDraft("s1", listOf(PurchaseDraftLine("p1", "roll", 1000, 200_000)), paid = 150_000)
        val r = ok(PurchaseBuilder.build(d, products, s1, "NH1", now))
        assertEquals(200_000L, r.invoice.total)
        assertEquals(50_000L, r.invoice.debt)
        assertEquals(50_000L, r.supplierBalanceDelta)
        assertEquals(StockEffect("p1", 1000, 200_000, Cost("roll", 200_000)), r.stockEffects.single())
    }

    @Test
    fun `two lines of one product merge into one effect with the last cost`() {
        val d = PurchaseDraft(
            "s1",
            listOf(
                PurchaseDraftLine("p1", "roll", 1000, 200_000),
                PurchaseDraftLine("p1", "roll", 1000, 240_000),
            ),
            paid = 440_000,
        )
        val r = ok(PurchaseBuilder.build(d, products, s1, "NH1", now))
        assertEquals(StockEffect("p1", 2000, 440_000, Cost("roll", 240_000)), r.stockEffects.single())
    }

    @Test
    fun `rejects overpay and empty and bad cost`() {
        fun rej(d: PurchaseDraft) =
            (PurchaseBuilder.build(d, products, s1, "NH1", now) as PurchaseOutcome.Rejected).error
        assertEquals(
            PurchaseError.PaidExceedsTotal,
            rej(PurchaseDraft("s1", listOf(PurchaseDraftLine("p1", "roll", 1000, 200_000)), 300_000)),
        )
        assertEquals(PurchaseError.EmptyCart, rej(PurchaseDraft("s1", emptyList(), 0)))
        assertEquals(
            PurchaseError.InvalidCost("p1"),
            rej(PurchaseDraft("s1", listOf(PurchaseDraftLine("p1", "roll", 1000, 0)), 0)),
        )
    }
}

class LedgerTest {
    @Test
    fun `partial and full payment`() {
        assertEquals(LedgerResult.Ok(105_000), Ledger.pay(205_000, 100_000))
        assertEquals(LedgerResult.Ok(0), Ledger.pay(205_000, 205_000))
    }

    @Test
    fun `rejects non-positive and over-balance`() {
        assertEquals(LedgerResult.NonPositive, Ledger.pay(100, 0))
        assertEquals(LedgerResult.ExceedsBalance, Ledger.pay(100, 101))
    }
}
