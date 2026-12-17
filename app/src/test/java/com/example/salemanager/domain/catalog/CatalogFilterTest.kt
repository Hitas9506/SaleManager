package com.example.salemanager.domain.catalog

import com.example.salemanager.domain.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogFilterTest {
    private val a = Fixtures.wire().copy(category = "Đồ điện")
    private val b = a.copy(id = "p2", name = "Ổ cắm đôi", stockBase = 0, stockValue = 0)
    private val c = a.copy(id = "p3", name = "Sơn trắng", category = "Sơn", stockBase = -5, stockValue = 0)
    private val all = listOf(c, b, a)

    private fun ids(q: String = "", cat: String? = null, st: StockFilter = StockFilter.ALL) =
        CatalogFilter.apply(all, q, cat, st).map { it.id }

    @Test
    fun `blank query lists everything sorted by folded name`() {
        assertEquals(listOf("p1", "p2", "p3"), ids())
    }

    @Test
    fun `query ignores accents`() {
        assertEquals(listOf("p2"), ids("o cam"))
    }

    @Test
    fun `category and stock filters combine with the query`() {
        assertEquals(listOf("p3"), ids(cat = "Sơn"))
        assertEquals(listOf("p1"), ids(st = StockFilter.IN_STOCK))
        assertEquals(listOf("p2"), ids(st = StockFilter.OUT_OF_STOCK))
        assertEquals(listOf("p3"), ids(st = StockFilter.NEGATIVE))
        assertTrue(ids("son", cat = "Đồ điện").isEmpty())
    }

    @Test
    fun `categories are distinct, non blank and sorted`() {
        assertEquals(listOf("Đồ điện", "Sơn"), CatalogFilter.categories(all + a.copy(id = "p4", category = "")))
    }
}
