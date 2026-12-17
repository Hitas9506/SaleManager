package com.example.salemanager.domain.catalog

import com.example.salemanager.domain.PriceResolver
import com.example.salemanager.domain.model.PriceTier
import com.example.salemanager.domain.model.Product
import com.example.salemanager.domain.model.UnitDef

object DefaultUnit {
    fun pick(product: Product, tier: PriceTier): UnitDef {
        val sorted = product.units.sortedBy { it.factor }
        return sorted.firstOrNull { PriceResolver.price(product, it.id, tier) != null }
            ?: sorted.first()
    }
}
