package com.example.salemanager.domain.import

import com.example.salemanager.domain.model.ColumnMapping
import org.junit.Assert.assertEquals
import org.junit.Test

class PriceListParserTest {
    private val m = ColumnMapping(headerRows = 2, codeCol = 0, nameCol = 1, priceCol = 2, unitCol = 3)

    @Test
    fun `skips header rows, reports bad rows, ignores blank rows`() {
        val rows = listOf(
            listOf("Bảng giá T12"),
            listOf("Mã", "Tên", "Giá", "ĐVT"),
            listOf("D25", "Dây 2.5", "230.000", "cuộn"),
            emptyList(),
            listOf("D40", "Dây 4", "liên hệ", "cuộn"),
            listOf("", "Không mã", "1000", ""),
        )
        val r = PriceListParser.parse(rows, m)
        assertEquals(listOf(ImportRow(3, "D25", "Dây 2.5", 230_000, "cuộn")), r.rows)
        assertEquals(listOf(5, 6), r.skipped.map { it.rowNumber })
    }

    @Test
    fun `duplicate code keeps the later row and reports the earlier`() {
        val rows = listOf(listOf("D25", "a", "100", ""), listOf("D25", "a", "120", ""))
        val r = PriceListParser.parse(rows, m.copy(headerRows = 0))
        assertEquals(120L, r.rows.single().price)
        assertEquals(1, r.skipped.size)
    }
}
