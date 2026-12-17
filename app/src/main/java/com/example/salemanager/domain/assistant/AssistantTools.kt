package com.example.salemanager.domain.assistant

import com.example.salemanager.domain.DateRange
import com.example.salemanager.domain.PriceResolver
import com.example.salemanager.domain.Quantities
import com.example.salemanager.domain.Report
import com.example.salemanager.domain.TextFold
import com.example.salemanager.domain.VndFormat
import com.example.salemanager.domain.model.PartyType
import com.example.salemanager.domain.model.PriceTier
import com.example.salemanager.domain.model.Product
import com.example.salemanager.domain.repo.CustomerRepository
import com.example.salemanager.domain.repo.ProductRepository
import com.example.salemanager.domain.repo.SaleRepository
import com.example.salemanager.domain.repo.SupplierRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

enum class ParamType { STRING, INTEGER }

data class ToolParam(
    val name: String,
    val type: ParamType,
    val description: String,
    val required: Boolean = true,
    val enumValues: List<String> = emptyList(),
)

data class ToolSpec(
    val name: String,
    val description: String,
    val params: List<ToolParam>,
)

data class ToolCall(
    val name: String,
    val args: JsonObject,
    val rawModelContent: Any? = null,
)

sealed interface SourceRef {
    data class ProductRef(val productId: String) : SourceRef
    data class SummaryRef(
        val from: LocalDate,
        val to: LocalDate,
        val revenue: Long = 0L,
        val grossProfit: Long = 0L,
        val invoiceCount: Int = 0,
        val debtIssued: Long = 0L,
    ) : SourceRef
    data class PartyRef(val type: PartyType, val partyId: String) : SourceRef
}

data class ToolResult(
    val json: JsonObject,
    val sources: List<SourceRef>,
)

object AssistantTools {
    private val tierNames = PriceTier.entries.map { it.name }
    private val partyNames = PartyType.entries.map { it.name }
    private val stockStatusNames = listOf("ALL", "IN_STOCK", "LOW_STOCK", "OUT_OF_STOCK")

    val specs: List<ToolSpec> = listOf(
        ToolSpec(
            name = "search_products",
            description = "Tìm hàng theo tên, danh mục, mã, vị trí, thông số hoặc tình trạng tồn kho để xem tồn kho và giá.",
            params = listOf(
                ToolParam(
                    "query",
                    ParamType.STRING,
                    "Từ khóa tên hàng, mã, vị trí hoặc thông số (có thể bỏ trống nếu lọc theo category hoặc stockStatus)",
                    required = false,
                ),
                ToolParam(
                    "category",
                    ParamType.STRING,
                    "Tên danh mục (ví dụ: Đồ điện, Đồ nước, Phụ kiện nhôm kính, Các vật phẩm khác)",
                    required = false,
                ),
                ToolParam(
                    "stockStatus",
                    ParamType.STRING,
                    "Lọc theo tình trạng tồn kho",
                    required = false,
                    enumValues = stockStatusNames,
                ),
                ToolParam(
                    "limit",
                    ParamType.INTEGER,
                    "Số kết quả tối đa (1..10, mặc định 5)",
                    required = false,
                ),
            ),
        ),
        ToolSpec(
            name = "find_alternatives",
            description = "Tìm tối đa 5 sản phẩm có tính năng/công dụng tương tự đang còn tồn theo productId, từ khóa mô tả công dụng (query), hoặc danh mục (category).",
            params = listOf(
                ToolParam("productId", ParamType.STRING, "Mã ID sản phẩm gốc trong kho (nếu có)", required = false),
                ToolParam(
                    "query",
                    ParamType.STRING,
                    "Từ khóa loại hàng/công dụng cần tìm mẫu tương tự (ví dụ: băng keo, ổ cắm, công tắc, bóng đèn)",
                    required = false,
                ),
                ToolParam(
                    "category",
                    ParamType.STRING,
                    "Danh mục hàng (chỉ dùng khi không có productId và query)",
                    required = false,
                ),
                ToolParam("tier", ParamType.STRING, "Mức giá áp dụng", required = false, enumValues = tierNames),
                ToolParam("limit", ParamType.INTEGER, "Số mẫu gợi ý tối đa (1..5, mặc định 5)", required = false),
            ),
        ),
        ToolSpec(
            name = "sales_summary",
            description = "Xem tổng doanh thu, lợi nhuận gộp, số hóa đơn và nợ phát sinh trong khoảng ngày.",
            params = listOf(
                ToolParam("from", ParamType.STRING, "Ngày bắt đầu yyyy-MM-dd"),
                ToolParam("to", ParamType.STRING, "Ngày kết thúc yyyy-MM-dd"),
            ),
        ),
        ToolSpec(
            name = "top_debts",
            description = "Xem danh sách công nợ có số dư lớn nhất hoặc tra công nợ của một khách hàng/nhà cung cấp cụ thể.",
            params = listOf(
                ToolParam("party", ParamType.STRING, "Loại đối tượng", enumValues = partyNames),
                ToolParam(
                    "query",
                    ParamType.STRING,
                    "Tên khách hàng/đối tượng cụ thể cần tra công nợ (bỏ trống để xem top nợ nhiều nhất)",
                    required = false,
                ),
                ToolParam("limit", ParamType.INTEGER, "Số dòng tối đa (1..20)", required = false),
            ),
        ),
    )
}

