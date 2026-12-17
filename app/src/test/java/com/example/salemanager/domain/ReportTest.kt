package com.example.salemanager.domain

import com.example.salemanager.domain.model.PriceTier
import com.example.salemanager.domain.model.SaleInvoice
import com.example.salemanager.domain.model.SaleLine
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class ReportTest {
    private fun inv(total: Long, cost: Long, debt: Long) = SaleInvoice(
        id = "i",
        number = "n",
        customerId = null,
        customerName = "x",
        tier = PriceTier.RETAIL,
        lines = listOf(SaleLine("p1", "P", "m", "m", 100, 100, total, total, total, cost)),
        total = total,
        paid = total - debt,
        debt = debt,
        createdAt = Instant.EPOCH,
    )

    @Test
    fun `summary uses actual price and recorded cost`() {
        val s = Report.summarize(listOf(inv(54_000, 60_000, 0), inv(100_000, 70_000, 20_000)))
        assertEquals(154_000L, s.revenue)
        assertEquals(24_000L, s.grossProfit)
        assertEquals(2, s.invoiceCount)
        assertEquals(20_000L, s.debtIssued)
    }

    @Test
    fun `day range follows the store time zone`() {
        val (from, to) = Report.dayRange(LocalDate.of(2026, 12, 5), ZoneId.of("Asia/Ho_Chi_Minh"))
        assertEquals(Instant.parse("2026-12-04T17:00:00Z"), from)
        assertEquals(Instant.parse("2026-12-05T17:00:00Z"), to)
    }

    @Test
    fun `month range follows the store time zone`() {
        val (from, to) = Report.monthRange(YearMonth.of(2026, 12), ZoneId.of("Asia/Ho_Chi_Minh"))
        assertEquals(Instant.parse("2026-11-30T17:00:00Z"), from)
        assertEquals(Instant.parse("2026-12-31T17:00:00Z"), to)
    }

    @Test
    fun `month range uses end exclusive first day of next month`() {
        val (from, to) = Report.monthRange(YearMonth.of(2024, 2), ZoneId.of("Asia/Ho_Chi_Minh"))
        assertEquals(Instant.parse("2024-01-31T17:00:00Z"), from)
        assertEquals(Instant.parse("2024-02-29T17:00:00Z"), to)
    }

    @Test
    fun `reversed report range is rejected`() {
        val start = LocalDate.of(2026, 12, 6)
        val end = LocalDate.of(2026, 12, 5)
        org.junit.Assert.assertTrue(
            DateRange.ofDays(start, end, ZoneId.of("Asia/Ho_Chi_Minh")).isFailure,
        )
    }

    @Test
    fun `empty list is all zero`() {
        assertEquals(Summary(0, 0, 0, 0), Report.summarize(emptyList()))
    }
}
