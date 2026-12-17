package com.example.salemanager.domain.slip

import com.example.salemanager.data.memory.InMemoryStore
import com.example.salemanager.domain.Fixtures
import com.example.salemanager.domain.assistant.DailyQuota
import com.example.salemanager.domain.assistant.FakeQuotaStore
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class SlipScannerTest {
    private val zone = ZoneOffset.UTC
    private val clock = Clock.fixed(Instant.parse("2026-12-06T03:00:00Z"), zone)
    private val good =
        """{"isSlip":true,"customerName":"Anh Ba","lines":[{"text":"Dây điện 2.5 3 cuộn","name":"Dây điện 2.5","qty":"3","unit":"cuộn","confidence":0.95}]}"""

    private fun store() = InMemoryStore().also { s ->
        runBlocking { s.upsert(Fixtures.wire().copy(category = "Đồ điện")) }
    }

    private fun scanner(
        ex: SlipExtractor,
        quota: DailyQuota = DailyQuota(FakeQuotaStore(), clock, zone, 5),
        q: (ByteArray) -> QualityReport = { QualityReport(true) },
    ) = SlipScanner(ex, store(), quota, q)

    @Test
    fun `good photo becomes confident review lines with the customer hint`() = runTest {
        val r = scanner(FakeExtractor(Result.success(good))).scan(byteArrayOf(1)) as ScanOutcome.Ready
        assertEquals("Anh Ba", r.customerName)
        assertEquals(LineStatus.CONFIDENT, r.lines.single().status)
    }

    @Test
    fun `bad image is rejected before the model and before the quota`() = runTest {
        val ex = FakeExtractor(Result.success(good))
        val quota = DailyQuota(FakeQuotaStore(), clock, zone, 5)
        val r = scanner(ex, quota) { QualityReport(false, QualityIssue.TOO_BLURRY) }.scan(byteArrayOf(1))
        assertEquals(ScanOutcome.BadImage(QualityIssue.TOO_BLURRY), r)
        assertEquals(0, ex.calls)
        assertEquals(5, quota.remaining())
    }

    @Test
    fun `exhausted quota skips the model`() = runTest {
        val ex = FakeExtractor(Result.success(good))
        assertEquals(
            ScanOutcome.QuotaExceeded,
            scanner(ex, DailyQuota(FakeQuotaStore(), clock, zone, 0)).scan(byteArrayOf(1)),
        )
        assertEquals(0, ex.calls)
    }

    @Test
    fun `not a slip and empty slips are reported`() = runTest {
        assertEquals(
            ScanOutcome.NotASlip,
            scanner(FakeExtractor(Result.success("""{"isSlip":false,"lines":[]}"""))).scan(byteArrayOf(1)),
        )
        assertEquals(
            ScanOutcome.NotASlip,
            scanner(FakeExtractor(Result.success("""{"lines":[]}"""))).scan(byteArrayOf(1)),
        )
    }

    @Test
    fun `malformed json is retried once within one quota unit`() = runTest {
        val ex = FakeExtractor(Result.success("không phải json"), Result.success(good))
        val quota = DailyQuota(FakeQuotaStore(), clock, zone, 5)
        assertTrue(scanner(ex, quota).scan(byteArrayOf(1)) is ScanOutcome.Ready)
        assertEquals(2, ex.calls)
        assertEquals(4, quota.remaining())
    }

    @Test
    fun `two malformed answers fail without a third call`() = runTest {
        val ex = FakeExtractor(Result.success("xxx"))
        assertTrue(scanner(ex).scan(byteArrayOf(1)) is ScanOutcome.Failed)
        assertEquals(2, ex.calls)
    }

    @Test
    fun `network failure fails without retry`() = runTest {
        val ex = FakeExtractor(Result.failure(IOException("offline")))
        assertTrue(scanner(ex).scan(byteArrayOf(1)) is ScanOutcome.Failed)
        assertEquals(1, ex.calls)
    }

    @Test
    fun `purchase scan passes PURCHASE mode and extracts supplierName and unitCost`() = runTest {
        val purchaseJson = """
            {"isSlip":true,"supplierName":"Cadivi","lines":[{"text":"Dây điện 2.5 2 cuộn 190000","name":"Dây điện 2.5","qty":"2","unit":"cuộn","unitCost":190000,"confidence":0.95}]}
        """.trimIndent()
        val ex = FakeExtractor(Result.success(purchaseJson))
        val r = scanner(ex).scan(byteArrayOf(1), mode = SlipMode.PURCHASE) as ScanOutcome.Ready
        assertEquals(SlipMode.PURCHASE, ex.lastMode)
        assertEquals(SlipMode.PURCHASE, r.mode)
        assertEquals("Cadivi", r.supplierName)
        assertEquals(190_000L, r.lines.single().unitCost)
    }
}
