package com.example.hitasshop.feature.purchase

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.hitasshop.domain.InvoiceNumber
import com.example.hitasshop.domain.LineMath
import com.example.hitasshop.domain.PartyMatcher
import com.example.hitasshop.domain.PriceResolver
import com.example.hitasshop.domain.PurchaseBuilder
import com.example.hitasshop.domain.PurchaseDraft
import com.example.hitasshop.domain.PurchaseDraftLine
import com.example.hitasshop.domain.PurchaseError
import com.example.hitasshop.domain.PurchaseOutcome
import com.example.hitasshop.domain.Quantities
import com.example.hitasshop.domain.QuickAddResult
import com.example.hitasshop.domain.TextFold
import com.example.hitasshop.domain.VndFormat
import com.example.hitasshop.domain.catalog.CatalogFilter
import com.example.hitasshop.domain.catalog.StockFilter
import com.example.hitasshop.domain.import.MoneyParser
import com.example.hitasshop.domain.model.Product
import com.example.hitasshop.domain.model.Supplier
import com.example.hitasshop.domain.repo.CommitResult
import com.example.hitasshop.domain.repo.ProductRepository
import com.example.hitasshop.domain.repo.PurchaseRepository
import com.example.hitasshop.domain.repo.SupplierRepository
import com.example.hitasshop.feature.sale.CatalogItemUi
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.Clock
import java.time.ZoneId
import javax.inject.Inject
import kotlin.random.Random

sealed interface SubmitResult {
    data class Saved(val number: String) : SubmitResult
    data class Failed(val message: String) : SubmitResult
}

data class PurchaseUiLine(
    val productId: String,
    val productName: String,
    val unitId: String,
    val unitName: String,
    val factor: Long,
    val qtyBase: Long,
    val unitCost: Long,
    val lineTotal: Long,
    val needsCost: Boolean = unitCost <= 0L,
)

data class PurchaseUiState(
    val suppliers: List<Supplier> = emptyList(),
    val products: List<Product> = emptyList(),
    val selectedSupplierId: String? = null,
    val lines: List<PurchaseUiLine> = emptyList(),
    val total: Long = 0L,
    val paid: Long = 0L,
    val paidText: String = "",
    val debt: Long = 0L,
    val error: String? = null,
    val query: String = "",
    val category: String? = null,
    val categories: List<String> = emptyList(),
    val catalog: List<CatalogItemUi> = emptyList(),
    val supplierQuery: String = "",
    val supplierMatches: List<Supplier> = emptyList(),
    val canQuickAddSupplier: Boolean = false,
    val lineCount: Int = 0,
)

