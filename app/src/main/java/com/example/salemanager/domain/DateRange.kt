package com.example.salemanager.domain

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class DateRange(
    val from: Instant,
    val toExclusive: Instant,
) {
    companion object {
        const val MAX_DAYS = 366L

        fun ofDays(from: LocalDate, toInclusive: LocalDate, zone: ZoneId): Result<DateRange> =
            runCatching {
                require(!from.isAfter(toInclusive)) { "Ngày bắt đầu lớn hơn ngày kết thúc" }
                require(ChronoUnit.DAYS.between(from, toInclusive) <= MAX_DAYS) {
                    "Khoảng thời gian vượt quá $MAX_DAYS ngày"
                }
                val start = from.atStartOfDay(zone).toInstant()
                val end = toInclusive.plusDays(1).atStartOfDay(zone).toInstant()
                DateRange(start, end)
            }

        fun ofDay(date: LocalDate, zone: ZoneId): DateRange {
            val start = date.atStartOfDay(zone).toInstant()
            val end = date.plusDays(1).atStartOfDay(zone).toInstant()
            return DateRange(start, end)
        }

        fun ofMonth(month: YearMonth, zone: ZoneId): DateRange {
            val start = month.atDay(1).atStartOfDay(zone).toInstant()
            val end = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant()
            return DateRange(start, end)
        }
    }
}
