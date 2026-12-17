package com.example.salemanager.domain.slip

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

    @Test
    fun `parses purchase invoice supplierName and integer or formatted unitCost`() {
        val r = ok(
            """{
                "isSlip": true,
                "supplierName": "Công ty Cadivi",
                "lines": [
                    {"text": "Dây 2.5 5 cuộn 180k", "name": "Dây 2.5", "qty": "5", "unit": "cuộn", "unitCost": 180000, "confidence": 0.95},
                    {"text": "Ổ cắm 10 cái 42.000đ", "name": "Ổ cắm", "qty": "10", "unit": "cái", "unitCost": "42.000 đ", "confidence": 0.85}
                ]
            }""".trimIndent(),
        )
        assertEquals("Công ty Cadivi", r.supplierName)
        assertEquals(180_000L, r.lines[0].unitCost)
        assertEquals(42_000L, r.lines[1].unitCost)
    }

    @Test
    fun `extracts json object surrounded by prose`() {
        val r = ok("""Đây là kết quả đọc hóa đơn: {"isSlip":true,"supplierName":"Ngọc Vinh","lines":[{"name":"Ruột 20","qty":"12","unit":"cuộn","unitCost":61440,"confidence":0.9}]} Cảm ơn bạn.""")
        assertEquals("Ngọc Vinh", r.supplierName)
        assertEquals(61_440L, r.lines.single().unitCost)
    }

    @Test
    fun `parses discountPercent and lineTotal in various formats`() {
        val r = ok(
            """{
                "isSlip": true,
                "supplierName": "Ngọc Vinh",
                "lines": [
                    {"name": "Ruột 20", "qty": "12", "unit": "cuộn", "unitCost": 128000, "discountPercent": 52, "lineTotal": 737280},
                    {"name": "Tủ điện 2-4 đường", "qty": "4", "unit": "cái", "unitCost": 117000, "discountPercent": "41,5%", "lineTotal": 273780},
                    {"name": "Ổ cắm", "qty": "2", "unit": "cái", "unitCost": 50000}
                ]
            }""".trimIndent(),
        )
        assertEquals(52.0, r.lines[0].discountPercent, 1e-6)
        assertEquals(737_280L, r.lines[0].lineTotal)
        assertEquals(41.5, r.lines[1].discountPercent, 1e-6)
        assertEquals(273_780L, r.lines[1].lineTotal)
        assertEquals(0.0, r.lines[2].discountPercent, 1e-6)
        assertEquals(null, r.lines[2].lineTotal)
    }
}
