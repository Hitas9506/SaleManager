package com.example.salemanager.domain

import com.example.salemanager.domain.model.Cost
import com.example.salemanager.domain.model.Product
import com.example.salemanager.domain.model.PurchaseInvoice
import com.example.salemanager.domain.model.PurchaseLine
import com.example.salemanager.domain.model.Supplier
import java.time.Instant

data class PurchaseDraftLine(
    val productId: String,
    val unitId: String,
    val qtyBase: Long,
    val unitCost: Long,
    val grossUnitCost: Long = unitCost,
    val discountPercent: Double = 0.0,
)

data class PurchaseDraft(
    val supplierId: String,
    val lines: List<PurchaseDraftLine>,
    val paid: Long,
)

sealed interface PurchaseError {
    data object EmptyCart : PurchaseError
    data class UnknownProduct(val productId: String) : PurchaseError
    data class UnknownUnit(val productId: String, val unitId: String) : PurchaseError
    data class InvalidCost(val productId: String) : PurchaseError
    data object PaidExceedsTotal : PurchaseError
}

sealed interface PurchaseOutcome {
    data class Ok(
        val invoice: PurchaseInvoice,
        val stockEffects: List<StockEffect>,
        val supplierBalanceDelta: Long,
    ) : PurchaseOutcome

    data class Rejected(val error: PurchaseError) : PurchaseOutcome
}

object PurchaseBuilder {
    fun build(
        draft: PurchaseDraft,
        products: Map<String, Product>,
        supplier: Supplier,
        number: String,
        now: Instant,
    ): PurchaseOutcome {
        if (draft.lines.isEmpty()) return PurchaseOutcome.Rejected(PurchaseError.EmptyCart)

        val initialStates = linkedMapOf<String, StockState>()
        val runningStates = linkedMapOf<String, StockState>()
        val lastCosts = linkedMapOf<String, Cost>()
        val purchaseLines = ArrayList<PurchaseLine>(draft.lines.size)

        for (line in draft.lines) {
            val product = products[line.productId]
                ?: return PurchaseOutcome.Rejected(PurchaseError.UnknownProduct(line.productId))
            val unit = product.units.find { it.id == line.unitId }
                ?: return PurchaseOutcome.Rejected(PurchaseError.UnknownUnit(line.productId, line.unitId))
            if (line.unitCost <= 0L) {
                return PurchaseOutcome.Rejected(PurchaseError.InvalidCost(line.productId))
            }

            val lineTotal = LineMath.lineTotal(line.unitCost, line.qtyBase, unit.factor)
            val state = runningStates.getOrPut(line.productId) {
                product.stockState().also { initialStates[line.productId] = it }
            }
            runningStates[line.productId] = Costing.afterPurchase(
                s = state,
                qtyBase = line.qtyBase,
                lineCost = lineTotal,
                newCostAmount = line.unitCost,
                newCostFactor = unit.factor,
            )
            lastCosts[line.productId] = Cost(unit.id, line.unitCost)

            purchaseLines += PurchaseLine(
                productId = line.productId,
                productName = product.name,
                unitId = unit.id,
                unitName = unit.name,
                factor = unit.factor,
                qtyBase = line.qtyBase,
                unitCost = line.unitCost,
                lineTotal = lineTotal,
            )
        }

        val total = purchaseLines.sumOf { it.lineTotal }
        if (draft.paid > total) return PurchaseOutcome.Rejected(PurchaseError.PaidExceedsTotal)
        val debt = total - draft.paid

        val stockEffects = runningStates.map { (productId, after) ->
            val before = initialStates.getValue(productId)
            StockEffect(
                productId = productId,
                deltaBase = after.stockBase - before.stockBase,
                deltaValue = after.stockValue - before.stockValue,
                newCost = lastCosts[productId],
            )
        }

        val invoice = PurchaseInvoice(
            id = number,
            number = number,
            supplierId = supplier.id,
            supplierName = supplier.name,
            lines = purchaseLines,
            total = total,
            paid = draft.paid,
            debt = debt,
            createdAt = now,
        )
        return PurchaseOutcome.Ok(invoice, stockEffects, debt)
    }
}

sealed interface LedgerResult {
    data class Ok(val newBalance: Long) : LedgerResult
    data object NonPositive : LedgerResult
    data object ExceedsBalance : LedgerResult
}

object Ledger {
    fun pay(balance: Long, amount: Long): LedgerResult = when {
        amount <= 0L -> LedgerResult.NonPositive
        amount > balance -> LedgerResult.ExceedsBalance
        else -> LedgerResult.Ok(balance - amount)
    }
}
