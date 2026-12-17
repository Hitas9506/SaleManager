package com.example.salemanager.feature.purchase

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.salemanager.core.StoreEventPublisher
import com.example.salemanager.domain.DiscountMath
import com.example.salemanager.domain.InvoiceNumber
import com.example.salemanager.domain.LineMath
import com.example.salemanager.domain.PartyMatcher
import com.example.salemanager.domain.PriceResolver
import com.example.salemanager.domain.PurchaseBuilder
import com.example.salemanager.domain.PurchaseDraft
import com.example.salemanager.domain.PurchaseDraftLine
import com.example.salemanager.domain.PurchaseError
import com.example.salemanager.domain.PurchaseOutcome
import com.example.salemanager.domain.Quantities
import com.example.salemanager.domain.QuickAddResult
import com.example.salemanager.domain.TextFold
import com.example.salemanager.domain.VndFormat
import com.example.salemanager.domain.catalog.CatalogFilter
import com.example.salemanager.domain.catalog.StockFilter
import com.example.salemanager.domain.import.MoneyParser
import com.example.salemanager.domain.model.Product
import com.example.salemanager.domain.model.Supplier
import com.example.salemanager.domain.repo.CommitResult
import com.example.salemanager.domain.repo.ProductRepository
import com.example.salemanager.domain.repo.PurchaseRepository
import com.example.salemanager.domain.repo.SupplierRepository
import com.example.salemanager.feature.sale.CatalogItemUi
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
    val grossUnitCost: Long = unitCost,
    val discountPercent: Double = 0.0,
    val discountText: String = DiscountMath.formatPercent(discountPercent),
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
    private val eventPublisher: StoreEventPublisher? = null,
) : ViewModel() {

    private val _state = MutableStateFlow(PurchaseUiState())
    val state: StateFlow<PurchaseUiState> = _state.asStateFlow()

    private var productMap: Map<String, Product> = emptyMap()
    private var supplierMap: Map<String, Supplier> = emptyMap()
    private var paidManuallyEdited = false
    private var pendingNumber: String? = null
    private var submitting = false
    private var pendingDraftLines = mutableListOf<PurchaseDraftLine>()
    private var pendingSupplierName: String = ""
    private var cachedProductsForCategories: List<Product>? = null
    private var cachedCategories: List<String> = emptyList()
    private var cachedFilterKey: Triple<List<Product>, String, String?>? = null
    private var cachedFilteredProducts: List<Product> = emptyList()
    private var cachedSuppliersRef: List<Supplier>? = null
    private var cachedSortedSuppliers: List<Supplier> = emptyList()

    init {
        viewModelScope.launch {
            products.observeAll().collect { list ->
                productMap = list.associateBy { it.id }
                flushPendingDrafts()
                _state.update { recalc(it.copy(products = list.sortedBy { p -> p.name.lowercase() })) }
            }
        }
        viewModelScope.launch {
            suppliers.observeSuppliers().collect { list ->
                supplierMap = list.associateBy { it.id }
                val matchedSupplierId = resolvePendingSupplierId()
                _state.update { s ->
                    val nextSupId = s.selectedSupplierId ?: matchedSupplierId
                    recalc(s.copy(suppliers = list.sortedBy { sup -> sup.name.lowercase() }, selectedSupplierId = nextSupId))
                }
            }
        }
    }

    private fun resolveDraftLine(d: PurchaseDraftLine): PurchaseUiLine? {
        val product = productMap[d.productId] ?: return null
        val unit = product.units.find { it.id == d.unitId } ?: return null
        val gross = d.grossUnitCost.takeIf { it > 0L }
            ?: d.unitCost.takeIf { it > 0L }
            ?: PriceResolver.costPerUnit(product, unit.id)
            ?: 0L
        val pct = d.discountPercent.coerceIn(0.0, 100.0)
        val net = if (pct > 0.0) {
            DiscountMath.applyDiscount(gross, pct)
        } else {
            d.unitCost.takeIf { it > 0L } ?: gross
        }
        return PurchaseUiLine(
            productId = product.id,
            productName = product.name,
            unitId = unit.id,
            unitName = unit.name,
            factor = unit.factor,
            qtyBase = d.qtyBase,
            unitCost = net,
            lineTotal = LineMath.lineTotal(net, d.qtyBase, unit.factor),
            needsCost = net <= 0L,
            grossUnitCost = gross,
            discountPercent = pct,
            discountText = DiscountMath.formatPercent(pct),
        )
    }

    fun loadLines(draftLines: List<PurchaseDraftLine>, supplierName: String = "") {
        if (draftLines.isEmpty() && supplierName.isBlank()) return
        if (supplierName.isNotBlank()) {
            pendingSupplierName = supplierName.trim()
        }
        val unresolved = mutableListOf<PurchaseDraftLine>()
        val resolvedToAdd = mutableListOf<PurchaseUiLine>()
        draftLines.forEach { d ->
            val uiLine = resolveDraftLine(d)
            if (uiLine != null) {
                resolvedToAdd += uiLine
            } else {
                unresolved += d
            }
        }
        if (unresolved.isNotEmpty()) {
            pendingDraftLines += unresolved
        }
        val matchedSupId = resolvePendingSupplierId()
        _state.update { s ->
            val merged = mergeUiLines(s.lines, resolvedToAdd)
            val nextSupId = s.selectedSupplierId ?: matchedSupId
            val nextSupQuery = if (nextSupId == null && pendingSupplierName.isNotBlank()) {
                pendingSupplierName
            } else {
                s.supplierQuery
            }
            recalc(
                s.copy(
                    lines = merged,
                    selectedSupplierId = nextSupId,
                    supplierQuery = nextSupQuery,
                    error = null,
                ),
            )
        }
    }

    private fun flushPendingDrafts() {
        if (pendingDraftLines.isEmpty()) return
        val remaining = mutableListOf<PurchaseDraftLine>()
        val resolved = mutableListOf<PurchaseUiLine>()
        pendingDraftLines.forEach { d ->
            val uiLine = resolveDraftLine(d)
            if (uiLine != null) {
                resolved += uiLine
            } else {
                remaining += d
            }
        }
        pendingDraftLines.clear()
        pendingDraftLines.addAll(remaining)
        if (resolved.isNotEmpty()) {
            _state.update { s -> recalc(s.copy(lines = mergeUiLines(s.lines, resolved), error = null)) }
        }
    }

    private fun resolvePendingSupplierId(): String? {
        if (pendingSupplierName.isBlank() || supplierMap.isEmpty()) return null
        val folded = TextFold.fold(pendingSupplierName)
        if (folded.isEmpty()) return null
        val exact = supplierMap.values.firstOrNull { TextFold.fold(it.name) == folded }
        if (exact != null) {
            pendingSupplierName = ""
            return exact.id
        }
        val matches = PartyMatcher.search(pendingSupplierName, supplierMap.values.toList(), { it.name }, limit = 2)
        return if (matches.size == 1) {
            pendingSupplierName = ""
            matches[0].id
        } else {
            null
        }
    }

    private fun mergeUiLines(
        current: List<PurchaseUiLine>,
        incoming: List<PurchaseUiLine>,
    ): List<PurchaseUiLine> {
        if (incoming.isEmpty()) return current
        val result = current.toMutableList()
        incoming.forEach { item ->
            val idx = result.indexOfFirst { it.productId == item.productId && it.unitId == item.unitId }
            if (idx >= 0) {
                val existing = result[idx]
                val nextQty = existing.qtyBase + item.qtyBase
                val useIncoming = item.unitCost > 0L
                val nextGross = if (useIncoming) item.grossUnitCost else existing.grossUnitCost
                val nextPct = if (useIncoming) item.discountPercent else existing.discountPercent
                val nextDiscountText = if (useIncoming) item.discountText else existing.discountText
                val nextCost = if (useIncoming) item.unitCost else existing.unitCost
                result[idx] = existing.copy(
                    qtyBase = nextQty,
                    unitCost = nextCost,
                    lineTotal = LineMath.lineTotal(nextCost, nextQty, existing.factor),
                    needsCost = nextCost <= 0L,
                    grossUnitCost = nextGross,
                    discountPercent = nextPct,
                    discountText = nextDiscountText,
                )
            } else {
                result += item
            }
        }
        return result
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
                        lineTotal = LineMath.lineTotal(existing.unitCost, nextQty, existing.factor),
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
                    lineTotal = LineMath.lineTotal(cost, unit.factor, unit.factor),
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
                        lineTotal = LineMath.lineTotal(line.unitCost, nextQty, line.factor),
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
            val gross = (MoneyParser.parse(text) ?: 0L).coerceAtLeast(0L)
            val net = DiscountMath.applyDiscount(gross, line.discountPercent)
            val nextLines = s.lines.toMutableList().apply {
                this[index] = line.copy(
                    grossUnitCost = gross,
                    unitCost = net,
                    lineTotal = LineMath.lineTotal(net, line.qtyBase, line.factor),
                    needsCost = net <= 0L,
                )
            }
            recalc(s.copy(lines = nextLines, error = null))
        }
    }

    fun setDiscount(index: Int, text: String) {
        _state.update { s ->
            if (index !in s.lines.indices) return@update s
            val line = s.lines[index]
            val sanitized = DiscountMath.sanitizePercentInput(text)
            val pct = DiscountMath.parsePercent(sanitized) ?: 0.0
            val net = DiscountMath.applyDiscount(line.grossUnitCost, pct)
            val nextLines = s.lines.toMutableList().apply {
                this[index] = line.copy(
                    discountPercent = pct,
                    discountText = sanitized,
                    unitCost = net,
                    lineTotal = LineMath.lineTotal(net, line.qtyBase, line.factor),
                    needsCost = net <= 0L,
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
                ?: supplierMap.values.firstOrNull()
                ?: run {
                    val fallback = Supplier(id = DEFAULT_SUPPLIER_ID, name = "Nhập kho")
                    val id = suppliers.upsert(fallback)
                    val saved = suppliers.getSupplier(id) ?: fallback.copy(id = id)
                    supplierMap = supplierMap + (saved.id to saved)
                    saved
                }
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
                        viewModelScope.launch { eventPublisher?.publishPurchase(out.invoice) }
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
        if (cachedProductsForCategories !== s.products) {
            cachedProductsForCategories = s.products
            cachedCategories = CatalogFilter.categories(s.products)
        }
        val categories = cachedCategories
        val activeCategory = s.category?.takeIf { it.isNotBlank() }
        val filterKey = Triple(s.products, s.query, activeCategory)
        if (cachedFilterKey != filterKey) {
            cachedFilterKey = filterKey
            cachedFilteredProducts = CatalogFilter.apply(s.products, s.query, activeCategory, StockFilter.ALL)
        }
        val filteredProducts = cachedFilteredProducts
        val firstLineByProduct = buildMap<String, IndexedValue<PurchaseUiLine>>(s.lines.size) {
            s.lines.forEachIndexed { idx, line ->
                putIfAbsent(line.productId, IndexedValue(idx, line))
            }
        }
        val catalog = filteredProducts.map { product ->
            val unit = product.units.firstOrNull { it.id == product.purchaseUnitId }
                ?: product.units.firstOrNull()
            val cost = unit?.let { PriceResolver.costPerUnit(product, it.id) }
            val priceText = if (cost != null && cost > 0L) {
                "${VndFormat.format(cost)} đ / ${unit.name}"
            } else {
                "Chưa có giá nhập"
            }
            val matched = firstLineByProduct[product.id]
            val line = matched?.value
            CatalogItemUi(
                product = product,
                priceText = priceText,
                stockText = Quantities.format(product.stockBase, product.units),
                outOfStock = product.stockBase <= 0L,
                units = product.units,
                cartUnitId = line?.unitId,
                cartUnitName = line?.unitName,
                cartCount = line?.let { formatRawCount(it.qtyBase, it.factor) },
                cartLineIndex = matched?.index,
            )
        }
        if (cachedSuppliersRef !== s.suppliers) {
            cachedSuppliersRef = s.suppliers
            cachedSortedSuppliers = s.suppliers.sortedBy { TextFold.fold(it.name) }
        }
        val allSupSorted = cachedSortedSuppliers
        val foldedSupQuery = TextFold.fold(s.supplierQuery)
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

    private companion object {
        const val DEFAULT_SUPPLIER_ID = "default_supplier"
    }
}
