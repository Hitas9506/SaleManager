package com.example.hitasshop.feature.invoice

import com.example.hitasshop.domain.Fixtures
import com.example.hitasshop.domain.model.PriceTier
import com.example.hitasshop.domain.model.SaleInvoice
import com.example.hitasshop.domain.model.SaleLine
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
        val t = InvoiceText.lines(inv(line("roll", "cuộn", 1000, 1000, 230_000, 230_000, 230_000)), units)
        assertTrue(t.any { it.contains("Cửa hàng phụ kiện Thái Tuấn") })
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
}
