package com.example.salemanager.domain.import

import com.example.salemanager.domain.LineMath
import com.example.salemanager.domain.Quantities
import com.example.salemanager.domain.assistant.NameNormalizer
import com.example.salemanager.domain.model.Cost
import com.example.salemanager.domain.model.Product
import com.example.salemanager.domain.model.UnitDef

data class StockColumns(
    val headerRows: Int,
    val nameCol: Int,
    val unitCol: Int,
    val qtyCol: Int,
    val costCol: Int,
)

data class StockRow(
    val rowNumber: Int,
    val name: String,
    val unitName: String,
    val qtyBase: Long,
    val unitCost: Long,
)

data class StockAdjustment(
    val productId: String,
    val deltaBase: Long,
    val deltaValue: Long,
    val row: StockRow,
)

data class NewProductFromRow(
    val product: Product,
    val row: StockRow,
)

data class StockPlan(
    val adjustments: List<StockAdjustment>,
    val newProducts: List<NewProductFromRow>,
    val skipped: List<SkippedRow>,
)

object StockImportPlanner {
    fun plan(rows: List<List<String>>, c: StockColumns, products: List<Product>): StockPlan {
        val byName = products.associateBy { NameNormalizer.normalize(it.name) }
        val adjustments = mutableListOf<StockAdjustment>()
        val newProducts = mutableListOf<NewProductFromRow>()
        val skipped = mutableListOf<SkippedRow>()

        for (i in c.headerRows until rows.size) {
            val row = rows[i]
            if (row.all { it.isBlank() }) continue
            val rowNum = i + 1
            val name = row.getOrNull(c.nameCol)?.trim().orEmpty()
            if (name.isEmpty()) {
                skipped += SkippedRow(rowNum, "Thiếu tên hàng")
                continue
            }
            val rawUnit = row.getOrNull(c.unitCol)?.trim().orEmpty()
            val qtyText = row.getOrNull(c.qtyCol).orEmpty()
            val costText = row.getOrNull(c.costCol).orEmpty()
            val unitCost = MoneyParser.parse(costText)
            if (unitCost == null || unitCost <= 0L) {
                skipped += SkippedRow(rowNum, "Giá vốn không hợp lệ: $costText")
                continue
            }

            val existing = byName[NameNormalizer.normalize(name)]
            if (existing != null) {
                val unit = existing.units.find { it.name.equals(rawUnit, ignoreCase = true) }
                if (unit == null) {
                    skipped += SkippedRow(rowNum, "Không khớp đơn vị '$rawUnit'")
                    continue
                }
                val qtyBase = Quantities.parse(qtyText, unit.factor)
                if (qtyBase == null) {
                    skipped += SkippedRow(rowNum, "Số lượng không hợp lệ: $qtyText")
                    continue
                }
                val deltaValue = LineMath.lineTotal(unitCost, qtyBase, unit.factor)
                adjustments += StockAdjustment(
                    productId = existing.id,
                    deltaBase = qtyBase,
                    deltaValue = deltaValue,
                    row = StockRow(rowNum, name, unit.name, qtyBase, unitCost),
                )
            } else {
                val unitName = rawUnit.ifEmpty { "cái" }
                val qtyBase = Quantities.parse(qtyText, 1L)
                if (qtyBase == null) {
                    skipped += SkippedRow(rowNum, "Số lượng không hợp lệ: $qtyText")
                    continue
                }
                val value = LineMath.lineTotal(unitCost, qtyBase, 1L)
                val product = Product(
                    id = "",
                    name = name,
                    category = "Chưa phân loại",
                    units = listOf(UnitDef("u1", unitName, 1L)),
                    purchaseUnitId = "u1",
                    stockBase = qtyBase,
                    stockValue = value,
                    currentCost = Cost("u1", unitCost),
                )
                newProducts += NewProductFromRow(product, StockRow(rowNum, name, unitName, qtyBase, unitCost))
            }
        }
        return StockPlan(adjustments, newProducts, skipped)
    }
}
