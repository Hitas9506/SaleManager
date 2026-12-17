package com.example.salemanager.domain.assistant

import com.example.salemanager.domain.Fixtures
import com.example.salemanager.domain.model.PriceKind
import com.example.salemanager.domain.model.PriceRule
import com.example.salemanager.domain.model.PriceTier
import com.example.salemanager.domain.model.Product
import com.example.salemanager.domain.model.UnitDef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleBasedSuggesterTest {
    private fun p(
        id: String,
        name: String,
        price: Long?,
        cat: String = "Đồ điện",
        stock: Long = 1000,
        unit: String = "m",
    ): Product = Fixtures.wire().copy(
        id = id,
        name = name,
        category = cat,
        stockBase = stock,
        units = listOf(UnitDef("base", "cm", 1), UnitDef("u-$unit", unit, 100)),
        prices = if (price == null) emptyList() else listOf(
            PriceRule("u-$unit", PriceTier.RETAIL, PriceKind.FIXED, price),
        ),
    )

    private val target = p("t", "Dây A", 25_000)

    private fun ids(vararg others: Product, limit: Int = 3) =
        RuleBasedSuggester.alternatives(target, PriceTier.RETAIL, listOf(target) + others, limit)
            .map { it.product.id }

    @Test
    fun `excludes self, other categories, out of stock, no price and other units`() {
        assertEquals(
            listOf("ok"),
            ids(
                p("ok", "B", 26_000),
                p("c", "C", 25_000, cat = "Nước"),
                p("z", "Z", 25_000, stock = 0),
                p("n", "N", 25_000, stock = -5),
                p("x", "X", null),
                p("k", "K", 25_000, unit = "kg"),
            ),
        )
    }

    @Test
    fun `orders by nearest price then applies limit`() {
        assertEquals(
            listOf("a", "b"),
            ids(p("c", "C", 40_000), p("a", "A", 24_000), p("b", "B", 27_000), limit = 2),
        )
    }

    @Test
    fun `target without a price gives nothing`() {
        val noPrice = p("t2", "T2", null)
        assertTrue(
            RuleBasedSuggester.alternatives(noPrice, PriceTier.RETAIL, listOf(noPrice, p("a", "A", 1_000)), 3)
                .isEmpty(),
        )
    }
}
