package com.example.hitasshop.domain.slip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SlipParserTest {
    private fun ok(s: String) = SlipParser.parse(s).getOrThrow()

    @Test
    fun `parses a clean response`() {
        val r = ok(
            """{"isSlip":true,"customerName":"Anh Ba","lines":[{"text":"dây 2.5 3 cuộn","name":"dây 2.5","qty":"3","unit":"cuộn","confidence":0.9}]}""",
        )
        assertEquals(
            RawSlip(
                isSlip = true,
                customerName = "Anh Ba",
                lines = listOf(RawSlipLine(1, "dây 2.5 3 cuộn", "dây 2.5", "3", "cuộn", 0.9)),
            ),
            r,
        )
    }

    @Test
    fun `strips markdown fences and ignores unknown keys`() {
        val r = ok("```json\n{\"isSlip\":true,\"extra\":1,\"lines\":[{\"name\":\"A\",\"qty\":\"1\",\"note\":\"x\"}]}\n```")
        assertEquals("A", r.lines.single().name)
    }

    @Test
    fun `numeric qty, missing fields and confidence defaults`() {
        val l = ok("""{"lines":[{"name":"A","qty":1.5}]}""").lines.single()
        assertEquals("1.5", l.qtyText)
        assertEquals("", l.unitText)
        assertEquals(0.5, l.confidence, 1e-9)
    }

    @Test
    fun `confidence is clamped`() {
        val ls = ok("""{"lines":[{"name":"A","qty":"1","confidence":7},{"name":"B","qty":"1","confidence":-2}]}""").lines
        assertEquals(listOf(1.0, 0.0), ls.map { it.confidence })
    }

    @Test
    fun `empty rows are dropped but row index keeps the original position`() {
        val r = ok("""{"lines":[{"name":"","qty":""},{"name":"B","qty":"2"}]}""")
        assertEquals(listOf(2), r.lines.map { it.rowIndex })
    }

    @Test
    fun `isSlip false means no lines and missing isSlip follows the lines`() {
        assertTrue(ok("""{"isSlip":false,"lines":[{"name":"A","qty":"1"}]}""").lines.isEmpty())
        assertFalse(ok("""{"lines":[]}""").isSlip)
        assertTrue(ok("""{"lines":[{"name":"A","qty":"1"}]}""").isSlip)
    }

    @Test
    fun `malformed json and non-object roots fail`() {
        assertTrue(SlipParser.parse("không phải json").isFailure)
        assertTrue(SlipParser.parse("[1,2]").isFailure)
    }
}
