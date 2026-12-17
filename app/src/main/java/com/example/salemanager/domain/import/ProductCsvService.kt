package com.example.salemanager.domain.import

import com.example.salemanager.domain.PriceResolver
import com.example.salemanager.domain.Quantities
import com.example.salemanager.domain.TextFold
import com.example.salemanager.domain.catalog.DefaultCategories
import com.example.salemanager.domain.catalog.DefaultUnit
import com.example.salemanager.domain.model.Cost
import com.example.salemanager.domain.model.PriceKind
import com.example.salemanager.domain.model.PriceRule
import com.example.salemanager.domain.model.PriceTier
import com.example.salemanager.domain.model.Product
import com.example.salemanager.domain.model.UnitDef
import java.util.UUID

object ProductCsvService {
    val CANONICAL_HEADER = listOf(
        "Tên hàng",
        "Tên gọi khác",
        "Danh mục",
        "Đơn vị",
        "Giá bán",
        "Giá nhập",
        "Tồn kho",
    )

    enum class Action { NEW, UPDATE }

    data class ParsedProductCsvRow(
        val name: String,
        val aliases: List<String>,
        val category: String,
        val unitName: String,
        val sellPrice: Long?,
        val costPrice: Long?,
        val stockCount: Long?,
        val matchedProduct: Product?,
        val action: Action,
    )

    data class CsvRowPreview(
        val lineNumber: Int,
        val key: String,
        val value: ParsedProductCsvRow?,
        val errors: List<String>,
    ) {
        val isValid: Boolean get() = errors.isEmpty() && value != null
    }

    data class CsvPreview(
        val rows: List<CsvRowPreview>,
        val globalError: String = "",
    ) {
        val validCount: Int get() = rows.count { it.isValid }
        val invalidCount: Int get() = rows.size - validCount
        val canImport: Boolean get() = globalError.isEmpty() && validCount > 0
    }

    private enum class Col { NAME, ALIASES, CATEGORY, UNIT, SELL_PRICE, COST_PRICE, STOCK }

    private val HEADER_ALIASES: Map<String, Col> = mapOf(
        "ten hang" to Col.NAME,
        "ten san pham" to Col.NAME,
        "san pham" to Col.NAME,
        "name" to Col.NAME,
        "ten goi khac" to Col.ALIASES,
        "ten khac" to Col.ALIASES,
        "biet danh" to Col.ALIASES,
        "alias" to Col.ALIASES,
        "aliases" to Col.ALIASES,
        "danh muc" to Col.CATEGORY,
        "nhom hang" to Col.CATEGORY,
        "category" to Col.CATEGORY,
        "don vi" to Col.UNIT,
        "don vi tinh" to Col.UNIT,
        "dvt" to Col.UNIT,
        "unit" to Col.UNIT,
        "gia ban" to Col.SELL_PRICE,
        "gia le" to Col.SELL_PRICE,
        "price" to Col.SELL_PRICE,
        "gia nhap" to Col.COST_PRICE,
        "gia von" to Col.COST_PRICE,
        "cost" to Col.COST_PRICE,
        "ton kho" to Col.STOCK,
        "so luong" to Col.STOCK,
        "ton" to Col.STOCK,
        "stock" to Col.STOCK,
    )

    fun parsePreview(csv: String, catalog: List<Product>): CsvPreview {
        val records = try {
            CsvCodec.parse(csv)
        } catch (e: CsvFormatException) {
            return CsvPreview(emptyList(), e.message ?: "File CSV không hợp lệ")
        }
        if (records.isEmpty()) {
            return CsvPreview(emptyList(), "File CSV trống")
        }

        val headerRow = records[0]
        val colIndices = mutableMapOf<Col, Int>()
        headerRow.forEachIndexed { idx, rawHeader ->
            val col = HEADER_ALIASES[TextFold.fold(rawHeader)]
            if (col != null && col !in colIndices) {
                colIndices[col] = idx
            }
        }
        if (Col.NAME !in colIndices) {
            return CsvPreview(
                emptyList(),
                "Thiếu cột bắt buộc \"Tên hàng\". Header chuẩn: ${CANONICAL_HEADER.joinToString(", ")}",
            )
        }
        if (records.size == 1) {
            return CsvPreview(emptyList(), "File CSV chưa có dòng dữ liệu nào")
        }

        val seenInCsv = mutableSetOf<String>()
        val resultRows = mutableListOf<CsvRowPreview>()
        for (i in 1 until records.size) {
            val row = records[i]
            val lineNum = i + 1
            fun cell(c: Col): String = colIndices[c]?.let { idx -> row.getOrNull(idx)?.trim().orEmpty() }.orEmpty()

            val errors = mutableListOf<String>()
            val rawName = cell(Col.NAME)
            val foldedName = TextFold.fold(rawName)
            if (foldedName.isEmpty()) {
                errors += "Thiếu tên hàng"
            } else if (!seenInCsv.add(foldedName)) {
                errors += "Trùng tên hàng \"$rawName\" trong file CSV"
            }

            val rawAliases = cell(Col.ALIASES)
            val aliases = parseAliases(rawAliases, foldedName)
            val category = cell(Col.CATEGORY).ifBlank { DefaultCategories.DEFAULT }
            val unitName = cell(Col.UNIT).ifBlank { "cái" }

            val sellText = cell(Col.SELL_PRICE)
            val sellPrice = if (sellText.isEmpty()) {
                null
            } else {
                MoneyParser.parse(sellText)?.takeIf { it > 0L }
                    ?: run { errors += "Giá bán không hợp lệ ($sellText)"; null }
            }

            val costText = cell(Col.COST_PRICE)
            val costPrice = if (costText.isEmpty()) {
                null
            } else {
                MoneyParser.parse(costText)?.takeIf { it >= 0L }
                    ?: run { errors += "Giá nhập không hợp lệ ($costText)"; null }
            }

            val stockText = cell(Col.STOCK)
            val stockCount = if (stockText.isEmpty()) {
                null
            } else {
                stockText.replace(".", "").replace(",", "").toLongOrNull()?.takeIf { it >= 0L }
                    ?: run { errors += "Tồn kho phải là số nguyên >= 0 ($stockText)"; null }
            }

            val matched = if (foldedName.isEmpty()) {
                null
            } else {
                findCatalogMatch(foldedName, aliases, catalog)
            }
            val action = if (matched != null) Action.UPDATE else Action.NEW
            if (action == Action.NEW && (sellPrice == null || sellPrice <= 0L)) {
                errors += "Hàng mới cần Giá bán > 0"
            }

            val parsed = if (errors.isEmpty()) {
                ParsedProductCsvRow(
                    name = rawName,
                    aliases = aliases,
                    category = category,
                    unitName = unitName,
                    sellPrice = sellPrice,
                    costPrice = costPrice,
                    stockCount = stockCount,
                    matchedProduct = matched,
                    action = action,
                )
            } else {
                null
            }
            resultRows += CsvRowPreview(
                lineNumber = lineNum,
                key = rawName.ifBlank { "Dòng $lineNum" },
                value = parsed,
                errors = errors,
            )
        }
        return CsvPreview(resultRows)
    }

