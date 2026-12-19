package com.example.salemanager.domain.slip

import com.example.salemanager.domain.DiscountMath
import com.example.salemanager.domain.PriceResolver
import com.example.salemanager.domain.Quantities
import com.example.salemanager.domain.assistant.ProductMatcher
import com.example.salemanager.domain.assistant.Scored
import com.example.salemanager.domain.catalog.DefaultUnit
import com.example.salemanager.domain.model.PriceTier
import com.example.salemanager.domain.model.Product
import com.example.salemanager.domain.model.UnitDef

enum class LineStatus { CONFIDENT, NEEDS_REVIEW, UNMATCHED }

enum class LineIssue {
    AMBIGUOUS_PRODUCT,
    LOW_TEXT_CONFIDENCE,
    UNIT_ASSUMED,
    UNIT_UNKNOWN,
    QTY_UNREADABLE,
    NO_PRODUCT,
    COST_MISSING,
}

data class Resolved(
    val unit: UnitDef?,
    val unitAssumed: Boolean,
    val qtyBase: Long?,
)

data class ReviewLine(
    val rowIndex: Int,
    val rawText: String,
    val rawName: String,
    val unitText: String,
    val qtyText: String,
    val candidates: List<Scored>,
    val product: Product?,
    val unit: UnitDef?,
    val qtyBase: Long?,
    val status: LineStatus,
    val issues: Set<LineIssue>,
    val unitCost: Long? = null,
    val unitCostText: String = "",
    val grossUnitCost: Long? = unitCost,
    val discountPercent: Double = 0.0,
    val discountText: String = DiscountMath.formatPercent(discountPercent),
) {
    val isStockShort: Boolean
        get() = product != null && qtyBase != null && qtyBase > 0L && product.stockBase < qtyBase

    val shortageBase: Long
        get() = if (product != null && qtyBase != null && qtyBase > product.stockBase) {
            qtyBase - maxOf(product.stockBase, 0L)
        } else {
            0L
        }
}

object SlipMatcher {
    const val CONFIDENT_SCORE = 0.8
    const val AMBIGUITY_GAP = 0.2
    const val MIN_CANDIDATE = 0.3
    const val MIN_TEXT_CONFIDENCE = 0.6

    private fun foldUnitName(unitText: String): String = when (val folded = ProductMatcher.fold(unitText)) {
        "met", "mtr" -> "m"
        else -> folded
    }

    fun resolve(
        product: Product,
        unitText: String,
        qtyText: String,
        tier: PriceTier = PriceTier.RETAIL,
    ): Resolved {
        val assumed = unitText.isBlank()
        val unit = if (assumed) {
            if (product.units.isEmpty()) null else DefaultUnit.pick(product, tier)
        } else {
            val target = foldUnitName(unitText)
            product.units.firstOrNull { ProductMatcher.fold(it.name) == target }
        }
        val qtyBase = unit?.let { Quantities.parse(qtyText, it.factor) }
        return Resolved(unit = unit, unitAssumed = assumed, qtyBase = qtyBase)
    }

    private fun resolvePurchasePricing(line: RawSlipLine): Triple<Long?, Double, Long?> {
        val qty = line.qtyText.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
        val pct = line.discountPercent.coerceIn(0.0, 100.0)
        val rawCost = line.unitCost?.takeIf { it > 0L }
        val rawTotal = line.lineTotal?.takeIf { it > 0L }

        return when {
            rawCost != null && pct > 0.0 -> {
                val netFromGross = DiscountMath.applyDiscount(rawCost, pct)
                if (rawTotal != null && qty != null) {
                    val expectedTotalIfGross = kotlin.math.round(netFromGross * qty).toLong()
                    val expectedTotalIfAlreadyNet = kotlin.math.round(rawCost * qty).toLong()
                    val diffIfGross = kotlin.math.abs(expectedTotalIfGross - rawTotal)
                    val diffIfAlreadyNet = kotlin.math.abs(expectedTotalIfAlreadyNet - rawTotal)
                    val tolerance = maxOf(500L, rawTotal / 100L)
                    if (diffIfAlreadyNet < diffIfGross && diffIfAlreadyNet <= tolerance) {
                        Triple(DiscountMath.recoverGrossCost(rawCost, pct), pct, rawCost)
                    } else {
                        Triple(rawCost, pct, netFromGross)
                    }
                } else {
                    Triple(rawCost, pct, netFromGross)
                }
            }
            rawCost != null -> Triple(rawCost, 0.0, rawCost)
            rawTotal != null && qty != null -> {
                val net = kotlin.math.round(rawTotal / qty).toLong().takeIf { it > 0L }
                val gross = net?.let {
                    if (pct > 0.0 && pct < 100.0) DiscountMath.recoverGrossCost(it, pct) else it
                }
                Triple(gross, pct, net)
            }
            else -> Triple(null, pct, null)
        }
    }

