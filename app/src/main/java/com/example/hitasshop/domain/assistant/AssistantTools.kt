package com.example.hitasshop.domain.assistant

import com.example.hitasshop.domain.DateRange
import com.example.hitasshop.domain.PriceResolver
import com.example.hitasshop.domain.Quantities
import com.example.hitasshop.domain.Report
import com.example.hitasshop.domain.VndFormat
import com.example.hitasshop.domain.model.PartyType
import com.example.hitasshop.domain.model.PriceTier
import com.example.hitasshop.domain.repo.CustomerRepository
import com.example.hitasshop.domain.repo.ProductRepository
import com.example.hitasshop.domain.repo.SaleRepository
import com.example.hitasshop.domain.repo.SupplierRepository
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

    val specs: List<ToolSpec> = listOf(
        ToolSpec(
            name = "search_products",
            description = "Tìm hàng theo tên, danh mục, mã hoặc thông số để xem tồn kho và giá.",
            params = listOf(
                ToolParam("query", ParamType.STRING, "Từ khóa tên hàng, mã hoặc thông số"),
            ),
        ),
        ToolSpec(
            name = "find_alternatives",
            description = "Tìm hàng thay thế cùng loại đang còn tồn và giá gần nhất.",
            params = listOf(
                ToolParam("productId", ParamType.STRING, "Mã ID sản phẩm gốc"),
                ToolParam("tier", ParamType.STRING, "Mức giá áp dụng", required = false, enumValues = tierNames),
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
            description = "Xem danh sách công nợ khách hàng có số dư lớn nhất.",
            params = listOf(
                ToolParam("party", ParamType.STRING, "Loại đối tượng", enumValues = partyNames),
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
        val query = args["query"]?.jsonPrimitive?.content?.trim()
        if (query.isNullOrEmpty()) return errorResult("Thiếu tham số query")

        val all = products.observeAll().first()
        val matches = ProductMatcher.search(query, all, limit = 5)
        if (matches.isEmpty()) {
            val json = buildJsonObject {
                put("matches", JsonArray(emptyList()))
                put("note", "Không có hàng khớp trong kho")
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
        val productId = args["productId"]?.jsonPrimitive?.content?.trim()
        if (productId.isNullOrEmpty()) return errorResult("Thiếu tham số productId")

        val tierName = args["tier"]?.jsonPrimitive?.content?.trim()
        val tier = if (tierName.isNullOrEmpty()) {
            PriceTier.RETAIL
        } else {
            PriceTier.entries.firstOrNull { it.name == tierName }
                ?: return errorResult("Giá trị tier không hợp lệ: $tierName")
        }

        val all = products.observeAll().first()
        val target = all.firstOrNull { it.id == productId }
            ?: return errorResult("Không tìm thấy sản phẩm $productId")

        val alts = RuleBasedSuggester.alternatives(target, tier, all)
        val json = buildJsonObject {
            put(
                "alternatives",
                buildJsonArray {
                    for (alt in alts) {
                        add(
                            buildJsonObject {
                                put("id", alt.product.id)
                                put("name", alt.product.name)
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

        val items: List<Triple<String, String, Long>>
        val total: Long
        if (partyType == PartyType.CUSTOMER) {
            val positive = customers.observeCustomers().first().filter { it.balance > 0L }
            total = positive.sumOf { it.balance }
            items = positive.sortedByDescending { it.balance }.take(limit).map { Triple(it.id, it.name, it.balance) }
        } else {
            val positive = suppliers.observeSuppliers().first().filter { it.balance > 0L }
            total = positive.sumOf { it.balance }
            items = positive.sortedByDescending { it.balance }.take(limit).map { Triple(it.id, it.name, it.balance) }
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
