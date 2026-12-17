package com.example.salemanager.domain.import

import com.example.salemanager.domain.PriceResolver
import com.example.salemanager.domain.assistant.NameNormalizer
import com.example.salemanager.domain.model.Cost
import com.example.salemanager.domain.model.PriceKind
import com.example.salemanager.domain.model.PriceTier
import com.example.salemanager.domain.model.Product
import com.example.salemanager.domain.model.Supplier

data class PricePreview(
    val unitId: String,
    val tier: PriceTier,
    val old: Long?,
    val new: Long?,
)

enum class MatchKey { SUPPLIER_CODE, NAME }

data class PriceChange(
    val product: Product,
    val row: ImportRow,
    val newCost: Cost,
    val oldCost: Cost?,
    val previews: List<PricePreview>,
    val matchedBy: MatchKey,
)

data class ImportPlan(
    val changes: List<PriceChange>,
    val unmatched: List<ImportRow>,
)

object PriceImportPlanner {
    fun normalizeName(s: String): String = NameNormalizer.normalize(s)

    fun plan(rows: List<ImportRow>, supplier: Supplier, products: List<Product>): ImportPlan {
        val byCode = products.mapNotNull { p -> p.supplierCodes[supplier.id]?.let { it to p } }.toMap()
        val byName = products.associateBy { normalizeName(it.name) }

        val changes = mutableListOf<PriceChange>()
        val unmatched = mutableListOf<ImportRow>()

        for (row in rows) {
            val codeMatch = byCode[row.code]
            val product = codeMatch ?: byName[normalizeName(row.name)]
            if (product == null) {
                unmatched += row
                continue
            }
            val matchedBy = if (codeMatch != null) MatchKey.SUPPLIER_CODE else MatchKey.NAME
            val change = buildChange(product, row, matchedBy)
            changes += change
        }
        return ImportPlan(changes, unmatched)
    }

    fun buildChange(product: Product, row: ImportRow, matchedBy: MatchKey): PriceChange {
        val unitId = product.units
            .find { it.name.equals(row.unitName.trim(), ignoreCase = true) }?.id
            ?: product.purchaseUnitId
        val newCost = Cost(unitId, row.price)
        val updated = product.copy(currentCost = newCost)
        val previews = product.prices
            .filter { it.kind == PriceKind.MARKUP_BP }
            .map { rule ->
                PricePreview(
                    unitId = rule.unitId,
                    tier = rule.tier,
                    old = PriceResolver.price(product, rule.unitId, rule.tier),
                    new = PriceResolver.price(updated, rule.unitId, rule.tier),
                )
            }
        return PriceChange(product, row, newCost, product.currentCost, previews, matchedBy)
    }
}
