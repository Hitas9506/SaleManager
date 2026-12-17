package com.example.salemanager.domain.slip

import com.example.salemanager.domain.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Test

class SlipEvaluatorTest {
    private fun line(p: String?, q: Long?, st: LineStatus = LineStatus.CONFIDENT) = ReviewLine(
        rowIndex = 1,
        rawText = "",
        rawName = "",
        unitText = "",
        qtyText = "",
        candidates = emptyList(),
        product = p?.let { Fixtures.wire().copy(id = it) },
        unit = null,
        qtyBase = q,
        status = st,
        issues = emptySet(),
    )

    private fun case(vararg t: Pair<String, Long>) =
        SlipCase("c", t.map { TruthLine(it.first, it.second) })

    @Test
    fun `perfect slip`() {
        val s = SlipEvaluator.scoreSlip(case("p1" to 300, "p2" to 1000), listOf(line("p1", 300), line("p2", 1000)))
        assertEquals(SlipScore("c", 2, 2, 2, 2, 2), s)
    }

    @Test
    fun `extra lines and wrong quantities both cost accuracy`() {
        val s = SlipEvaluator.scoreSlip(case("p1" to 300), listOf(line("p1", 300), line("p9", 100)))
        assertEquals(1, s.correct)
        assertEquals(2, s.predictedCount)
        assertEquals(0.5, SlipEvaluator.report(listOf(s)).lineAccuracy, 1e-9)
    }

    @Test
    fun `duplicate truth lines are matched as a multiset`() {
        val s = SlipEvaluator.scoreSlip(case("p1" to 100, "p1" to 100), listOf(line("p1", 100)))
        assertEquals(1, s.correct)
        assertEquals(2, s.truthCount)
    }

    @Test
    fun `lines without product or quantity are never correct`() {
        val s = SlipEvaluator.scoreSlip(
            case("p1" to 100),
            listOf(line(null, null, LineStatus.UNMATCHED), line("p1", null, LineStatus.NEEDS_REVIEW)),
        )
        assertEquals(0, s.correct)
    }

    @Test
    fun `report aggregates lines, slips and confident precision`() {
        val a = SlipEvaluator.scoreSlip(case("p1" to 300, "p2" to 1000), listOf(line("p1", 300), line("p2", 1000)))
        val b = SlipEvaluator.scoreSlip(case("p1" to 300, "p2" to 1000), listOf(line("p1", 300), line("p2", 2000)))
        val r = SlipEvaluator.report(listOf(a, b))
        assertEquals(0.75, r.lineAccuracy, 1e-9)
        assertEquals(0.5, r.slipAccuracy, 1e-9)
        assertEquals(0.75, r.confidentPrecision, 1e-9)
    }

    @Test
    fun `empty report is all zero`() {
        assertEquals(0.0, SlipEvaluator.report(emptyList()).lineAccuracy, 0.0)
    }
}
