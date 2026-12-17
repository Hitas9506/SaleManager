package com.example.salemanager.domain

import com.example.salemanager.domain.model.PriceKind
import com.example.salemanager.domain.model.PriceTier
import com.example.salemanager.domain.model.Product
import java.math.BigDecimal
import java.math.RoundingMode

object PriceResolver {
    const val ROUNDING: Long = 100L

    fun costPerUnit(p: Product, unitId: String): Long? {
        val cost = p.currentCost ?: return null
        val costUnit = p.units.find { it.id == cost.unitId } ?: return null
        val unit = p.units.find { it.id == unitId } ?: return null
        return LineMath.lineTotal(cost.amount, unit.factor, costUnit.factor)
    }

    fun defaultPrice(p: Product, unitId: String): Long? =
        price(p, unitId, PriceTier.RETAIL)
            ?: p.prices.firstOrNull { it.unitId == unitId }?.let { price(p, unitId, it.tier) }

    fun price(p: Product, unitId: String, tier: PriceTier = PriceTier.RETAIL): Long? {
        val rule = p.prices.find { it.unitId == unitId && it.tier == tier } ?: return null
        return when (rule.kind) {
            PriceKind.FIXED -> rule.value
            PriceKind.MARKUP_BP -> {
                val cost = p.currentCost ?: return null
                val costUnit = p.units.find { it.id == cost.unitId } ?: return null
                val unit = p.units.find { it.id == unitId } ?: return null
                val raw = BigDecimal.valueOf(cost.amount)
                    .multiply(BigDecimal.valueOf(unit.factor))
                    .multiply(BigDecimal.valueOf(10_000L + rule.value))
                val divisor = BigDecimal.valueOf(costUnit.factor)
                    .multiply(BigDecimal.valueOf(10_000L * ROUNDING))
                raw.divide(divisor, 0, RoundingMode.HALF_UP).longValueExact() * ROUNDING
            }
        }
    }
}
