package com.example.hitasshop.domain.slip

import com.example.hitasshop.domain.PriceResolver
import com.example.hitasshop.domain.Quantities
import com.example.hitasshop.domain.assistant.ProductMatcher
import com.example.hitasshop.domain.assistant.Scored
import com.example.hitasshop.domain.model.PriceTier
import com.example.hitasshop.domain.model.Product
import com.example.hitasshop.domain.model.UnitDef

enum class LineStatus { CONFIDENT, NEEDS_REVIEW, UNMATCHED }

enum class LineIssue {
    AMBIGUOUS_PRODUCT,
    LOW_TEXT_CONFIDENCE,
    UNIT_ASSUMED,
    UNIT_UNKNOWN,
    QTY_UNREADABLE,
    NO_PRODUCT,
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
)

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
            val sorted = product.units.sortedBy { it.factor }
            sorted.firstOrNull { PriceResolver.price(product, it.id, tier) != null } ?: sorted.firstOrNull()
        } else {
            val target = foldUnitName(unitText)
            product.units.firstOrNull { ProductMatcher.fold(it.name) == target }
        }
        val qtyBase = unit?.let { Quantities.parse(qtyText, it.factor) }
        return Resolved(unit = unit, unitAssumed = assumed, qtyBase = qtyBase)
    }

    fun match(
        slip: RawSlip,
        products: List<Product>,
        tier: PriceTier = PriceTier.RETAIL,
    ): List<ReviewLine> = slip.lines.map { line ->
        val query = line.name.ifBlank { line.text }
        val candidates = ProductMatcher.rank(query, products, limit = 3)
            .filter { it.score >= MIN_CANDIDATE }

        if (candidates.isEmpty()) {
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
                status = LineStatus.UNMATCHED,
                issues = setOf(LineIssue.NO_PRODUCT),
            )
        } else {
            val top = candidates[0]
            val second = candidates.getOrNull(1)
            val isProductConfident = top.score >= CONFIDENT_SCORE &&
                (second == null || top.score - second.score >= AMBIGUITY_GAP)

            val resolved = resolve(top.product, line.unitText, line.qtyText, tier)
            val issues = buildSet {
                if (!isProductConfident) add(LineIssue.AMBIGUOUS_PRODUCT)
                if (line.confidence < MIN_TEXT_CONFIDENCE) add(LineIssue.LOW_TEXT_CONFIDENCE)
                if (resolved.unitAssumed) add(LineIssue.UNIT_ASSUMED)
                if (line.unitText.isNotBlank() && resolved.unit == null) add(LineIssue.UNIT_UNKNOWN)
                if (resolved.qtyBase == null) add(LineIssue.QTY_UNREADABLE)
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
                status = status,
                issues = issues,
            )
        }
    }
}
