package com.example.hitasshop.feature.slip

import com.example.hitasshop.data.memory.InMemoryStore
import com.example.hitasshop.domain.Fixtures
import com.example.hitasshop.domain.assistant.DailyQuota
import com.example.hitasshop.domain.assistant.FakeQuotaStore
import com.example.hitasshop.domain.model.PriceKind
import com.example.hitasshop.domain.model.PriceRule
import com.example.hitasshop.domain.model.PriceTier
import com.example.hitasshop.domain.model.Product
import com.example.hitasshop.domain.model.UnitDef
import com.example.hitasshop.domain.slip.QualityIssue
import com.example.hitasshop.domain.slip.QualityReport
import com.example.hitasshop.domain.slip.SlipExtractor
import com.example.hitasshop.domain.slip.SlipScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class SlipScanViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
    private val clock = Clock.fixed(Instant.parse("2026-12-09T03:00:00Z"), zone)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun store() = InMemoryStore().also {
        runBlocking {
            it.upsert(Fixtures.wire())
            it.upsert(
                Product(
                    id = "p2",
                    name = "Ổ cắm 3 lỗ",
                    category = "Đồ điện",
                    units = listOf(UnitDef("cai", "cái", 1)),
                    purchaseUnitId = "cai",
                    stockBase = 20L,
                    prices = listOf(PriceRule("cai", PriceTier.RETAIL, PriceKind.FIXED, 52_000L)),
                ),
            )
        }
    }

    private fun vm(
        json: String,
        quality: QualityReport = QualityReport(ok = true),
    ): Pair<SlipScanViewModel, PendingSaleLines> {
        val s = store()
        val pending = PendingSaleLines()
        val scanner = SlipScanner(
            extractor = object : SlipExtractor {
                override suspend fun extract(jpeg: ByteArray): Result<String> = Result.success(json)
            },
            products = s,
            quota = DailyQuota(FakeQuotaStore(), clock, zone),
            quality = { quality },
        )
        return SlipScanViewModel(scanner, s, pending) to pending
    }

    @Test
    fun `scan parses lines into review, allows edit, and queues lines into PendingSaleLines`() = runTest {
        val json = """
            {"isSlip": true, "customerName": "Anh Ba", "lines": [
              {"text": "3 m day dien 2.5", "name": "Dây điện 2.5", "qty": "3", "unit": "m", "confidence": 0.95},
              {"text": "2 mon la", "name": "Hàng lạ", "qty": "2", "unit": "cái", "confidence": 0.5}
            ]}
        """.trimIndent()
        val (viewModel, pending) = vm(json)
        viewModel.scan(byteArrayOf(1, 2, 3))
        advanceUntilIdle()

        val review = viewModel.state.value as SlipScanUiState.Review
        assertEquals(2, review.lines.size)
        assertEquals(1, review.validCount)

        val p2 = viewModel.catalog.value.first { it.id == "p2" }
        viewModel.selectProduct(1, p2)
        viewModel.setQtyText(1, "4")
        val updated = viewModel.state.value as SlipScanUiState.Review
        assertEquals(2, updated.validCount)

        assertTrue(viewModel.confirmToCart())
        val payload = pending.consume()
        assertNotNull(payload)
        assertEquals("Anh Ba", payload!!.customerName)
        assertEquals(2, payload.lines.size)
        assertEquals(300L, payload.lines[0].qtyBase)
        assertEquals(4L, payload.lines[1].qtyBase)
    }

    @Test
    fun `technical english errors are replaced by a readable vietnamese message`() {
        assertEquals(
            SlipScanViewModel.GENERIC_READ_ERROR,
            SlipScanViewModel.readableReason("Slip response root must be a JSON object"),
        )
        assertEquals(
            "Ảnh quá tối. Hãy chụp lại.",
            SlipScanViewModel.readableReason("Ảnh quá tối. Hãy chụp lại."),
        )
    }

    @Test
    fun `bad image produces readable error message and confirm returns false`() = runTest {
        val (viewModel, _) = vm("{}", QualityReport(ok = false, issue = QualityIssue.TOO_DARK))
        viewModel.scan(byteArrayOf(1, 2, 3))
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state is SlipScanUiState.Error)
        assertFalse(viewModel.confirmToCart())
    }
}