    fun match(
        slip: RawSlip,
        products: List<Product>,
        tier: PriceTier = PriceTier.RETAIL,
        mode: SlipMode = SlipMode.SALE,
    ): List<ReviewLine> = slip.lines.map { line ->
        val query = line.name.ifBlank { line.text }
        val candidates = ProductMatcher.rank(query, products, limit = 3)
            .filter { it.score >= MIN_CANDIDATE }

        val (scannedGross, scannedPct, scannedNet) = if (mode == SlipMode.PURCHASE) {
            resolvePurchasePricing(line)
        } else {
            Triple(null, 0.0, null)
        }
        val validScannedNet = scannedNet?.takeIf { it > 0L }

        if (candidates.isEmpty()) {
            val issues = buildSet {
                add(LineIssue.NO_PRODUCT)
                if (mode == SlipMode.PURCHASE && validScannedNet == null) add(LineIssue.COST_MISSING)
            }
            ReviewLine(
                rowIndex = line.rowIndex,
                rawText = line.text,
                rawName = line.name,
                unitText = line.unitText,
                qtyText = line.qtyText,
                candidates = emptyList(),
                product = null,
                unit = null,
                qtyBase = null,
                unitCost = validScannedNet,
                unitCostText = scannedGross?.toString().orEmpty(),
                grossUnitCost = scannedGross,
                discountPercent = scannedPct,
                discountText = DiscountMath.formatPercent(scannedPct),
                status = LineStatus.UNMATCHED,
                issues = issues,
            )
        } else {
            val top = candidates[0]
            val second = candidates.getOrNull(1)
            val exactTop = top.score >= 0.999
            val exactSecond = second != null && second.score >= 0.999
            val isProductConfident = top.score >= CONFIDENT_SCORE &&
                (second == null || (exactTop && !exactSecond) || (!exactTop && top.score - second.score >= AMBIGUITY_GAP))

            val resolved = resolve(top.product, line.unitText, line.qtyText, tier)
            val fallbackCost = if (mode == SlipMode.PURCHASE && scannedGross == null && validScannedNet == null && resolved.unit != null) {
                PriceResolver.costPerUnit(top.product, resolved.unit.id)?.takeIf { it > 0L }
            } else {
                null
            }
            val resolvedNet = when (mode) {
                SlipMode.SALE -> null
                SlipMode.PURCHASE -> validScannedNet ?: fallbackCost
            }
            val resolvedGross = when (mode) {
                SlipMode.SALE -> null
                SlipMode.PURCHASE -> scannedGross ?: fallbackCost
            }
            val resolvedPct = if (mode == SlipMode.PURCHASE && (scannedGross != null || validScannedNet != null)) {
                scannedPct
            } else {
                0.0
            }
            val needsCostReview = mode == SlipMode.PURCHASE && validScannedNet == null

            val issues = buildSet {
                if (!isProductConfident) add(LineIssue.AMBIGUOUS_PRODUCT)
                if (line.confidence < MIN_TEXT_CONFIDENCE) add(LineIssue.LOW_TEXT_CONFIDENCE)
                if (resolved.unitAssumed) add(LineIssue.UNIT_ASSUMED)
                if (line.unitText.isNotBlank() && resolved.unit == null) add(LineIssue.UNIT_UNKNOWN)
                if (resolved.qtyBase == null) add(LineIssue.QTY_UNREADABLE)
                if (needsCostReview) add(LineIssue.COST_MISSING)
            }
            val status = if (issues.isEmpty()) LineStatus.CONFIDENT else LineStatus.NEEDS_REVIEW
            ReviewLine(
                rowIndex = line.rowIndex,
                rawText = line.text,
                rawName = line.name,
                unitText = line.unitText,
                qtyText = line.qtyText,
                candidates = candidates,
                product = top.product,
                unit = resolved.unit,
                qtyBase = resolved.qtyBase,
                unitCost = resolvedNet,
                unitCostText = resolvedGross?.toString().orEmpty(),
                grossUnitCost = resolvedGross,
                discountPercent = resolvedPct,
                discountText = DiscountMath.formatPercent(resolvedPct),
                status = status,
                issues = issues,
            )
        }
    }
}
