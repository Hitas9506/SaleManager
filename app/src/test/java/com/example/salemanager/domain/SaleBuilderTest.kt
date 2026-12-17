package com.example.salemanager.domain

import com.example.salemanager.domain.model.Customer
import com.example.salemanager.domain.model.PriceTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class SaleBuilderTest {
    private val now = Instant.parse("2026-12-05T03:00:00Z")
    private val products = mapOf("p1" to Fixtures.wire())
    private val c1 = Customer("c1", "Anh Ba")

    private fun draft(
        vararg l: SaleDraftLine,
        paid: Long = 305_000,
        cust: String? = "c1",
    ) = SaleDraft(cust, PriceTier.RETAIL, l.toList(), paid)

    private fun roll(q: Long = 1000) = SaleDraftLine("p1", "roll", q)
    private fun metres(q: Long, price: Long? = null) = SaleDraftLine("p1", "m", q, price)
    private fun ok(o: SaleOutcome) = o as SaleOutcome.Ok
    private fun err(o: SaleOutcome) = (o as SaleOutcome.Rejected).error

    @Test
    fun `one roll plus three metres`() {
        val r = ok(SaleBuilder.build(draft(roll(), metres(300)), products, c1, "HD1", now))
        assertEquals(305_000L, r.invoice.total)
        assertEquals(260_000L, r.invoice.lines.sumOf { it.costTotal })
        assertEquals(StockEffect("p1", -1300, -260_000), r.stockEffects.single())
        assertEquals(0L, r.customerBalanceDelta)
    }

    @Test
    fun `override price applies to that line only and keeps list price`() {
        val r = ok(SaleBuilder.build(draft(metres(300, 20_000), paid = 60_000), products, c1, "HD1", now))
        val line = r.invoice.lines.single()
        assertEquals(25_000L, line.listPrice)
        assertEquals(20_000L, line.unitPrice)
        assertEquals(60_000L, line.lineTotal)
        assertTrue(r.warnings.isEmpty())
        assertEquals(25_000L, PriceResolver.price(products.getValue("p1"), "m", PriceTier.RETAIL))
    }

    @Test
    fun `override below cost warns but is allowed`() {
        val r = ok(SaleBuilder.build(draft(metres(300, 18_000), paid = 54_000), products, c1, "HD1", now))
        assertEquals(listOf(SaleWarning.BelowCost("p1", 54_000, 60_000)), r.warnings)
    }

    @Test
    fun `stock is checked across lines of the same product`() {
        val e = err(SaleBuilder.build(draft(roll(2000), metres(600)), products, c1, "HD1", now))
        assertEquals(SaleError.InsufficientStock("p1", 2500, 2600), e)
    }

    @Test
    fun `partial payment becomes customer debt`() {
        val r = ok(SaleBuilder.build(draft(roll(), metres(300), paid = 100_000), products, c1, "HD1", now))
        assertEquals(205_000L, r.invoice.debt)
        assertEquals(205_000L, r.customerBalanceDelta)
    }

    @Test
    fun `walk-in without customer cannot leave debt`() {
        val e = err(SaleBuilder.build(draft(roll(), paid = 100_000, cust = null), products, null, "HD1", now))
        assertEquals(SaleError.DebtWithoutCustomer, e)
    }

    @Test
    fun `rejects paid over total, empty cart, no price and negative override`() {
        assertEquals(SaleError.PaidExceedsTotal, err(SaleBuilder.build(draft(roll(), paid = 999_999), products, c1, "HD1", now)))
        assertEquals(SaleError.InvalidPaid, err(SaleBuilder.build(draft(roll(), paid = -5), products, c1, "HD1", now)))
        assertEquals(SaleError.EmptyCart, err(SaleBuilder.build(draft(paid = 0), products, c1, "HD1", now)))
        val noPrice = SaleDraft("c1", PriceTier.CONTRACTOR, listOf(roll()), 0)
        assertEquals(SaleError.NoPrice("p1", "roll"), err(SaleBuilder.build(noPrice, products, c1, "HD1", now)))
        assertEquals(SaleError.InvalidPrice("p1"), err(SaleBuilder.build(draft(metres(300, -1), paid = 0), products, c1, "HD1", now)))
    }
}
