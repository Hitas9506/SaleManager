package com.example.salemanager.domain.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class DailyQuotaTest {
    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")

    private class MutableClock(var now: Instant, val z: ZoneId) : Clock() {
        override fun getZone() = z
        override fun withZone(zone: ZoneId) = MutableClock(now, zone)
        override fun instant() = now
    }

    @Test
    fun `allows exactly limit acquisitions per day`() {
        val q = DailyQuota(
            FakeQuotaStore(),
            MutableClock(Instant.parse("2026-12-06T03:00:00Z"), zone),
            zone,
            limit = 2,
        )
        assertTrue(q.tryAcquire())
        assertTrue(q.tryAcquire())
        assertFalse(q.tryAcquire())
        assertEquals(0, q.remaining())
    }

    @Test
    fun `counter resets when the store-local date changes`() {
        val clock = MutableClock(Instant.parse("2026-12-06T16:00:00Z"), zone) // 23:00 ngày 6
        val q = DailyQuota(FakeQuotaStore(), clock, zone, limit = 1)
        assertTrue(q.tryAcquire())
        assertFalse(q.tryAcquire())
        clock.now = Instant.parse("2026-12-06T17:30:00Z") // 00:30 ngày 7
        assertTrue(q.tryAcquire())
    }

    @Test
    fun `remaining counts down`() {
        val q = DailyQuota(
            FakeQuotaStore(),
            MutableClock(Instant.parse("2026-12-06T03:00:00Z"), zone),
            zone,
            limit = 3,
        )
        q.tryAcquire()
        assertEquals(2, q.remaining())
    }

    @Test
    fun `refund lowers used count for today and never drops below zero`() {
        val q = DailyQuota(
            FakeQuotaStore(),
            MutableClock(Instant.parse("2026-12-06T03:00:00Z"), zone),
            zone,
            limit = 3,
        )
        q.refund()
        assertEquals(3, q.remaining())
        q.tryAcquire()
        assertEquals(2, q.remaining())
        q.refund()
        assertEquals(3, q.remaining())
        q.refund()
        assertEquals(3, q.remaining())
    }
}