class ToolExecutor(
    private val products: ProductRepository,
    private val customers: CustomerRepository,
    private val suppliers: SupplierRepository,
    private val sales: SaleRepository,
    private val clock: Clock,
    private val zone: ZoneId,
) {
    suspend fun execute(call: ToolCall): ToolResult = try {
        when (call.name) {
            "search_products" -> searchProducts(call.args)
            "find_alternatives" -> findAlternatives(call.args)
            "sales_summary" -> salesSummary(call.args)
            "top_debts" -> topDebts(call.args)
            else -> errorResult("Công cụ không tồn tại: ${call.name}")
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        errorResult(e.message ?: "Lỗi thực thi công cụ")
    }

    private suspend fun searchProducts(args: JsonObject): ToolResult {
        val query = args["query"]?.jsonPrimitive?.content?.trim().orEmpty()
        val category = args["category"]?.jsonPrimitive?.content?.trim().orEmpty()
        val stockStatus = args["stockStatus"]?.jsonPrimitive?.content?.trim().orEmpty()
        if (query.isEmpty() && category.isEmpty() && stockStatus.isEmpty()) {
            return errorResult("Cần truyền ít nhất một trong các tham số query, category hoặc stockStatus")
        }
        val limit = (args["limit"]?.jsonPrimitive?.intOrNull ?: 5).coerceIn(1, 10)

        val all = products.observeAll().first()
        var filtered = if (category.isNotEmpty()) {
            filterByCategory(all, category)
        } else {
            all
        }

        filtered = when (stockStatus.uppercase()) {
            "", "ALL" -> filtered
            "IN_STOCK" -> filtered.filter { it.stockBase > 0L }
            "OUT_OF_STOCK" -> filtered.filter { it.stockBase <= 0L }
            "LOW_STOCK" -> filtered.filter { it.stockBase <= 5L }
            else -> return errorResult("Giá trị stockStatus không hợp lệ: $stockStatus")
        }

        val matches = if (query.isNotEmpty()) {
            ProductMatcher.search(query, filtered, limit = limit)
        } else if (stockStatus.equals("LOW_STOCK", ignoreCase = true) ||
            stockStatus.equals("OUT_OF_STOCK", ignoreCase = true)
        ) {
            filtered.sortedWith(compareBy<Product> { it.stockBase }.thenBy { TextFold.fold(it.name) }).take(limit)
        } else {
            filtered.sortedBy { TextFold.fold(it.name) }.take(limit)
        }

        if (matches.isEmpty()) {
            val categories = all.mapNotNull { it.category.trim().takeIf(String::isNotEmpty) }.distinct().sorted()
            val json = buildJsonObject {
                put("matches", JsonArray(emptyList()))
                put("note", "Không có hàng khớp trong kho")
                put(
                    "availableCategories",
                    buildJsonArray {
                        categories.forEach { add(JsonPrimitive(it)) }
                    },
                )
            }
            return ToolResult(json, emptyList())
        }

        val json = buildJsonObject {
            put(
                "matches",
                buildJsonArray {
                    for (p in matches) {
                        add(
                            buildJsonObject {
                                put("id", p.id)
                                put("name", p.name)
                                put("category", p.category)
                                put("location", p.location.ifBlank { "Chưa ghi vị trí" })
                                put("stock", Quantities.format(p.stockBase, p.units))
                                put("stockBase", p.stockBase)
                                put(
                                    "prices",
                                    buildJsonArray {
                                        for (unit in p.units) {
                                            val amount = PriceResolver.defaultPrice(p, unit.id) ?: continue
                                            add(
                                                buildJsonObject {
                                                    put("unit", unit.name)
                                                    put("amount", amount)
                                                    put("amountText", "${VndFormat.format(amount)}đ")
                                                },
                                            )
                                        }
                                    },
                                )
                            },
                        )
                    }
                },
            )
        }
        return ToolResult(json, matches.map { SourceRef.ProductRef(it.id) })
    }

    private suspend fun findAlternatives(args: JsonObject): ToolResult {
        val productId = args["productId"]?.jsonPrimitive?.content?.trim().orEmpty()
        val query = args["query"]?.jsonPrimitive?.content?.trim().orEmpty()
        val category = args["category"]?.jsonPrimitive?.content?.trim().orEmpty()
        if (productId.isEmpty() && query.isEmpty() && category.isEmpty()) {
            return errorResult("Cần ít nhất productId, query hoặc category")
        }

        val tierName = args["tier"]?.jsonPrimitive?.content?.trim()
        val tier = if (tierName.isNullOrEmpty()) {
            PriceTier.RETAIL
        } else {
            PriceTier.entries.firstOrNull { it.name == tierName }
                ?: return errorResult("Giá trị tier không hợp lệ: $tierName")
        }
        val limit = (args["limit"]?.jsonPrimitive?.intOrNull ?: 5).coerceIn(1, 5)

        val all = products.observeAll().first()
        val target = if (productId.isNotEmpty()) all.firstOrNull { it.id == productId } else null

        if (target != null) {
            val alts = RuleBasedSuggester.alternatives(target, tier, all, limit = 20)
                .filter { FunctionalProductMatcher.isFunctionallySimilar(target.name, it.product) }
                .take(limit)
            if (alts.isNotEmpty()) {
                val json = buildJsonObject {
                    put(
                        "alternatives",
                        buildJsonArray {
                            for (alt in alts) {
                                add(
                                    buildJsonObject {
                                        put("id", alt.product.id)
                                        put("name", alt.product.name)
                                        put("category", alt.product.category)
                                        put("location", alt.product.location.ifBlank { "Chưa ghi vị trí" })
                                        put("unit", alt.unitName)
                                        put("amount", alt.price)
                                        put("amountText", "${VndFormat.format(alt.price)}đ")
                                        put("stock", Quantities.format(alt.product.stockBase, alt.product.units))
                                    },
                                )
                            }
                        },
                    )
                }
                return ToolResult(json, alts.map { SourceRef.ProductRef(it.product.id) })
            }
            val inStockOthers = all.filter {
                it.id != target.id &&
                    it.stockBase > 0L &&
                    FunctionalProductMatcher.isFunctionallySimilar(target.name, it)
            }
            val ranked = ProductMatcher.rank(target.name, inStockOthers, limit = limit)
                .map { it.product }
                .ifEmpty { inStockOthers.sortedBy { TextFold.fold(it.name) }.take(limit) }
            return serializeAlternatives(ranked, tier, all)
        }

        val inStock = all.filter { it.stockBase > 0L }.ifEmpty { all }
        val candidates = when {
            query.isNotEmpty() -> {
                val functionalMatches = inStock.filter {
                    FunctionalProductMatcher.isFunctionallySimilar(query, it)
                }
                if (functionalMatches.isEmpty()) {
                    emptyList()
                } else {
                    val ranked = ProductMatcher.rank(query, functionalMatches, limit = limit)
                        .map { it.product }
                    val merged = (ranked + functionalMatches.sortedBy { TextFold.fold(it.name) })
                        .distinctBy { it.id }
                        .take(limit)
                    merged
                }
            }
            category.isNotEmpty() -> {
                filterByCategory(inStock, category)
                    .sortedBy { TextFold.fold(it.name) }
                    .take(limit)
            }
            else -> emptyList()
        }
        return serializeAlternatives(candidates, tier, all)
    }

    private fun filterByCategory(products: List<Product>, category: String): List<Product> {
        val foldedQuery = TextFold.fold(category)
        if (foldedQuery.isEmpty()) return products
        return products.filter { p ->
            val foldedCat = TextFold.fold(p.category)
            foldedCat.isNotEmpty() && (foldedCat.contains(foldedQuery) || foldedQuery.contains(foldedCat))
        }
    }

    private fun serializeAlternatives(
        candidates: List<Product>,
        tier: PriceTier,
        allProducts: List<Product>,
    ): ToolResult {
        if (candidates.isEmpty()) {
            val categories = allProducts.mapNotNull { it.category.trim().takeIf(String::isNotEmpty) }.distinct().sorted()
            val json = buildJsonObject {
                put("alternatives", JsonArray(emptyList()))
                put("note", "Chưa tìm thấy mẫu tương tự đang còn tồn trong kho")
                put(
                    "availableCategories",
                    buildJsonArray {
                        categories.forEach { add(JsonPrimitive(it)) }
                    },
                )
            }
            return ToolResult(json, emptyList())
        }
        val json = buildJsonObject {
            put(
                "alternatives",
                buildJsonArray {
                    for (p in candidates) {
                        val unit = p.units.firstOrNull {
                            PriceResolver.price(p, it.id, tier) != null || PriceResolver.defaultPrice(p, it.id) != null
                        } ?: p.units.firstOrNull()
                        val price = unit?.let {
                            PriceResolver.price(p, it.id, tier) ?: PriceResolver.defaultPrice(p, it.id)
                        }
                        add(
                            buildJsonObject {
                                put("id", p.id)
                                put("name", p.name)
                                put("category", p.category)
                                put("location", p.location.ifBlank { "Chưa ghi vị trí" })
                                if (unit != null) put("unit", unit.name)
                                if (price != null) {
                                    put("amount", price)
                                    put("amountText", "${VndFormat.format(price)}đ")
                                }
                                put("stock", Quantities.format(p.stockBase, p.units))
                            },
                        )
                    }
                },
            )
        }
        return ToolResult(json, candidates.map { SourceRef.ProductRef(it.id) })
    }

    private suspend fun salesSummary(args: JsonObject): ToolResult {
        val fromRaw = args["from"]?.jsonPrimitive?.content?.trim()
        val toRaw = args["to"]?.jsonPrimitive?.content?.trim()
        if (fromRaw.isNullOrEmpty() || toRaw.isNullOrEmpty()) {
            return errorResult("Thiếu tham số from hoặc to")
        }
        val fromDate = runCatching { LocalDate.parse(fromRaw) }.getOrNull()
            ?: return errorResult("Định dạng ngày from không hợp lệ: $fromRaw")
        val toDate = runCatching { LocalDate.parse(toRaw) }.getOrNull()
            ?: return errorResult("Định dạng ngày to không hợp lệ: $toRaw")
        val range = DateRange.ofDays(fromDate, toDate, zone).getOrElse {
            return errorResult(it.message ?: "Khoảng thời gian không hợp lệ")
        }

        val invoices = sales.observeSalesBetween(range.from, range.toExclusive).first()
        val summary = Report.summarize(invoices)

        val json = buildJsonObject {
            put("from", fromRaw)
            put("to", toRaw)
            put("revenue", summary.revenue)
            put("grossProfit", summary.grossProfit)
            put("invoiceCount", summary.invoiceCount)
            put("debtIssued", summary.debtIssued)
            put("revenueText", "${VndFormat.format(summary.revenue)}đ")
            put("grossProfitText", "${VndFormat.format(summary.grossProfit)}đ")
        }
        return ToolResult(
            json,
            listOf(
                SourceRef.SummaryRef(
                    from = fromDate,
                    to = toDate,
                    revenue = summary.revenue,
                    grossProfit = summary.grossProfit,
                    invoiceCount = summary.invoiceCount,
                    debtIssued = summary.debtIssued,
                ),
            ),
        )
    }

    private suspend fun topDebts(args: JsonObject): ToolResult {
        val partyRaw = args["party"]?.jsonPrimitive?.content?.trim()
            ?: return errorResult("Thiếu tham số party")
        val partyType = PartyType.entries.firstOrNull { it.name == partyRaw }
            ?: return errorResult("Giá trị party không hợp lệ: $partyRaw")

        val rawLimit = args["limit"]?.jsonPrimitive?.intOrNull ?: 5
        val limit = rawLimit.coerceIn(1, 20)
        val query = args["query"]?.jsonPrimitive?.content?.trim().orEmpty()
        val foldedQuery = TextFold.fold(query)

        val items: List<Triple<String, String, Long>>
        val total: Long
        if (partyType == PartyType.CUSTOMER) {
            val allCustomers = customers.observeCustomers().first()
            val matched = if (foldedQuery.isNotEmpty()) {
                allCustomers.filter { TextFold.fold(it.name).contains(foldedQuery) }
            } else {
                allCustomers.filter { it.balance > 0L }
            }
            total = matched.sumOf { it.balance }
            items = matched.sortedByDescending { it.balance }.take(limit).map { Triple(it.id, it.name, it.balance) }
        } else {
            val allSuppliers = suppliers.observeSuppliers().first()
            val matched = if (foldedQuery.isNotEmpty()) {
                allSuppliers.filter { TextFold.fold(it.name).contains(foldedQuery) }
            } else {
                allSuppliers.filter { it.balance > 0L }
            }
            total = matched.sumOf { it.balance }
            items = matched.sortedByDescending { it.balance }.take(limit).map { Triple(it.id, it.name, it.balance) }
        }

        val json = buildJsonObject {
            put("total", total)
            put("totalText", "${VndFormat.format(total)}đ")
            put(
                "items",
                buildJsonArray {
                    for ((id, name, balance) in items) {
                        add(
                            buildJsonObject {
                                put("id", id)
                                put("name", name)
                                put("balance", balance)
                                put("balanceText", "${VndFormat.format(balance)}đ")
                            },
                        )
                    }
                },
            )
        }
        return ToolResult(json, items.map { SourceRef.PartyRef(partyType, it.first) })
    }

    private fun errorResult(message: String) =
        ToolResult(JsonObject(mapOf("error" to JsonPrimitive(message))), emptyList())
}

internal object FunctionalProductMatcher {
    private val FAMILIES: List<List<String>> = listOf(
        // Tape & adhesives
        listOf("bang keo", "bang dinh", "bang tan", "keo dan", "keo", "silicon", "silicone", "tibon", "502"),
        // Sockets, switches, faceplates, plugs
        listOf("o cam", "o dien", "cong tac", "mat na", "de am", "hat cong tac", "hat o cam", "phich cam"),
        // Wires, cables, conduits
        listOf("day dien", "day cap", "cap dien", "ruot ga", "nep dien", "ong luon"),
        // Lighting
        listOf("bong den", "den led", "mang den", "tuyp led", "dui den", "chan den", "den"),
        // Breakers & distribution
        listOf("cb", "aptomat", "cau dao", "cau chi", "tu dien"),
        // Pipes, fittings, valves
        listOf("ong nuoc", "ong pvc", "ong ppr", "co nuoc", "te nuoc", "mang song", "noi ong", "van nuoc", "khoa nuoc"),
        // Faucets & shower
        listOf("voi xit", "voi nuoc", "cu sen", "tay sen", "day sen", "day cap nuoc", "siphon", "xa lavabo"),
        // Fasteners
        listOf("oc vit", "vit", "bu long", "tac ke", "dinh", "long den", "e cu"),
        // Aluminum / glass / door hardware
        listOf("ban le", "tay nam", "khoa cua", "chot cua", "banh xe", "ke goc", "ron", "gioang"),
        // Tools & sprays
        listOf("rp7", "binh xit", "but thu dien", "kim", "tua vit", "bua", "luoi cat", "da cat", "thuoc keo"),
    )

    private val STOP_TOKENS = setOf(
        "loai", "mau", "trong", "duc", "lon", "nho", "to", "moi", "cu",
        "tuong", "tu", "thay", "the", "cai", "cuon", "cay", "bo", "hop",
        "do", "dien", "nuoc", "phu", "kien", "khac", "vat", "pham",
        "size", "co", "hang", "san", "chinh",
    )

    private fun familyIndices(foldedText: String): Set<Int> {
        if (foldedText.isEmpty()) return emptySet()
        val padded = " $foldedText "
        val result = mutableSetOf<Int>()
        FAMILIES.forEachIndexed { idx, phrases ->
            val hit = phrases.any { phrase ->
                if (phrase.contains(' ')) {
                    padded.contains(" $phrase ")
                } else {
                    padded.contains(" $phrase ")
                }
            }
            if (hit) result += idx
        }
        return result
    }

    private fun meaningfulTokens(foldedText: String): Set<String> =
        foldedText.split(' ')
            .asSequence()
            .filter { it.length >= 2 && it !in STOP_TOKENS }
            .toSet()

    fun isFunctionallySimilar(queryText: String, product: Product): Boolean {
        val qFolded = TextFold.fold(queryText)
        if (qFolded.isEmpty()) return false

        val productLabels = buildList {
            add(TextFold.fold(product.name))
            product.aliases.forEach { add(TextFold.fold(it)) }
        }.filter { it.isNotEmpty() }
        if (productLabels.isEmpty()) return false

        val qFamilies = familyIndices(qFolded)
        if (qFamilies.isNotEmpty()) {
            return productLabels.any { label ->
                familyIndices(label).any { it in qFamilies }
            }
        }

        val qTokens = meaningfulTokens(qFolded)
        if (qTokens.isEmpty()) return false
        return productLabels.any { label ->
            val pTokens = meaningfulTokens(label)
            qTokens.any { qt ->
                qt in pTokens || pTokens.any { pt -> pt.startsWith(qt) || qt.startsWith(pt) }
            }
        }
    }
}
