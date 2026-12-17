package com.example.salemanager.domain

import com.example.salemanager.domain.model.Product
import java.math.BigDecimal
import java.math.RoundingMode

object LineMath {
    fun lineTotal(unitPrice: Long, qtyBase: Long, factor: Long): Long {
        if (factor <= 0L || unitPrice == 0L || qtyBase == 0L) return 0L
        return BigDecimal.valueOf(unitPrice)
            .multiply(BigDecimal.valueOf(qtyBase))
            .divide(BigDecimal.valueOf(factor), 0, RoundingMode.HALF_UP)
            .longValueExact()
    }
}

data class StockState(
    val stockBase: Long,
    val stockValue: Long,
    val costAmount: Long,
    val costFactor: Long,
)

fun Product.stockState(): StockState {
    val cost = currentCost
    val costUnit = cost?.let { c -> units.find { it.id == c.unitId } }
    return StockState(
        stockBase = stockBase,
        stockValue = maxOf(stockValue, 0L),
        costAmount = if (cost != null && costUnit != null) cost.amount else 0L,
        costFactor = costUnit?.factor ?: 1L,
    )
}

object Costing {
    fun saleCost(s: StockState, qtyBase: Long): Long {
        if (s.stockBase >= qtyBase && s.stockBase > 0L) {
            return LineMath.lineTotal(maxOf(s.stockValue, 0L), qtyBase, s.stockBase)
        }
        return LineMath.lineTotal(s.costAmount, qtyBase, s.costFactor)
    }

    fun afterSale(s: StockState, qtyBase: Long, cost: Long): StockState {
        val nextBase = s.stockBase - qtyBase
        val nextValue = if (nextBase == 0L) 0L else maxOf(s.stockValue - cost, 0L)
        return s.copy(stockBase = nextBase, stockValue = nextValue)
    }

    fun afterPurchase(
        s: StockState,
        qtyBase: Long,
        lineCost: Long,
        newCostAmount: Long,
        newCostFactor: Long,
    ): StockState = StockState(
        stockBase = s.stockBase + qtyBase,
        stockValue = maxOf(s.stockValue, 0L) + lineCost,
        costAmount = newCostAmount,
        costFactor = newCostFactor,
    )
}

object DiscountMath {
    fun sanitizePercentInput(raw: String): String {
        val sb = StringBuilder(6)
        var hasSeparator = false
        for (ch in raw) {
            if (ch.isDigit()) {
                sb.append(ch)
            } else if ((ch == '.' || ch == ',') && !hasSeparator) {
                hasSeparator = true
                sb.append(ch)
            }
            if (sb.length >= 6) break
        }
        return sb.toString()
    }

    fun parsePercent(raw: String): Double? {
        val cleaned = raw.trim().removeSuffix("%").trim().replace(',', '.')
        if (cleaned.isEmpty()) return null
        val value = cleaned.toDoubleOrNull() ?: return null
        if (!value.isFinite()) return null
        return value.coerceIn(0.0, 100.0)
    }

    fun formatPercent(percent: Double): String {
        if (!percent.isFinite() || percent <= 0.0) return ""
        return BigDecimal.valueOf(percent.coerceIn(0.0, 100.0))
            .stripTrailingZeros()
            .toPlainString()
    }

    fun applyDiscount(grossUnitCost: Long, discountPercent: Double): Long {
        if (grossUnitCost <= 0L) return 0L
        if (!discountPercent.isFinite() || discountPercent <= 0.0) return grossUnitCost
        val pct = BigDecimal.valueOf(discountPercent.coerceIn(0.0, 100.0))
        return BigDecimal.valueOf(grossUnitCost)
            .multiply(BigDecimal("100").subtract(pct))
            .divide(BigDecimal("100"), 0, RoundingMode.HALF_UP)
            .longValueExact()
            .coerceAtLeast(0L)
    }

    fun recoverGrossCost(netUnitCost: Long, discountPercent: Double): Long {
        if (netUnitCost <= 0L) return 0L
        if (!discountPercent.isFinite() || discountPercent <= 0.0 || discountPercent >= 100.0) return netUnitCost
        val pct = BigDecimal.valueOf(discountPercent)
        return BigDecimal.valueOf(netUnitCost)
            .multiply(BigDecimal("100"))
            .divide(BigDecimal("100").subtract(pct), 0, RoundingMode.HALF_UP)
            .longValueExact()
    }
}

object MarkupPercentMath {
    fun sanitizePercentInput(raw: String): String {
        val sb = StringBuilder(8)
        var hasSeparator = false
        var decimals = 0
        for (ch in raw) {
            if (ch.isDigit()) {
                if (hasSeparator && decimals >= 2) continue
                sb.append(ch)
                if (hasSeparator) decimals++
            } else if ((ch == '.' || ch == ',') && !hasSeparator) {
                hasSeparator = true
                sb.append(ch)
            }
            if (sb.length >= 8) break
        }
        return sb.toString()
    }

    fun percentToBasisPoints(raw: String): Long? {
        val cleaned = raw.trim().removeSuffix("%").trim().replace(',', '.')
        if (cleaned.isEmpty() || cleaned == ".") return null
        val bd = cleaned.toBigDecimalOrNull() ?: return null
        if (bd <= BigDecimal.ZERO || bd > BigDecimal("100000")) return null
        return bd.multiply(BigDecimal("100"))
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
            .takeIf { it > 0L }
    }

    fun formatBasisPoints(bp: Long): String {
        return BigDecimal.valueOf(bp)
            .movePointLeft(2)
            .stripTrailingZeros()
            .toPlainString()
    }
}