@HiltViewModel
class PurchaseViewModel @Inject constructor(
    private val products: ProductRepository,
    private val suppliers: SupplierRepository,
    private val purchases: PurchaseRepository,
    private val clock: Clock,
    private val random: Random,
) : ViewModel() {

    private val _state = MutableStateFlow(PurchaseUiState())
    val state: StateFlow<PurchaseUiState> = _state.asStateFlow()

    private var productMap: Map<String, Product> = emptyMap()
    private var supplierMap: Map<String, Supplier> = emptyMap()
    private var paidManuallyEdited = false
    private var pendingNumber: String? = null
    private var submitting = false

    init {
        viewModelScope.launch {
            products.observeAll().collect { list ->
                productMap = list.associateBy { it.id }
                _state.update { recalc(it.copy(products = list.sortedBy { p -> p.name.lowercase() })) }
            }
        }
        viewModelScope.launch {
            suppliers.observeSuppliers().collect { list ->
                supplierMap = list.associateBy { it.id }
                _state.update { recalc(it.copy(suppliers = list.sortedBy { s -> s.name.lowercase() })) }
            }
        }
    }

    fun selectSupplier(id: String) {
        _state.update { recalc(it.copy(selectedSupplierId = id, error = null)) }
    }

    fun setQuery(q: String) {
        _state.update { recalc(it.copy(query = q)) }
    }

    fun setCategory(c: String?) {
        _state.update { recalc(it.copy(category = c)) }
    }

    fun setSupplierQuery(q: String) {
        _state.update { recalc(it.copy(supplierQuery = q)) }
    }

    fun tap(productId: String) {
        val product = productMap[productId] ?: return
        val unit = product.units.firstOrNull { it.id == product.purchaseUnitId }
            ?: product.units.firstOrNull()
            ?: return
        _state.update { s ->
            val idx = s.lines.indexOfFirst { it.productId == productId && it.unitId == unit.id }
            val nextLines = if (idx >= 0) {
                s.lines.toMutableList().apply {
                    val existing = this[idx]
                    val nextQty = existing.qtyBase + unit.factor
                    this[idx] = existing.copy(
                        qtyBase = nextQty,
                        lineTotal = LineMath.lineTotal(nextQty, existing.factor, existing.unitCost),
                    )
                }
            } else {
                val cost = PriceResolver.costPerUnit(product, unit.id) ?: 0L
                s.lines + PurchaseUiLine(
                    productId = product.id,
                    productName = product.name,
                    unitId = unit.id,
                    unitName = unit.name,
                    factor = unit.factor,
                    qtyBase = unit.factor,
                    unitCost = cost,
                    lineTotal = LineMath.lineTotal(unit.factor, unit.factor, cost),
                    needsCost = cost <= 0L,
                )
            }
            recalc(s.copy(lines = nextLines, error = null))
        }
    }

    fun step(index: Int, deltaUnits: Int) {
        if (deltaUnits == 0) return
        _state.update { s ->
            if (index !in s.lines.indices) return@update s
            val line = s.lines[index]
            val nextQty = line.qtyBase + deltaUnits.toLong() * line.factor
            val nextLines = if (nextQty <= 0L) {
                s.lines.filterIndexed { i, _ -> i != index }
            } else {
                s.lines.toMutableList().apply {
                    this[index] = line.copy(
                        qtyBase = nextQty,
                        lineTotal = LineMath.lineTotal(nextQty, line.factor, line.unitCost),
                    )
                }
            }
            recalc(s.copy(lines = nextLines, error = null))
        }
    }

    fun setCost(index: Int, text: String) {
        _state.update { s ->
            if (index !in s.lines.indices) return@update s
            val line = s.lines[index]
            val parsed = (MoneyParser.parse(text) ?: 0L).coerceAtLeast(0L)
            val nextLines = s.lines.toMutableList().apply {
                this[index] = line.copy(
                    unitCost = parsed,
                    lineTotal = LineMath.lineTotal(line.qtyBase, line.factor, parsed),
                    needsCost = parsed <= 0L,
                )
            }
            recalc(s.copy(lines = nextLines, error = null))
        }
    }

    suspend fun quickAddSupplier(name: String): QuickAddResult<Supplier> {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return QuickAddResult.BlankName
        val folded = TextFold.fold(trimmed)
        val existing = supplierMap.values.firstOrNull { TextFold.fold(it.name) == folded }
        if (existing != null) {
            selectSupplier(existing.id)
            setSupplierQuery("")
            return QuickAddResult.Existing(existing)
        }
        val newSup = Supplier(id = "", name = trimmed)
        val id = suppliers.upsert(newSup)
        val created = suppliers.getSupplier(id) ?: newSup.copy(id = id)
        supplierMap = supplierMap + (id to created)
        _state.update { s ->
            val updatedList = (s.suppliers.filterNot { it.id == id } + created)
                .sortedBy { it.name.lowercase() }
            recalc(
                s.copy(
                    suppliers = updatedList,
                    selectedSupplierId = id,
                    supplierQuery = "",
                    error = null,
                ),
            )
        }
        return QuickAddResult.Created(created)
    }

    fun addLine(productId: String, unitId: String, qtyText: String, unitCostText: String) {
        val product = productMap[productId] ?: return setError("Không tìm thấy hàng")
        val unit = product.units.find { it.id == unitId } ?: return setError("Không tìm thấy đơn vị")
        val qtyBase = Quantities.parse(qtyText, unit.factor)
            ?: return setError("Số lượng không hợp lệ")
        val unitCost = unitCostText.trim().replace(".", "").replace(",", "").toLongOrNull()
            ?.takeIf { it > 0L }
            ?: return setError("Giá nhập không hợp lệ")

        val lineTotal = LineMath.lineTotal(unitCost, qtyBase, unit.factor)
        val line = PurchaseUiLine(product.id, product.name, unit.id, unit.name, unit.factor, qtyBase, unitCost, lineTotal)
        _state.update { s -> recalc(s.copy(lines = s.lines + line, error = null)) }
    }

    fun removeLine(index: Int) {
        _state.update { s ->
            if (index !in s.lines.indices) return@update s
            val nextLines = s.lines.filterIndexed { i, _ -> i != index }
            if (nextLines.isEmpty()) pendingNumber = null
            recalc(s.copy(lines = nextLines, error = null))
        }
    }

    fun setPaid(amountText: String) {
        paidManuallyEdited = true
        val cleaned = amountText.trim().replace(".", "").replace(",", "")
        val paid = if (cleaned.isEmpty()) 0L else cleaned.toLongOrNull() ?: return setError("Số tiền không hợp lệ")
        _state.update { s -> recalc(s.copy(paid = paid, paidText = amountText, error = null)) }
    }

    suspend fun submit(): SubmitResult {
        if (submitting) return SubmitResult.Failed("Đang lưu hóa đơn")
        submitting = true
        try {
            val s = _state.value
            val supplier = s.selectedSupplierId?.let { supplierMap[it] }
                ?: return SubmitResult.Failed("Chưa chọn nhà cung cấp").also { setError(it.message) }
            val number = pendingNumber ?: InvoiceNumber.generate(
                "NH",
                clock.instant(),
                ZoneId.of("Asia/Ho_Chi_Minh"),
                random,
            ).also { pendingNumber = it }
            val draft = PurchaseDraft(
                supplierId = supplier.id,
                lines = s.lines.map { PurchaseDraftLine(it.productId, it.unitId, it.qtyBase, it.unitCost) },
                paid = s.paid,
            )
            return when (val out = PurchaseBuilder.build(draft, productMap, supplier, number, clock.instant())) {
                is PurchaseOutcome.Ok -> when (val res = purchases.commit(out)) {
                    CommitResult.Committed, CommitResult.Queued, CommitResult.AlreadyCommitted -> {
                        paidManuallyEdited = false
                        pendingNumber = null
                        _state.update {
                            recalc(
                                it.copy(
                                    lines = emptyList(),
                                    total = 0L,
                                    paid = 0L,
                                    paidText = "",
                                    debt = 0L,
                                    error = null,
                                ),
                            )
                        }
                        SubmitResult.Saved(number)
                    }
                    is CommitResult.Failed -> {
                        val msg = res.cause.message ?: "Lưu hóa đơn nhập thất bại"
                        setError(msg)
                        SubmitResult.Failed(msg)
                    }
                }
                is PurchaseOutcome.Rejected -> {
                    val msg = when (out.error) {
                        PurchaseError.EmptyCart -> "Chưa có dòng hàng nào"
                        is PurchaseError.UnknownProduct -> "Không tìm thấy hàng"
                        is PurchaseError.UnknownUnit -> "Đơn vị không hợp lệ"
                        is PurchaseError.InvalidCost -> "Giá nhập phải > 0"
                        PurchaseError.PaidExceedsTotal -> "Tiền trả vượt quá tổng hóa đơn"
                    }
                    setError(msg)
                    SubmitResult.Failed(msg)
                }
            }
        } finally {
            submitting = false
        }
    }

    private fun recalc(s: PurchaseUiState): PurchaseUiState {
        val total = s.lines.sumOf { it.lineTotal }
        val paid = if (paidManuallyEdited) s.paid else total
        val paidText = if (paidManuallyEdited) s.paidText else total.toString()
        val categories = CatalogFilter.categories(s.products)
        val activeCategory = s.category?.takeIf { it in categories }
        val filteredProducts = CatalogFilter.apply(s.products, s.query, activeCategory, StockFilter.ALL)
        val catalog = filteredProducts.map { product ->
            val unit = product.units.firstOrNull { it.id == product.purchaseUnitId }
                ?: product.units.firstOrNull()
            val cost = unit?.let { PriceResolver.costPerUnit(product, it.id) }
            val priceText = if (cost != null && cost > 0L && unit != null) {
                "${VndFormat.format(cost)} đ / ${unit.name}"
            } else {
                "Chưa có giá nhập"
            }
            val lineIdx = s.lines.indexOfFirst { it.productId == product.id }
            val line = if (lineIdx >= 0) s.lines[lineIdx] else null
            CatalogItemUi(
                product = product,
                priceText = priceText,
                stockText = Quantities.format(product.stockBase, product.units),
                outOfStock = product.stockBase <= 0L,
                units = product.units,
                cartUnitId = line?.unitId,
                cartUnitName = line?.unitName,
                cartCount = line?.let { formatRawCount(it.qtyBase, it.factor) },
                cartLineIndex = if (lineIdx >= 0) lineIdx else null,
            )
        }
        val foldedSupQuery = TextFold.fold(s.supplierQuery)
        val allSupSorted = s.suppliers.sortedBy { TextFold.fold(it.name) }
        val supplierMatches = if (foldedSupQuery.isEmpty()) {
            allSupSorted
        } else {
            PartyMatcher.search(s.supplierQuery, allSupSorted, { it.name }, limit = 8)
        }
        val canQuickAddSupplier = foldedSupQuery.isNotEmpty() &&
            allSupSorted.none { TextFold.fold(it.name) == foldedSupQuery }

        return s.copy(
            total = total,
            paid = paid,
            paidText = paidText,
            debt = total - paid,
            category = activeCategory,
            categories = categories,
            catalog = catalog,
            supplierMatches = supplierMatches,
            canQuickAddSupplier = canQuickAddSupplier,
            lineCount = s.lines.size,
        )
    }

    private fun formatRawCount(qtyBase: Long, factor: Long): String =
        BigDecimal.valueOf(qtyBase)
            .divide(BigDecimal.valueOf(factor.coerceAtLeast(1L)), 4, java.math.RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
            .replace('.', ',')

    private fun setError(msg: String) {
        _state.update { it.copy(error = msg) }
    }
}
