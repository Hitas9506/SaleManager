package com.example.hitasshop.domain.slip

import com.example.hitasshop.domain.Fixtures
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
}
