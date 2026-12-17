package com.example.salemanager.data.excel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class XlsxReaderTest {
    private fun read(vararg rows: List<Any?>) =
        XlsxReader.read(ByteArrayInputStream(XlsxFixture.build(rows.toList())))

    @Test
    fun `reads text and numbers`() {
        val r = read(listOf("Mã", "Tên", "Giá"), listOf("D25", "Dây điện 2.5", 230000))
        assertEquals(listOf("Mã", "Tên", "Giá"), r[0])
        assertEquals(listOf("D25", "Dây điện 2.5", "230000"), r[1])
    }

    @Test
    fun `missing cells become empty strings and keep column positions`() {
        val r = read(listOf("A", null, "C"))
        assertEquals(listOf("A", "", "C"), r[0])
    }

    @Test
    fun `blank rows keep their position`() {
        val r = read(listOf("Bảng giá"), emptyList(), listOf("Mã", "Giá"), listOf("D25", 1))
        assertEquals(4, r.size)
        assertTrue(r[1].all { it.isEmpty() })
        assertEquals("D25", r[3][0])
    }

    @Test
    fun `scientific notation numbers become plain digits`() {
        val r = XlsxReader.read(ByteArrayInputStream(XlsxFixture.buildRaw(listOf("A1" to "1.5E5"))))
        assertEquals("150000", r[0][0])
    }
}
