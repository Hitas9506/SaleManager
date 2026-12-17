package com.example.salemanager.domain.import

import com.example.salemanager.domain.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductCsvServiceTest {

    @Test
    fun `parses UTF-8 BOM, quoted fields, aliases, and classifies NEW vs UPDATE by alias`() {
        val existingWire = Fixtures.wire().copy(
            id = "p1",
            name = "Dây điện Cadivi 2.5",
            aliases = listOf("dd 2.5"),
        )
        val csv = CsvCodec.write(
            listOf(
                ProductCsvService.CANONICAL_HEADER,
                listOf("Dây nguồn Cadivi 2.5", "dd 2.5; day 2.5", "Đồ điện", "cuộn", "240000", "185000", "5"),
                listOf("Đế âm ĐƠN SINO", "S2157; đế đơn", "Đồ điện", "cái", "5000", "2500", "30"),
            ),
            includeBom = true,
        )

        val preview = ProductCsvService.parsePreview(csv, listOf(existingWire))
        assertTrue(preview.canImport)
        assertEquals(2, preview.validCount)
        assertEquals(0, preview.invalidCount)

        val row0 = preview.rows[0].value!!
        assertEquals(ProductCsvService.Action.UPDATE, row0.action)
        assertEquals("p1", row0.matchedProduct?.id)

        val updated = ProductCsvService.buildUpdatedProduct(existingWire, row0)
        assertTrue(updated.aliases.contains("Dây nguồn Cadivi 2.5"))
        assertTrue(updated.aliases.contains("day 2.5"))

        val row1 = preview.rows[1].value!!
        assertEquals(ProductCsvService.Action.NEW, row1.action)
        val created = ProductCsvService.buildNewProduct(row1)
        assertEquals("Đế âm ĐƠN SINO", created.name)
        assertEquals(listOf("S2157", "đế đơn"), created.aliases)
        assertEquals(30L, created.stockBase)
        assertEquals(2_500L, created.currentCost?.amount)
    }

    @Test
    fun `templateCsv round-trips cleanly and rejects missing sellPrice on new item or duplicate rows`() {
        val template = ProductCsvService.templateCsv()
        val templatePreview = ProductCsvService.parsePreview(template, emptyList())
        assertTrue(templatePreview.canImport)
        assertEquals(2, templatePreview.validCount)

        val invalidCsv = """
            Tên hàng,Tên gọi khác,Danh mục,Đơn vị,Giá bán,Giá nhập,Tồn kho
            Món A,a1,Đồ điện,cái,0,1000,5
            Món B,b1,Đồ điện,cái,10000,5000,2
            món b,b2,Đồ điện,cái,12000,6000,1
        """.trimIndent()
        val p = ProductCsvService.parsePreview(invalidCsv, emptyList())
        assertTrue(p.canImport)
        assertEquals(1, p.validCount)
        assertEquals(2, p.invalidCount)
        assertFalse(p.rows[0].isValid)
        assertTrue(p.rows[2].errors.any { it.contains("Trùng") })
    }

    @Test
    fun `exportCsv includes UTF-8 BOM and product aliases`() {
        val p = Fixtures.wire().copy(name = "Công tắc đơn", aliases = listOf("CT1", "công tắc 1"))
        val exported = ProductCsvService.exportCsv(listOf(p))
        assertTrue(exported.startsWith(CsvCodec.UTF8_BOM))
        val parsed = CsvCodec.parse(exported)
        assertEquals(ProductCsvService.CANONICAL_HEADER, parsed[0])
        assertEquals("Công tắc đơn", parsed[1][0])
        assertEquals("CT1; công tắc 1", parsed[1][1])
    }
}