    private fun parseAliases(raw: String, foldedPrimaryName: String): List<String> {
        if (raw.isBlank()) return emptyList()
        val seen = mutableSetOf(foldedPrimaryName)
        return raw.split(';', '|')
            .map { it.trim() }
            .filter { token ->
                val folded = TextFold.fold(token)
                folded.isNotEmpty() && seen.add(folded)
            }
    }

    private fun findCatalogMatch(
        foldedName: String,
        aliases: List<String>,
        catalog: List<Product>,
    ): Product? {
        val foldedAliases = aliases.map { TextFold.fold(it) }.toSet()
        return catalog.firstOrNull { p ->
            val pFold = TextFold.fold(p.name)
            pFold == foldedName ||
                pFold in foldedAliases ||
                p.aliases.any { a ->
                    val af = TextFold.fold(a)
                    af == foldedName || af in foldedAliases
                }
        }
    }

    fun buildNewProduct(row: ParsedProductCsvRow): Product {
        val unitId = UUID.randomUUID().toString()
        val unitDef = UnitDef(id = unitId, name = row.unitName, factor = 1L)
        val stockBase = row.stockCount ?: 0L
        val costAmount = row.costPrice ?: 0L
        return Product(
            id = "",
            name = row.name,
            category = row.category,
            units = listOf(unitDef),
            purchaseUnitId = unitId,
            aliases = row.aliases,
            stockBase = stockBase,
            stockValue = stockBase * costAmount,
            currentCost = row.costPrice?.takeIf { it > 0L }?.let { Cost(unitId, it) },
            prices = row.sellPrice?.takeIf { it > 0L }?.let {
                listOf(PriceRule(unitId, PriceTier.RETAIL, PriceKind.FIXED, it))
            }.orEmpty(),
        )
    }

    fun buildUpdatedProduct(existing: Product, row: ParsedProductCsvRow): Product {
        val mergedAliases = (existing.aliases + row.aliases + listOf(row.name))
            .distinctBy { TextFold.fold(it) }
            .filter { TextFold.fold(it) != TextFold.fold(existing.name) }

        val targetUnit = existing.units.firstOrNull {
            TextFold.fold(it.name) == TextFold.fold(row.unitName)
        } ?: if (existing.units.isNotEmpty()) DefaultUnit.pick(existing, PriceTier.RETAIL) else null

        val nextPrices = if (targetUnit != null && row.sellPrice != null && row.sellPrice > 0L) {
            existing.prices.filterNot { it.unitId == targetUnit.id && it.tier == PriceTier.RETAIL } +
                PriceRule(targetUnit.id, PriceTier.RETAIL, PriceKind.FIXED, row.sellPrice)
        } else {
            existing.prices
        }
        return existing.copy(
            category = if (row.category != DefaultCategories.DEFAULT) row.category else existing.category,
            aliases = mergedAliases,
            prices = nextPrices,
        )
    }

    fun templateCsv(): String = CsvCodec.write(
        listOf(
            CANONICAL_HEADER,
            listOf("Dây điện Cadivi 2.5", "dd 2.5; dây 2.5", "Đồ điện", "cuộn", "230000", "185000", "10"),
            listOf("Đế âm ĐƠN SINO", "S2157; đế đơn", "Đồ điện", "cái", "5000", "2500", "50"),
        ),
        includeBom = true,
    )

    fun exportCsv(products: List<Product>): String {
        val rows = mutableListOf(CANONICAL_HEADER)
        products.sortedBy { TextFold.fold(it.name) }.forEach { p ->
            val unit = if (p.units.isNotEmpty()) DefaultUnit.pick(p, PriceTier.RETAIL) else null
            val sell = unit?.let { PriceResolver.defaultPrice(p, it.id) }?.toString().orEmpty()
            val cost = unit?.let { PriceResolver.costPerUnit(p, it.id) }?.toString().orEmpty()
            val stockText = if (unit != null && unit.factor > 0L) {
                (p.stockBase / unit.factor).toString()
            } else {
                Quantities.format(p.stockBase, p.units)
            }
            rows += listOf(
                p.name,
                p.aliases.joinToString("; "),
                p.category,
                unit?.name ?: "cái",
                sell,
                cost,
                stockText,
            )
        }
        return CsvCodec.write(rows, includeBom = true)
    }
}
