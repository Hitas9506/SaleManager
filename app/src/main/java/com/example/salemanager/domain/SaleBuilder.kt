package com.example.salemanager.domain

import com.example.salemanager.domain.model.Cost
import com.example.salemanager.domain.model.Customer
import com.example.salemanager.domain.model.PriceTier
import com.example.salemanager.domain.model.Product
import com.example.salemanager.domain.model.SaleInvoice
import com.example.salemanager.domain.model.SaleLine
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.random.Random

data class SaleDraftLine(
    val productId: String,
    val unitId: String,
    val qtyBase: Long,
    val overrideUnitPrice: Long? = null,
)

data class SaleDraft(
    val customerId: String?,
    val tier: PriceTier,
    val lines: List<SaleDraftLine>,
    val paid: Long,
)

data class StockEffect(
    val productId: String,
    val deltaBase: Long,
    val deltaValue: Long,
    val newCost: Cost? = null,
)

sealed interface SaleWarning {
    data class BelowCost(val productId: String, val lineTotal: Long, val costTotal: Long) : SaleWarning
}

sealed interface SaleError {
    data object EmptyCart : SaleError
    data class UnknownProduct(val productId: String) : SaleError
    data class UnknownUnit(val productId: String, val unitId: String) : SaleError
    data class NoPrice(val productId: String, val unitId: String) : SaleError
    data class InvalidPrice(val productId: String) : SaleError
    data class InsufficientStock(val productId: String, val available: Long, val requested: Long) : SaleError
    data object DebtWithoutCustomer : SaleError
    data object InvalidPaid : SaleError
    data object PaidExceedsTotal : SaleError
}

sealed interface SaleOutcome {
    data class Ok(
        val invoice: SaleInvoice,
        val stockEffects: List<StockEffect>,
        val customerBalanceDelta: Long,
        val warnings: List<SaleWarning>,
    ) : SaleOutcome

    data class Rejected(val error: SaleError) : SaleOutcome
}

object SaleBuilder {
    fun build(
        draft: SaleDraft,
        products: Map<String, Product>,
        customer: Customer?,
        number: String,
        now: Instant,
    ): SaleOutcome {
        if (draft.lines.isEmpty()) return SaleOutcome.Rejected(SaleError.EmptyCart)

        val requestedByProduct = linkedMapOf<String, Long>()
        for (line in draft.lines) {
            val product = products[line.productId]
                ?: return SaleOutcome.Rejected(SaleError.UnknownProduct(line.productId))
            product.units.find { it.id == line.unitId }
                ?: return SaleOutcome.Rejected(SaleError.UnknownUnit(line.productId, line.unitId))
            requestedByProduct[line.productId] = (requestedByProduct[line.productId] ?: 0L) + line.qtyBase
        }

        for ((productId, requested) in requestedByProduct) {
            val available = products.getValue(productId).stockBase
            if (requested > available) {
                return SaleOutcome.Rejected(SaleError.InsufficientStock(productId, available, requested))
            }
        }

        val initialStates = linkedMapOf<String, StockState>()
        val runningStates = linkedMapOf<String, StockState>()
        val saleLines = ArrayList<SaleLine>(draft.lines.size)
        val warnings = mutableListOf<SaleWarning>()

        for (line in draft.lines) {
            val product = products.getValue(line.productId)
            val unit = product.units.first { it.id == line.unitId }
            val resolvedPrice = PriceResolver.price(product, line.unitId, draft.tier)
            if (resolvedPrice == null && line.overrideUnitPrice == null) {
                return SaleOutcome.Rejected(SaleError.NoPrice(line.productId, line.unitId))
            }
            val listPrice = resolvedPrice ?: line.overrideUnitPrice!!
            val unitPrice = line.overrideUnitPrice ?: listPrice
            if (unitPrice < 0L) {
                return SaleOutcome.Rejected(SaleError.InvalidPrice(line.productId))
            }

            val state = runningStates.getOrPut(line.productId) {
                product.stockState().also { initialStates[line.productId] = it }
            }
            val costTotal = Costing.saleCost(state, line.qtyBase)
            runningStates[line.productId] = Costing.afterSale(state, line.qtyBase, costTotal)

            val lineTotal = LineMath.lineTotal(unitPrice, line.qtyBase, unit.factor)
            if (lineTotal < costTotal) {
                warnings += SaleWarning.BelowCost(line.productId, lineTotal, costTotal)
            }
            saleLines += SaleLine(
                productId = line.productId,
                productName = product.name,
                unitId = unit.id,
                unitName = unit.name,
                factor = unit.factor,
                qtyBase = line.qtyBase,
                listPrice = listPrice,
                unitPrice = unitPrice,
                lineTotal = lineTotal,
                costTotal = costTotal,
            )
        }

        val total = saleLines.sumOf { it.lineTotal }
        if (draft.paid < 0L) return SaleOutcome.Rejected(SaleError.InvalidPaid)
        if (draft.paid > total) return SaleOutcome.Rejected(SaleError.PaidExceedsTotal)
        val debt = total - draft.paid
        if (draft.customerId == null && debt > 0L) {
            return SaleOutcome.Rejected(SaleError.DebtWithoutCustomer)
        }

        val stockEffects = runningStates.map { (productId, after) ->
            val before = initialStates.getValue(productId)
            StockEffect(
                productId = productId,
                deltaBase = after.stockBase - before.stockBase,
                deltaValue = after.stockValue - before.stockValue,
            )
        }

        val invoice = SaleInvoice(
            id = number,
            number = number,
            customerId = draft.customerId,
            customerName = customer?.name ?: "Khách lẻ",
            tier = draft.tier,
            lines = saleLines,
            total = total,
            paid = draft.paid,
            debt = debt,
            createdAt = now,
        )
        return SaleOutcome.Ok(invoice, stockEffects, debt, warnings)
    }
}

object InvoiceNumber {
    private val formatter = DateTimeFormatter.ofPattern("yyMMdd-HHmmss")
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"

    fun generate(prefix: String, now: Instant, zone: ZoneId, random: Random): String {
        val stamp = formatter.format(now.atZone(zone))
        val suffix = buildString(4) {
            repeat(4) { append(ALPHABET[random.nextInt(ALPHABET.length)]) }
        }
        return "$prefix$stamp-$suffix"
    }
}
