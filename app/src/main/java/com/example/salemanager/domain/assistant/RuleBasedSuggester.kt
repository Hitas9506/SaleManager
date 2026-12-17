package com.example.salemanager.domain.assistant

import com.example.salemanager.domain.PriceResolver
import com.example.salemanager.domain.model.PriceTier
import com.example.salemanager.domain.model.Product
import kotlin.math.abs

data class Alternative(
    val product: Product,
    val unitId: String,
    val unitName: String,
    val price: Long,
)

object RuleBasedSuggester {
    fun alternatives(
        target: Product,
        tier: PriceTier,
        all: List<Product>,
        limit: Int = 3,
    ): List<Alternative> {
        if (limit <= 0) return emptyList()
        val refUnit = target.units
            .sortedBy { it.factor }
            .firstOrNull { PriceResolver.price(target, it.id, tier) != null }
            ?: return emptyList()
        val targetPrice = PriceResolver.price(target, refUnit.id, tier) ?: return emptyList()

        return all
            .asSequence()
            .filter { it.id != target.id && it.category == target.category && it.stockBase > 0L }
            .mapNotNull { candidate ->
                val unit = candidate.units.firstOrNull { it.name.equals(refUnit.name, ignoreCase = true) }
                    ?: return@mapNotNull null
                val price = PriceResolver.price(candidate, unit.id, tier) ?: return@mapNotNull null
                Alternative(candidate, unit.id, unit.name, price)
            }
            .sortedWith(compareBy<Alternative> { abs(it.price - targetPrice) }.thenBy { it.product.name })
            .take(limit)
            .toList()
    }
}
