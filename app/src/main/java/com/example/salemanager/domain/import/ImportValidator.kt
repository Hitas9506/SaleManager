package com.example.salemanager.domain.import

import com.example.salemanager.domain.model.ColumnMapping
import com.example.salemanager.domain.model.Product

sealed interface ImportBlocker {
    data object EmptySheet : ImportBlocker
    data object NothingApproved : ImportBlocker
    data class BadMapping(val reason: String) : ImportBlocker
    data class TooManyWrites(val count: Int, val max: Int) : ImportBlocker
    data class DuplicateTarget(val productId: String, val rows: List<Int>) : ImportBlocker
    data class StaleProduct(val productId: String) : ImportBlocker
}

sealed interface ImportCommitResult {
    data class Applied(val count: Int) : ImportCommitResult
    data class Blocked(val blockers: List<ImportBlocker>) : ImportCommitResult
    data class Failed(val cause: Throwable) : ImportCommitResult
}

object ImportValidator {
    const val MAX_ATOMIC_WRITES = 450

    fun priceBlockers(
        parsed: ParseResult,
        approved: List<PriceChange>,
        mapping: ColumnMapping,
        widestRow: Int,
        current: Map<String, Product>,
    ): List<ImportBlocker> {
        val blockers = mutableListOf<ImportBlocker>()
        val cols = listOfNotNull(mapping.codeCol, mapping.nameCol, mapping.priceCol, mapping.unitCol)
        if (mapping.headerRows < 0 || cols.any { it < 0 }) {
            blockers += ImportBlocker.BadMapping("Chỉ số cột không được âm")
        } else if (cols.size != cols.toSet().size) {
            blockers += ImportBlocker.BadMapping("Các cột được chọn bị trùng nhau")
        } else if (widestRow > 0 && cols.any { it >= widestRow }) {
            blockers += ImportBlocker.BadMapping("Chỉ số cột vượt quá số cột của file ($widestRow)")
        }

        if (parsed.rows.isEmpty() && parsed.skipped.isEmpty()) {
            blockers += ImportBlocker.EmptySheet
            return blockers
        }
        if (approved.isEmpty()) {
            blockers += ImportBlocker.NothingApproved
            return blockers
        }

        approved.groupBy { it.product.id }.forEach { (productId, group) ->
            if (group.size > 1) {
                blockers += ImportBlocker.DuplicateTarget(productId, group.map { it.row.rowNumber })
            }
        }

        val seenProductIds = linkedSetOf<String>()
        for (change in approved) {
            if (!seenProductIds.add(change.product.id)) continue
            val live = current[change.product.id]
            if (live == null || live.currentCost != change.oldCost) {
                blockers += ImportBlocker.StaleProduct(change.product.id)
            }
        }

        val totalWrites = approved.size + 1
        if (totalWrites > MAX_ATOMIC_WRITES) {
            blockers += ImportBlocker.TooManyWrites(totalWrites, MAX_ATOMIC_WRITES)
        }

        return blockers
    }

    fun stockBlockers(
        plan: StockPlan,
        columns: StockColumns,
        widestRow: Int,
        current: Map<String, Product>? = null,
    ): List<ImportBlocker> {
        val blockers = mutableListOf<ImportBlocker>()
        val cols = listOf(columns.nameCol, columns.unitCol, columns.qtyCol, columns.costCol)
        if (columns.headerRows < 0 || cols.any { it < 0 }) {
            blockers += ImportBlocker.BadMapping("Chỉ số cột không được âm")
        } else if (cols.size != cols.toSet().size) {
            blockers += ImportBlocker.BadMapping("Các cột được chọn bị trùng nhau")
        } else if (widestRow > 0 && cols.any { it >= widestRow }) {
            blockers += ImportBlocker.BadMapping("Chỉ số cột vượt quá số cột của file ($widestRow)")
        }

        val totalItems = plan.newProducts.size + plan.adjustments.size
        if (totalItems == 0 && plan.skipped.isEmpty()) {
            blockers += ImportBlocker.EmptySheet
            return blockers
        }
        if (totalItems == 0) {
            blockers += ImportBlocker.NothingApproved
            return blockers
        }

        plan.adjustments.groupBy { it.productId }.forEach { (productId, group) ->
            if (group.size > 1) {
                blockers += ImportBlocker.DuplicateTarget(productId, group.map { it.row.rowNumber })
            }
        }

        if (current != null) {
            plan.adjustments.map { it.productId }.distinct().forEach { productId ->
                if (!current.containsKey(productId)) {
                    blockers += ImportBlocker.StaleProduct(productId)
                }
            }
        }

        val totalWrites = 2 * totalItems
        if (totalWrites > MAX_ATOMIC_WRITES) {
            blockers += ImportBlocker.TooManyWrites(totalWrites, MAX_ATOMIC_WRITES)
        }

        return blockers
    }
}
