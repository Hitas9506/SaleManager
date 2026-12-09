package com.example.hitasshop.domain.catalog

import com.example.hitasshop.domain.PriceResolver
import com.example.hitasshop.domain.model.PriceTier
import com.example.hitasshop.domain.model.Product
import com.example.hitasshop.domain.model.UnitDef

object DefaultUnit {
    fun pick(product: Product, tier: PriceTier): UnitDef {
        val sorted = product.units.sortedBy { it.factor }
        return sorted.firstOrNull { PriceResolver.price(product, it.id, tier) != null }
            ?: sorted.first()
    }
}
