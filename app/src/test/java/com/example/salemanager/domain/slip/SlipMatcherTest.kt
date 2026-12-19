package com.example.salemanager.domain.slip

import com.example.salemanager.domain.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SlipMatcherTest {
    private val p1 = Fixtures.wire().copy(category = "Đồ điện", aliases = listOf("dd 2.5"))
    private val p2 = p1.copy(id = "p2", name = "Dây điện 2.5 đôi", aliases = emptyList())
    private val p3 = p1.copy(id = "p3", name = "Công tắc đôi", aliases = emptyList())
    private val catalog = listOf(p1, p2, p3)

    private fun raw(name: String, qty: String, unit: String, conf: Double = 0.9) =
        RawSlip(true, "", listOf(RawSlipLine(1, "$name $qty $unit", name, qty, unit, conf)))

    private fun one(name: String, qty: String, unit: String, conf: Double = 0.9) =
        SlipMatcher.match(raw(name, qty, unit, conf), catalog).single()

    @Test
    fun `exact name with unit and quantity is confident`() {
        val l = one("Dây điện 2.5", "3", "cuộn")
        assertEquals(LineStatus.CONFIDENT, l.status)
        assertEquals("p1", l.product!!.id)
        assertEquals(3000L, l.qtyBase)
    }

    @Test
    fun `a learned alias matches confidently`() {
        assertEquals(LineStatus.CONFIDENT, one("dd 2.5", "2", "cuộn").status)
    }

    @Test
    fun `generic name that fits two products is not auto-picked`() {
        val l = one("dây điện", "2", "m")
        assertEquals(LineStatus.NEEDS_REVIEW, l.status)
        assertTrue(LineIssue.AMBIGUOUS_PRODUCT in l.issues)
        assertEquals(listOf("p1", "p2"), l.candidates.map { it.product.id })
        assertEquals("p1", l.product!!.id)
    }

    @Test
    fun `unknown product is unmatched with nothing guessed`() {
        val l = one("máy khoan", "1", "cái")
        assertEquals(LineStatus.UNMATCHED, l.status)
        assertNull(l.product)
        assertNull(l.qtyBase)
    }

    @Test
    fun `vietnamese decimal comma and metre synonym`() {
        assertEquals(150L, one("Dây điện 2.5", "1,5", "mét").qtyBase)
    }

    @Test
    fun `unreadable or fractional quantities are never defaulted`() {
        listOf("0,005", "abc", "").forEach {
            val l = one("Dây điện 2.5", it, "m")
            assertNull(it, l.qtyBase)
            assertTrue(LineIssue.QTY_UNREADABLE in l.issues)
            assertEquals(LineStatus.NEEDS_REVIEW, l.status)
        }
    }

    @Test
    fun `missing unit is assumed as the smallest priced unit and flagged`() {
        val l = one("Dây điện 2.5", "3", "")
        assertEquals("m", l.unit!!.id)
        assertEquals(300L, l.qtyBase)
        assertTrue(LineIssue.UNIT_ASSUMED in l.issues)
    }

    @Test
    fun `unknown unit text is flagged and gives no quantity`() {
        val l = one("Dây điện 2.5", "3", "tạ")
        assertNull(l.unit)
        assertNull(l.qtyBase)
        assertTrue(LineIssue.UNIT_UNKNOWN in l.issues)
    }

    @Test
    fun `low text confidence needs review even when everything else fits`() {
        val l = one("Dây điện 2.5", "3", "cuộn", conf = 0.3)
        assertEquals(setOf(LineIssue.LOW_TEXT_CONFIDENCE), l.issues)
    }

    @Test
    fun `purchase mode keeps scanned unitCost cleanly when present`() {
        val raw = RawSlip(
            isSlip = true,
            customerName = "",
            supplierName = "Cadivi",
            lines = listOf(RawSlipLine(1, "Dây điện 2.5 2 cuộn 195.000", "Dây điện 2.5", "2", "cuộn", 0.95, unitCost = 195_000L)),
        )
        val matched = SlipMatcher.match(raw, catalog, mode = SlipMode.PURCHASE).single()
        assertEquals(LineStatus.CONFIDENT, matched.status)
        assertEquals(195_000L, matched.unitCost)
        assertEquals("195000", matched.unitCostText)
    }

    @Test
    fun `purchase mode falls back to existing cost and flags COST_MISSING for verification`() {
        val raw = RawSlip(
            isSlip = true,
            customerName = "",
            supplierName = "Cadivi",
            lines = listOf(RawSlipLine(1, "Dây điện 2.5 2 cuộn", "Dây điện 2.5", "2", "cuộn", 0.95, unitCost = null)),
        )
        val matched = SlipMatcher.match(raw, catalog, mode = SlipMode.PURCHASE).single()
        assertEquals(LineStatus.NEEDS_REVIEW, matched.status)
        assertTrue(LineIssue.COST_MISSING in matched.issues)
        assertEquals(200_000L, matched.unitCost)
    }

    @Test
    fun `purchase mode computes net unitCost from gross and discountPercent`() {
        val raw = RawSlip(
            isSlip = true,
            customerName = "",
            supplierName = "Ngọc Vinh",
            lines = listOf(
                RawSlipLine(1, "Ruột 20 12 cuộn 128000 52% 737280", "Dây điện 2.5", "12", "cuộn", 0.95, unitCost = 128_000L, discountPercent = 52.0, lineTotal = 737_280L),
                RawSlipLine(2, "Đế âm ĐƠN SINO 35 cái 4250 42% 86275", "Đế âm ĐƠN SINO", "35", "cái", 0.95, unitCost = 4_250L, discountPercent = 42.0, lineTotal = 86_275L),
            ),
        )
        val matched = SlipMatcher.match(raw, catalog, mode = SlipMode.PURCHASE)
        assertEquals(61_440L, matched[0].unitCost)
        assertEquals(128_000L, matched[0].grossUnitCost)
        assertEquals(52.0, matched[0].discountPercent, 1e-6)
        assertEquals("52", matched[0].discountText)

        assertEquals(2_465L, matched[1].unitCost)
        assertEquals(4_250L, matched[1].grossUnitCost)
        assertEquals(42.0, matched[1].discountPercent, 1e-6)
    }

    @Test
    fun `purchase mode avoids double discount when scanned unitCost already equals net`() {
        val raw = RawSlip(
            isSlip = true,
            customerName = "",
            supplierName = "Ngọc Vinh",
            lines = listOf(
                RawSlipLine(1, "Dây điện 2.5 12 cuộn 61440 52% 737280", "Dây điện 2.5", "12", "cuộn", 0.95, unitCost = 61_440L, discountPercent = 52.0, lineTotal = 737_280L),
            ),
        )
        val matched = SlipMatcher.match(raw, catalog, mode = SlipMode.PURCHASE).single()
        assertEquals(61_440L, matched.unitCost)
        assertEquals(128_000L, matched.grossUnitCost)
        assertEquals(52.0, matched.discountPercent, 1e-6)
    }

    @Test
    fun `purchase mode derives unitCost from lineTotal when unitCost is missing`() {
        val raw = RawSlip(
            isSlip = true,
            customerName = "",
            supplierName = "Ngọc Vinh",
            lines = listOf(
                RawSlipLine(1, "Dây điện 2.5 12 cuộn 52% 737280", "Dây điện 2.5", "12", "cuộn", 0.95, unitCost = null, discountPercent = 52.0, lineTotal = 737_280L),
            ),
        )
        val matched = SlipMatcher.match(raw, catalog, mode = SlipMode.PURCHASE).single()
        assertEquals(61_440L, matched.unitCost)
        assertEquals(128_000L, matched.grossUnitCost)
        assertEquals(52.0, matched.discountPercent, 1e-6)
    }

    @Test
    fun `reports stock shortage accurately when requested quantity exceeds stockBase`() {
        val lowStockWire = Fixtures.wire(stockBase = 2_000L, stockValue = 400_000L)
        val rawShort = RawSlip(
            isSlip = true,
            customerName = "",
            lines = listOf(RawSlipLine(1, "Dây điện 2.5 5 cuộn", "Dây điện 2.5", "5", "cuộn", 0.95)),
        )
        val shortLine = SlipMatcher.match(rawShort, listOf(lowStockWire), mode = SlipMode.SALE).single()
        assertTrue(shortLine.isStockShort)
        assertEquals(3_000L, shortLine.shortageBase)

        val okLine = SlipMatcher.match(
            RawSlip(true, "", listOf(RawSlipLine(1, "Dây điện 2.5 2 cuộn", "Dây điện 2.5", "2", "cuộn", 0.95))),
            listOf(lowStockWire),
            mode = SlipMode.SALE,
        ).single()
        assertTrue(!okLine.isStockShort)
        assertEquals(0L, okLine.shortageBase)
    }

    @Test
    fun `bang keo dien nano matches stored bang keo dien confidently`() {
        val tape = p1.copy(id = "p_tape", name = "Băng keo điện", aliases = emptyList())
        val raw = RawSlip(
            isSlip = true,
            customerName = "",
            supplierName = "NCC",
            lines = listOf(RawSlipLine(1, "Băng keo điện nano 10 cuộn 8000", "Băng keo điện nano", "10", "cuộn", 0.95, unitCost = 8_000L)),
        )
        val matched = SlipMatcher.match(raw, listOf(tape), mode = SlipMode.PURCHASE).single()
        assertEquals(LineStatus.CONFIDENT, matched.status)
        assertEquals("p_tape", matched.product?.id)
    }

    @Test
    fun `exact match wins confidently over shorter subset product`() {
        val tape = p1.copy(id = "p_tape", name = "Băng keo điện", aliases = emptyList())
        val tape3m = p1.copy(id = "p_3m", name = "Băng keo điện 3M", aliases = emptyList())
        val matched = SlipMatcher.match(raw("Băng keo điện 3M", "2", "cuộn"), listOf(tape, tape3m)).single()
        assertEquals(LineStatus.CONFIDENT, matched.status)
        assertEquals("p_3m", matched.product?.id)
    }
}
