package com.example.salemanager.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class DateRangeTest {
    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")

    @Test
    fun `ofDays is start inclusive and end exclusive in store zone`() {
        val r = DateRange.ofDays(LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 5), zone).getOrThrow()
        assertEquals(Instant.parse("2026-12-04T17:00:00Z"), r.from)
        assertEquals(Instant.parse("2026-12-05T17:00:00Z"), r.toExclusive)
    }

    @Test
    fun `ofDays rejects reversed range`() {
        val r = DateRange.ofDays(LocalDate.of(2026, 12, 6), LocalDate.of(2026, 12, 5), zone)
        assertTrue(r.isFailure)
    }

    @Test
    fun `ofDays allows 366 days inclusive and rejects over limit`() {
        val start = LocalDate.of(2025, 12, 5)
        val ok = DateRange.ofDays(start, start.plusDays(DateRange.MAX_DAYS), zone)
        assertTrue(ok.isSuccess)
        val tooLong = DateRange.ofDays(start, start.plusDays(DateRange.MAX_DAYS + 1), zone)
        assertTrue(tooLong.isFailure)
    }

    @Test
    fun `ofMonth handles leap year and store zone`() {
        val feb = DateRange.ofMonth(YearMonth.of(2024, 2), zone)
        assertEquals(Instant.parse("2024-01-31T17:00:00Z"), feb.from)
        assertEquals(Instant.parse("2024-02-29T17:00:00Z"), feb.toExclusive)
    }
}
