package com.example.salemanager.feature.invoice

import com.example.salemanager.domain.Fixtures
import com.example.salemanager.domain.model.PriceTier
import com.example.salemanager.domain.model.SaleInvoice
import com.example.salemanager.domain.model.SaleLine
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class InvoiceTextTest {
    private val units = mapOf("p1" to Fixtures.wire().units)

    private fun line(
        unit: String,
        name: String,
        factor: Long,
        qty: Long,
        list: Long,
        price: Long,
        total: Long,
    ) = SaleLine("p1", "Dây điện", unit, name, factor, qty, list, price, total, 0)

    private fun inv(vararg l: SaleLine) = SaleInvoice(
        id = "HD1",
        number = "HD1",
        customerId = null,
        customerName = "Khách vãng lai",
        tier = PriceTier.RETAIL,
        lines = l.toList(),
        total = l.sumOf { it.lineTotal },
        paid = l.sumOf { it.lineTotal },
        debt = 0,
        createdAt = Instant.EPOCH,
    )

    @Test
    fun `invoice header has store name`() {
        InvoiceText.STORE_NAME = InvoiceText.DEFAULT_STORE_NAME
        val t = InvoiceText.lines(inv(line("roll", "cuộn", 1000, 1000, 230_000, 230_000, 230_000)), units)
        assertTrue(t.any { it.contains("Sale Manager") })
    }

    @Test
    fun `roll line shows 1 cuộn not 10 m`() {
        val t = InvoiceText.lines(inv(line("roll", "cuộn", 1000, 1000, 230_000, 230_000, 230_000)), units)
        assertTrue(t.any { it.contains("1 cuộn") && it.contains("230.000đ") })
        assertTrue(t.none { it.contains("10 m") })
    }

    @Test
    fun `overridden line shows list price`() {
        val t = InvoiceText.lines(inv(line("m", "m", 100, 300, 25_000, 20_000, 60_000)), units)
        assertTrue(t.any { it.contains("giá niêm yết 25.000đ") })
    }

    @Test
    fun `paid in full invoice omits remaining debt line`() {
        val t = InvoiceText.lines(inv(line("roll", "cuộn", 1000, 1000, 230_000, 230_000, 230_000)), units)
        assertTrue(t.none { it.contains("Còn nợ") })
    }

    @Test
    fun `credit invoice includes remaining debt line`() {
        val creditInv = inv(line("roll", "cuộn", 1000, 1000, 230_000, 230_000, 230_000))
            .copy(paid = 100_000L, debt = 130_000L)
        val t = InvoiceText.lines(creditInv, units)
        assertTrue(t.any { it.contains("Còn nợ: 130.000đ") })
    }
}
