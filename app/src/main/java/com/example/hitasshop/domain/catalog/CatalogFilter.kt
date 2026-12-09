package com.example.hitasshop.domain.catalog

import com.example.hitasshop.domain.TextFold
import com.example.hitasshop.domain.assistant.ProductMatcher
import com.example.hitasshop.domain.model.Product

enum class StockFilter { ALL, IN_STOCK, OUT_OF_STOCK, NEGATIVE }

object CatalogFilter {
    fun apply(
        products: List<Product>,
        query: String,
        category: String?,
        stock: StockFilter,
    ): List<Product> {
        val foldedQuery = TextFold.fold(query)
        val searched = if (foldedQuery.isEmpty()) {
            products.sortedBy { TextFold.fold(it.name) }
        } else {
            val tokens = foldedQuery.split(' ').filter { it.isNotEmpty() }
            ProductMatcher.search(query, products, limit = Int.MAX_VALUE)
                .filter { product ->
                    val haystack = buildList {
                        add(product.name)
                        add(product.category)
                        addAll(product.aliases)
                        addAll(product.specs.values)
                        addAll(product.supplierCodes.values)
                    }.joinToString(" ") { TextFold.fold(it) }
                    tokens.all { haystack.contains(it) }
                }
        }
        return searched.filter { product ->
            val catOk = category == null || product.category == category
            val stockOk = when (stock) {
                StockFilter.ALL -> true
                StockFilter.IN_STOCK -> product.stockBase > 0L
                StockFilter.OUT_OF_STOCK -> product.stockBase == 0L
                StockFilter.NEGATIVE -> product.stockBase < 0L
            }
            catOk && stockOk
        }
    }

    fun categories(products: List<Product>): List<String> =
        products.asSequence()
            .map { it.category.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sortedBy { TextFold.fold(it) }
            .toList()
}
