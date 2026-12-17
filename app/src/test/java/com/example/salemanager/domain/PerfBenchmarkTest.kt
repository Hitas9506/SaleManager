package com.example.salemanager.domain

import com.example.salemanager.domain.assistant.ProductMatcher
import com.example.salemanager.domain.catalog.CatalogFilter
import com.example.salemanager.domain.catalog.StockFilter
import com.example.salemanager.domain.model.Product
import org.junit.Test

class PerfBenchmarkTest {
    @Test
    fun benchmarkSearchAndCatalogFilter() {
        val base = Fixtures.wire()
        val products = (1..500).map { i ->
            base.copy(
                id = "p_$i",
                name = "Dây điện Cadivi $i.5mm cuộn $i",
                category = if (i % 2 == 0) "Đồ điện" else "Ống nước",
                aliases = listOf("dd $i", "day dien $i"),
                location = "Kệ A${i % 10}",
            )
        }
        val queries = listOf("day dien 25", "dd 100", "cadivi 42", "ke a5", "ong nuoc")
        // Warmup
        ProductMatcher.search("day dien", products, limit = 10)

        val t0 = System.nanoTime()
        repeat(50) { r ->
            CatalogFilter.apply(products, queries[r % queries.size], null, StockFilter.IN_STOCK)
        }
        val elapsedMs = (System.nanoTime() - t0) / 1_000_000.0
        println("BENCHMARK CatalogFilter+ProductMatcher (500 products x 50 queries): ${"%.2f".format(elapsedMs)} ms")
    }
}
