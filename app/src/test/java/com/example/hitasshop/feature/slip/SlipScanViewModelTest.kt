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
import com.example.hitasshop.domain.slip.SlipMode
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
    ): Triple<SlipScanViewModel, PendingSaleLines, PendingPurchaseLines> {
        val s = store()
        val pending = PendingSaleLines()
        val pendingPurchase = PendingPurchaseLines()
        val scanner = SlipScanner(
            extractor = object : SlipExtractor {
                override suspend fun extract(jpeg: ByteArray, mode: SlipMode): Result<String> = Result.success(json)
            },
            products = s,
            quota = DailyQuota(FakeQuotaStore(), clock, zone),
            quality = { quality },
        )
        return Triple(SlipScanViewModel(scanner, s, pending, pendingPurchase), pending, pendingPurchase)
    }

    @Test
    fun `scan parses lines into review, allows edit, and queues lines into PendingSaleLines`() = runTest {
        val json = """
            {"isSlip": true, "customerName": "Anh Ba", "lines": [
              {"text": "3 m day dien 2.5", "name": "Dây điện 2.5", "qty": "3", "unit": "m", "confidence": 0.95},
              {"text": "2 mon la", "name": "Hàng lạ", "qty": "2", "unit": "cái", "confidence": 0.5}
            ]}
        """.trimIndent()
        val (viewModel, pending, _) = vm(json)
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
        val (viewModel, _, _) = vm("{}", QualityReport(ok = false, issue = QualityIssue.TOO_DARK))
        viewModel.scan(byteArrayOf(1, 2, 3))
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state is SlipScanUiState.Error)
        assertFalse(viewModel.confirmToCart())
    }

    @Test
    fun `purchase scan learns alias when linked manually and auto-creates unmatched items without duplicating aliases`() = runTest {
        val json = """
            {"isSlip": true, "supplierName": "Ngọc Vinh", "lines": [
              {"text": "2 cuon dd 2.5", "name": "Dây nguồn 2.5 Đặc biệt", "qty": "2", "unit": "cuộn", "unitCost": 195000, "confidence": 0.95},
              {"text": "35 cai de am don sino", "name": "Đế âm ĐƠN SINO", "qty": "35", "unit": "cái", "unitCost": 2465, "confidence": 0.9},
              {"text": "5 cai de am don sino", "name": "de am don sino", "qty": "5", "unit": "cái", "unitCost": 2465, "confidence": 0.9}
            ]}
        """.trimIndent()
        val s = store()
        s.upsert(
            Product(
                id = "p_wire_alias",
                name = "Dây điện Cadivi 2.5",
                category = "Đồ điện",
                units = listOf(UnitDef("roll", "cuộn", 1)),
                purchaseUnitId = "roll",
                aliases = listOf("Dây nguồn 2.5 Đặc biệt"),
                stockBase = 5L,
            ),
        )
        val pending = PendingSaleLines()
        val pendingPurchase = PendingPurchaseLines()
        val scanner = SlipScanner(
            extractor = object : SlipExtractor {
                override suspend fun extract(jpeg: ByteArray, mode: SlipMode): Result<String> = Result.success(json)
            },
            products = s,
            quota = DailyQuota(FakeQuotaStore(), clock, zone),
            quality = { QualityReport(ok = true) },
        )
        val viewModel = SlipScanViewModel(scanner, s, pending, pendingPurchase)
        viewModel.setMode(SlipMode.PURCHASE)
        viewModel.scan(byteArrayOf(1, 2, 3))
        advanceUntilIdle()

        val review = viewModel.state.value as SlipScanUiState.Review
        assertEquals(SlipMode.PURCHASE, review.mode)
        assertEquals("Ngọc Vinh", review.supplierName)
        // Line 0 matched by alias, lines 1 & 2 unmatched but ready to auto-create in PURCHASE mode
        assertEquals("p_wire_alias", review.lines[0].product?.id)
        assertEquals(3, review.validCount)

        // Link line 1's alias test: manually pick p2 on a fresh scan to verify alias learning
        val p2 = viewModel.catalog.value.first { it.id == "p2" }
        viewModel.selectProduct(0, p2)
        advanceUntilIdle()
        assertTrue(s.get("p2")!!.aliases.contains("Dây nguồn 2.5 Đặc biệt"))

        assertTrue(viewModel.confirmToPurchase())
        advanceUntilIdle()

        val payload = pendingPurchase.consume()
        assertNotNull(payload)
        assertEquals("Ngọc Vinh", payload!!.supplierName)
        assertEquals(3, payload.lines.size)
        // Line 1 auto-created Đế âm ĐƠN SINO, Line 2 deduplicated to same auto-created product ID!
        assertEquals(payload.lines[1].productId, payload.lines[2].productId)
        val created = s.get(payload.lines[1].productId)!!
        assertEquals("Đế âm ĐƠN SINO", created.name)
        assertEquals(2_465L, created.currentCost?.amount)
    }

    @Test
    fun `setDiscountText recalculates net unitCost while preserving grossUnitCost and forwards to PendingPurchaseLines`() = runTest {
        val json = """
            {
              "isSlip": true,
              "supplierName": "Ngọc Vinh",
              "lines": [
                {"text": "Dây điện 2.5 12 cuộn 128000", "name": "Dây điện Cadivi 2.5", "qty": "12", "unit": "cuộn", "unitCost": 128000, "confidence": 0.95}
              ]
            }
        """.trimIndent()
        val s = store()
        val pending = PendingSaleLines()
        val pendingPurchase = PendingPurchaseLines()
        val scanner = SlipScanner(
            extractor = object : SlipExtractor {
                override suspend fun extract(jpeg: ByteArray, mode: SlipMode): Result<String> = Result.success(json)
            },
            products = s,
            quota = DailyQuota(FakeQuotaStore(), clock, zone),
            quality = { QualityReport(ok = true) },
        )
        val viewModel = SlipScanViewModel(scanner, s, pending, pendingPurchase)
        viewModel.setMode(SlipMode.PURCHASE)
        viewModel.scan(byteArrayOf(1, 2, 3))
        advanceUntilIdle()

        viewModel.setDiscountText(0, "52")
        val review = viewModel.state.value as SlipScanUiState.Review
        val line = review.lines.single()
        assertEquals(128_000L, line.grossUnitCost)
        assertEquals("128000", line.unitCostText)
        assertEquals(52.0, line.discountPercent, 1e-6)
        assertEquals("52", line.discountText)
        assertEquals(61_440L, line.unitCost)

        assertTrue(viewModel.confirmToPurchase())
        val payload = pendingPurchase.consume()!!
        val draft = payload.lines.single()
        assertEquals(61_440L, draft.unitCost)
        assertEquals(128_000L, draft.grossUnitCost)
        assertEquals(52.0, draft.discountPercent, 1e-6)
    }

    @Test
    fun `confirmToCart auto-learns abbreviation alias when user confirms matched product`() = runTest {
        val json = """
            {
              "isSlip": true,
              "customerName": "Anh Tư",
              "lines": [
                {"text": "dd cadivi 2.5 2 cuộn", "name": "dd Cadivi 2.5", "qty": "2", "unit": "cuộn", "confidence": 0.9}
              ]
            }
        """.trimIndent()
        val s = store()
        s.upsert(
            Product(
                id = "p_cadivi",
                name = "Dây điện Cadivi 2.5",
                category = "Đồ điện",
                units = listOf(UnitDef("roll", "cuộn", 1)),
                purchaseUnitId = "roll",
                aliases = emptyList(),
                stockBase = 10L,
            ),
        )
        val pending = PendingSaleLines()
        val scanner = SlipScanner(
            extractor = object : SlipExtractor {
                override suspend fun extract(jpeg: ByteArray, mode: SlipMode): Result<String> = Result.success(json)
            },
            products = s,
            quota = DailyQuota(FakeQuotaStore(), clock, zone),
            quality = { QualityReport(ok = true) },
        )
        val viewModel = SlipScanViewModel(scanner, s, pending)
        viewModel.scan(byteArrayOf(1, 2, 3))
        advanceUntilIdle()

        val review = viewModel.state.value as SlipScanUiState.Review
        assertEquals("p_cadivi", review.lines.single().product?.id)
        assertTrue(viewModel.confirmToCart())
        advanceUntilIdle()

        val payload = pending.consume()!!
        assertEquals("Anh Tư", payload.customerName)
        assertEquals("p_cadivi", payload.lines.single().productId)
        assertTrue(s.get("p_cadivi")!!.aliases.contains("dd Cadivi 2.5"))
    }
}
