package com.example.salemanager.domain.import

import com.example.salemanager.domain.model.ColumnMapping

data class ImportRow(
    val rowNumber: Int,
    val code: String,
    val name: String,
    val price: Long,
    val unitName: String,
)

data class SkippedRow(
    val rowNumber: Int,
    val reason: String,
)

data class ParseResult(
    val rows: List<ImportRow>,
    val skipped: List<SkippedRow>,
)

object PriceListParser {
    fun parse(rows: List<List<String>>, m: ColumnMapping): ParseResult {
        val skipped = mutableListOf<SkippedRow>()
        val byCode = linkedMapOf<String, ImportRow>()

        for (i in m.headerRows until rows.size) {
            val row = rows[i]
            if (row.all { it.isBlank() }) continue
            val rowNum = i + 1
            val code = row.getOrNull(m.codeCol)?.trim().orEmpty()
            if (code.isEmpty()) {
                skipped += SkippedRow(rowNum, "Thiếu mã hàng")
                continue
            }
            val priceText = row.getOrNull(m.priceCol).orEmpty()
            val price = MoneyParser.parse(priceText)
            if (price == null || price <= 0L) {
                skipped += SkippedRow(rowNum, "Giá không hợp lệ: $priceText")
                continue
            }
            val name = m.nameCol?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val unitName = m.unitCol?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val prev = byCode.put(code, ImportRow(rowNum, code, name, price, unitName))
            if (prev != null) {
                skipped += SkippedRow(prev.rowNumber, "Trùng mã $code")
            }
        }
        return ParseResult(byCode.values.toList(), skipped)
    }
}
