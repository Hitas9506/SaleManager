package com.example.salemanager.domain

import com.example.salemanager.domain.model.SaleInvoice
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

data class Summary(
    val revenue: Long,
    val grossProfit: Long,
    val invoiceCount: Int,
    val debtIssued: Long,
)

object Report {
    fun summarize(invoices: List<SaleInvoice>): Summary {
        val revenue = invoices.sumOf { it.total }
        val cost = invoices.sumOf { inv -> inv.lines.sumOf { it.costTotal } }
        val debt = invoices.sumOf { it.debt }
        return Summary(
            revenue = revenue,
            grossProfit = revenue - cost,
            invoiceCount = invoices.size,
            debtIssued = debt,
        )
    }

    fun dayRange(date: LocalDate, zone: ZoneId): Pair<Instant, Instant> =
        DateRange.ofDay(date, zone).let { it.from to it.toExclusive }

    fun monthRange(ym: YearMonth, zone: ZoneId): Pair<Instant, Instant> =
        DateRange.ofMonth(ym, zone).let { it.from to it.toExclusive }
}
