package com.example.salemanager.feature.sale

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.salemanager.core.StoreEventPublisher
import com.example.salemanager.domain.InvoiceNumber
import com.example.salemanager.domain.LineMath
import com.example.salemanager.domain.PartyMatcher
import com.example.salemanager.domain.PriceResolver
import com.example.salemanager.domain.Quantities
import com.example.salemanager.domain.QuickAddResult
import com.example.salemanager.domain.SaleBuilder
import com.example.salemanager.domain.SaleDraft
import com.example.salemanager.domain.SaleDraftLine
import com.example.salemanager.domain.SaleError
import com.example.salemanager.domain.SaleOutcome
import com.example.salemanager.domain.TextFold
import com.example.salemanager.domain.VndFormat
import com.example.salemanager.domain.catalog.CatalogFilter
import com.example.salemanager.domain.catalog.DefaultUnit
import com.example.salemanager.domain.catalog.StockFilter
import com.example.salemanager.domain.model.Customer
import com.example.salemanager.domain.model.PriceTier
import com.example.salemanager.domain.model.Product
import com.example.salemanager.domain.model.UnitDef
import com.example.salemanager.domain.repo.CommitResult
import com.example.salemanager.domain.repo.CustomerRepository
import com.example.salemanager.domain.repo.ProductRepository
import com.example.salemanager.domain.repo.SaleRepository
import com.example.salemanager.feature.purchase.SubmitResult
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

data class SaleUiLine(
    val productId: String,
    val productName: String,
    val unitId: String,
    val unitName: String,
    val factor: Long,
    val qtyBase: Long,
    val listPrice: Long,
    val unitPrice: Long,
    val isOverridden: Boolean,
    val lineTotal: Long,
)

data class CatalogItemUi(
    val product: Product,
    val priceText: String,
    val stockText: String,
    val outOfStock: Boolean,
    val units: List<UnitDef>,
    val cartUnitId: String?,
    val cartUnitName: String?,
    val cartCount: String?,
    val cartLineIndex: Int?,
)

data class SaleUiState(
    val customers: List<Customer> = emptyList(),
    val products: List<Product> = emptyList(),
    val catalog: List<CatalogItemUi> = emptyList(),
    val query: String = "",
    val category: String? = null,
    val stockFilter: StockFilter = StockFilter.IN_STOCK,
    val categories: List<String> = emptyList(),
    val lineCount: Int = 0,
    val selectedCustomerId: String? = null,
    val customerQuery: String = "",
    val customerMatches: List<Customer> = emptyList(),
    val canQuickAdd: Boolean = false,
    val onCredit: Boolean = false,
    val canCredit: Boolean = false,
    val tier: PriceTier = PriceTier.RETAIL,
    val lines: List<SaleUiLine> = emptyList(),
    val total: Long = 0L,
    val paid: Long = 0L,
    val paidText: String = "",
    val debt: Long = 0L,
    val preview: SaleOutcome? = null,
    val error: String? = null,
)

@HiltViewModel
class SaleViewModel @Inject constructor(
    private val products: ProductRepository,
    private val customers: CustomerRepository,
    private val sales: SaleRepository,
    private val clock: Clock,
    private val random: Random,
    private val eventPublisher: StoreEventPublisher? = null,
) : ViewModel() {

    private data class DraftEntry(
        val productId: String,
        val unitId: String,
        val qtyBase: Long,
        val overrideUnitPrice: Long? = null,
    )

    private val entries = mutableListOf<DraftEntry>()
    private var productMap: Map<String, Product> = emptyMap()
    private var customerMap: Map<String, Customer> = emptyMap()
    private var paidManuallyEdited = false
    private var pendingNumber: String? = null
    private var pendingLinesSnapshot: List<DraftEntry>? = null
    private var submitting = false
    private var cachedProductMap: Map<String, Product>? = null
    private var cachedAllProducts: List<Product> = emptyList()
    private var cachedCategories: List<String> = emptyList()
    private var cachedFilterKey: Triple<Map<String, Product>, String, String?>? = null
    private var cachedFilteredProducts: List<Product> = emptyList()

    private val _state = MutableStateFlow(SaleUiState())
    val state: StateFlow<SaleUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            products.observeAll().collect { list ->
                productMap = list.associateBy { it.id }
                _state.update { it.copy(products = list.sortedBy { p -> p.name.lowercase() }) }
                recompute()
            }
        }
        viewModelScope.launch {
            customers.observeCustomers().collect { list ->
                customerMap = list.associateBy { it.id }
                _state.update { it.copy(customers = list.sortedBy { c -> c.name.lowercase() }) }
                recompute()
            }
        }
    }

    fun selectCustomer(id: String?) {
        val current = _state.value
        val nextOnCredit = if (id == null) false else current.onCredit
        if (id == null) paidManuallyEdited = false
        _state.update {
            it.copy(
                selectedCustomerId = id,
                tier = PriceTier.RETAIL,
                onCredit = nextOnCredit,
                error = null,
            )
        }
        recompute()
    }

    fun setCustomerQuery(q: String) {
        _state.update { it.copy(customerQuery = q) }
        recompute()
    }

    suspend fun quickAddCustomer(name: String): QuickAddResult<Customer> {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return QuickAddResult.BlankName
        val folded = TextFold.fold(trimmed)
        val existing = customerMap.values.firstOrNull { TextFold.fold(it.name) == folded }
        if (existing != null) {
            _state.update {
                it.copy(
                    selectedCustomerId = existing.id,
                    tier = PriceTier.RETAIL,
                    customerQuery = "",
                    error = null,
                )
            }
            recompute()
            return QuickAddResult.Existing(existing)
        }
        val draft = Customer(id = "", name = trimmed, defaultTier = PriceTier.RETAIL)
        val newId = customers.upsert(draft)
        val saved = draft.copy(id = newId)
        customerMap = customerMap + (newId to saved)
        _state.update {
            it.copy(
                customers = customerMap.values.sortedBy { c -> c.name.lowercase() },
                selectedCustomerId = newId,
                tier = PriceTier.RETAIL,
                customerQuery = "",
                error = null,
            )
        }
        recompute()
        return QuickAddResult.Created(saved)
    }

    fun setOnCredit(on: Boolean) {
        if (on && _state.value.selectedCustomerId == null) return
        if (on) {
            paidManuallyEdited = true
            _state.update { it.copy(onCredit = true, paid = 0L, paidText = "0", error = null) }
        } else {
            paidManuallyEdited = false
            _state.update { it.copy(onCredit = false, error = null) }
        }
        recompute()
    }

    fun setTier(@Suppress("UNUSED_PARAMETER") t: PriceTier) {
        _state.update { it.copy(tier = PriceTier.RETAIL, error = null) }
        recompute()
    }

    fun setQuery(q: String) {
        _state.update { it.copy(query = q) }
        recompute()
    }

    fun setCategory(c: String?) {
        _state.update { it.copy(category = c) }
        recompute()
    }

    fun setStockFilter(f: StockFilter) {
        _state.update { it.copy(stockFilter = f) }
        recompute()
    }

    fun tap(productId: String) {
        val product = productMap[productId] ?: return
        if (product.units.isEmpty()) return
        val unit = DefaultUnit.pick(product, _state.value.tier)
        val idx = entries.indexOfFirst { it.productId == productId && it.unitId == unit.id }
        if (idx >= 0) {
            val current = entries[idx]
            entries[idx] = current.copy(qtyBase = current.qtyBase + unit.factor)
        } else {
            entries += DraftEntry(productId, unit.id, unit.factor)
        }
        _state.update { it.copy(error = null) }
        recompute()
    }

    fun step(index: Int, deltaUnits: Int) {
        stepLineQty(index, deltaUnits.toLong())
    }

    fun setLineUnit(index: Int, unitId: String) {
        val entry = entries.getOrNull(index) ?: return
        val unit = productMap[entry.productId]?.units?.find { it.id == unitId } ?: return
        entries[index] = entry.copy(unitId = unit.id, qtyBase = unit.factor, overrideUnitPrice = null)
        _state.update { it.copy(error = null) }
        recompute()
    }

    fun loadLines(draftLines: List<SaleDraftLine>, customerName: String = "") {
        draftLines.forEach { line ->
            val idx = entries.indexOfFirst { it.productId == line.productId && it.unitId == line.unitId }
            if (idx >= 0) {
                val existing = entries[idx]
                entries[idx] = existing.copy(
                    qtyBase = existing.qtyBase + line.qtyBase,
                    overrideUnitPrice = line.overrideUnitPrice ?: existing.overrideUnitPrice,
                )
            } else {
                entries += DraftEntry(
                    productId = line.productId,
                    unitId = line.unitId,
                    qtyBase = line.qtyBase,
                    overrideUnitPrice = line.overrideUnitPrice,
                )
            }
        }
        val foldedCust = TextFold.fold(customerName)
        if (foldedCust.isNotEmpty() && _state.value.selectedCustomerId == null) {
            val match = customerMap.values.firstOrNull { TextFold.fold(it.name) == foldedCust }
            if (match != null) {
                _state.update { it.copy(selectedCustomerId = match.id, tier = PriceTier.RETAIL) }
            }
        }
        _state.update { it.copy(error = null) }
        recompute()
    }

    fun addLine(productId: String, unitId: String, qtyText: String) {
        val product = productMap[productId] ?: return setError("Không tìm thấy hàng")
        val unit = product.units.find { it.id == unitId } ?: return setError("Không tìm thấy đơn vị")
        val qtyBase = Quantities.parse(qtyText, unit.factor) ?: return setError("Số lượng không hợp lệ")
        entries += DraftEntry(productId, unitId, qtyBase)
        _state.update { it.copy(error = null) }
        recompute()
    }

    fun setLineQty(index: Int, qtyText: String) {
        val entry = entries.getOrNull(index) ?: return
        val unit = productMap[entry.productId]?.units?.find { it.id == entry.unitId } ?: return
        val qtyBase = Quantities.parse(qtyText, unit.factor) ?: return setError("Số lượng không hợp lệ")
        entries[index] = entry.copy(qtyBase = qtyBase)
        _state.update { it.copy(error = null) }
        recompute()
    }

    fun stepLineQty(index: Int, deltaUnits: Long) {
        val entry = entries.getOrNull(index) ?: return
        val unit = productMap[entry.productId]?.units?.find { it.id == entry.unitId } ?: return
        val next = entry.qtyBase + deltaUnits * unit.factor
        if (next <= 0L) {
            entries.removeAt(index)
            if (entries.isEmpty()) pendingNumber = null
        } else {
            entries[index] = entry.copy(qtyBase = next)
        }
        _state.update { it.copy(error = null) }
        recompute()
    }

    fun overridePrice(index: Int, price: Long?) {
        val entry = entries.getOrNull(index) ?: return
        entries[index] = entry.copy(overrideUnitPrice = price)
        _state.update { it.copy(error = null) }
        recompute()
    }

    fun removeLine(index: Int) {
        if (index !in entries.indices) return
        entries.removeAt(index)
        if (entries.isEmpty()) pendingNumber = null
        _state.update { it.copy(error = null) }
        recompute()
    }

    fun setPaid(amountText: String) {
        paidManuallyEdited = true
        val cleaned = amountText.trim().replace(".", "").replace(",", "")
        val paid = if (cleaned.isEmpty()) 0L else cleaned.toLongOrNull() ?: return setError("Số tiền không hợp lệ")
        if (paid < 0L) return setError("Tiền thu không hợp lệ. Nhập số từ 0 trở lên.")
        _state.update { it.copy(paid = paid, paidText = amountText, error = null) }
        recompute()
    }

    suspend fun submitWithDetails(
        customerNameInput: String,
        isCredit: Boolean,
        prepaymentAmount: Long? = null,
    ): SubmitResult {
        val s = _state.value
        val total = s.total
        val trimmedName = customerNameInput.trim()
        val selectedCustomer = s.selectedCustomerId?.let { customerMap[it] }
        if (isCredit && selectedCustomer == null && trimmedName.isEmpty()) {
            val msg = "Chọn hoặc nhập tên khách để ghi nợ."
            setError(msg)
            return SubmitResult.Failed(msg)
        }
        val resolvedPaid = if (isCredit) (prepaymentAmount ?: 0L) else total
        val existingCustomer = selectedCustomer ?: if (trimmedName.isNotEmpty()) {
            val folded = TextFold.fold(trimmedName)
            customerMap.values.firstOrNull { TextFold.fold(it.name) == folded }
        } else null
        val newCustomerToUpsert = if (existingCustomer == null && trimmedName.isNotEmpty()) {
            Customer(id = "", name = trimmedName, defaultTier = PriceTier.RETAIL)
        } else null
        return commitSale(
            customer = existingCustomer,
            newCustomerToUpsert = newCustomerToUpsert,
            paid = resolvedPaid,
        )
    }

    suspend fun submit(): SubmitResult {
        val s = _state.value
        val customer = s.selectedCustomerId?.let { customerMap[it] }
        return commitSale(customer = customer, newCustomerToUpsert = null, paid = s.paid)
    }

    private suspend fun commitSale(
        customer: Customer?,
        newCustomerToUpsert: Customer?,
        paid: Long,
    ): SubmitResult {
        if (submitting) return SubmitResult.Failed("Đang lưu hóa đơn")
        submitting = true
        try {
            val s = _state.value
            val now = clock.instant()
            val snapshot = entries.toList()
            val number = if (pendingNumber != null && pendingLinesSnapshot == snapshot) {
                pendingNumber!!
            } else {
                InvoiceNumber.generate(
                    "HD",
                    now,
                    ZoneId.of("Asia/Ho_Chi_Minh"),
                    random,
                ).also {
                    pendingNumber = it
                    pendingLinesSnapshot = snapshot
                }
            }
            val draftLines = entries.map { SaleDraftLine(it.productId, it.unitId, it.qtyBase, it.overrideUnitPrice) }
            val probeCustomer = customer ?: newCustomerToUpsert?.copy(id = "PENDING_CUST")
            val probeDraft = SaleDraft(
                customerId = probeCustomer?.id,
                tier = s.tier,
                lines = draftLines,
                paid = paid,
            )
            val probeOut = SaleBuilder.build(probeDraft, productMap, probeCustomer, number, now)
            if (probeOut is SaleOutcome.Rejected) {
                val msg = SaleErrorText.of(probeOut.error, productMap)
                setError(msg)
                return SubmitResult.Failed(msg)
            }

            val finalOut: SaleOutcome.Ok = if (newCustomerToUpsert != null) {
                val newId = customers.upsert(newCustomerToUpsert)
                val savedCustomer = customers.getCustomer(newId) ?: newCustomerToUpsert.copy(id = newId)
                customerMap = customerMap + (newId to savedCustomer)
                val realDraft = probeDraft.copy(customerId = savedCustomer.id)
                when (val rebuilt = SaleBuilder.build(realDraft, productMap, savedCustomer, number, now)) {
                    is SaleOutcome.Ok -> rebuilt
                    is SaleOutcome.Rejected -> {
                        val msg = SaleErrorText.of(rebuilt.error, productMap)
                        setError(msg)
                        return SubmitResult.Failed(msg)
                    }
                }
            } else {
                probeOut as SaleOutcome.Ok
            }

            return when (val res = sales.commit(finalOut)) {
                CommitResult.Committed, CommitResult.Queued, CommitResult.AlreadyCommitted -> {
                    entries.clear()
                    paidManuallyEdited = false
                    pendingNumber = null
                    pendingLinesSnapshot = null
                    _state.update {
                        it.copy(
                            selectedCustomerId = null,
                            tier = PriceTier.RETAIL,
                            onCredit = false,
                            customerQuery = "",
                            error = null,
                        )
                    }
                    recompute()
                    viewModelScope.launch { eventPublisher?.publishSale(finalOut.invoice) }
                    SubmitResult.Saved(number)
                }
                is CommitResult.Failed -> {
                    val msg = res.cause.message ?: "Lưu hóa đơn thất bại"
                    setError(msg)
                    SubmitResult.Failed(msg)
                }
            }
        } finally {
            submitting = false
        }
    }

    private fun recompute() {
        val current = _state.value
        val uiLines = entries.mapNotNull { entry ->
            val p = productMap[entry.productId] ?: return@mapNotNull null
            val u = p.units.find { it.id == entry.unitId } ?: return@mapNotNull null
            val resolved = PriceResolver.price(p, u.id, current.tier)
            val listPrice = resolved ?: entry.overrideUnitPrice ?: 0L
            val unitPrice = entry.overrideUnitPrice ?: listPrice
            SaleUiLine(
                productId = p.id,
                productName = p.name,
                unitId = u.id,
                unitName = u.name,
                factor = u.factor,
                qtyBase = entry.qtyBase,
                listPrice = listPrice,
                unitPrice = unitPrice,
                isOverridden = entry.overrideUnitPrice != null,
                lineTotal = LineMath.lineTotal(unitPrice, entry.qtyBase, u.factor),
            )
        }
        val total = uiLines.sumOf { it.lineTotal }
        val paid = if (paidManuallyEdited) current.paid else total
        val paidText = if (paidManuallyEdited) current.paidText else total.toString()
        val preview = if (entries.isEmpty()) {
            null
        } else {
            SaleBuilder.build(
                draft = SaleDraft(
                    customerId = current.selectedCustomerId,
                    tier = current.tier,
                    lines = entries.map { SaleDraftLine(it.productId, it.unitId, it.qtyBase, it.overrideUnitPrice) },
                    paid = paid,
                ),
                products = productMap,
                customer = current.selectedCustomerId?.let { customerMap[it] },
                number = "PREVIEW",
                now = clock.instant(),
            )
        }

        if (cachedProductMap !== productMap) {
            cachedProductMap = productMap
            cachedAllProducts = productMap.values.toList()
            cachedCategories = CatalogFilter.categories(cachedAllProducts)
        }
        val categories = cachedCategories
        val filterKey = Triple(productMap, current.query, current.category)
        if (cachedFilterKey != filterKey) {
            cachedFilterKey = filterKey
            cachedFilteredProducts = CatalogFilter.apply(cachedAllProducts, current.query, current.category, StockFilter.IN_STOCK)
        }
        val filteredProducts = cachedFilteredProducts
        val catalogItems = filteredProducts.mapNotNull { product ->
            if (product.units.isEmpty()) return@mapNotNull null
            val defaultUnit = DefaultUnit.pick(product, PriceTier.RETAIL)
            val price = PriceResolver.price(product, defaultUnit.id, current.tier)
            val priceText = price?.let { "${VndFormat.format(it)}đ/${defaultUnit.name}" } ?: "Chưa có giá"
            val stockText = Quantities.format(product.stockBase, product.units)
            val firstIdx = uiLines.indexOfFirst { it.productId == product.id }
            val firstLine = if (firstIdx >= 0) uiLines[firstIdx] else null
            CatalogItemUi(
                product = product,
                priceText = priceText,
                stockText = stockText,
                outOfStock = product.stockBase <= 0L,
                units = product.units,
                cartUnitId = firstLine?.unitId,
                cartUnitName = firstLine?.unitName,
                cartCount = firstLine?.let { formatRawCount(it.qtyBase, it.factor) },
                cartLineIndex = if (firstIdx >= 0) firstIdx else null,
            )
        }

        val allCustomers = customerMap.values.sortedBy { TextFold.fold(it.name) }
        val customerMatches = PartyMatcher.search(current.customerQuery, allCustomers, { it.name }, limit = 5)
        val foldedCustQuery = TextFold.fold(current.customerQuery)
        val canQuickAdd = foldedCustQuery.isNotEmpty() &&
            allCustomers.none { TextFold.fold(it.name) == foldedCustQuery }
        val canCredit = current.selectedCustomerId != null

        _state.update {
            it.copy(
                catalog = catalogItems,
                categories = categories,
                lineCount = uiLines.size,
                customerMatches = customerMatches,
                canQuickAdd = canQuickAdd,
                canCredit = canCredit,
                lines = uiLines,
                total = total,
                paid = paid,
                paidText = paidText,
                debt = total - paid,
                preview = preview,
            )
        }
    }

    private fun formatRawCount(qtyBase: Long, factor: Long): String =
        if (factor > 0L && qtyBase % factor == 0L) {
            (qtyBase / factor).toString()
        } else {
            BigDecimal.valueOf(qtyBase)
                .divide(BigDecimal.valueOf(factor.coerceAtLeast(1L)))
                .stripTrailingZeros()
                .toPlainString()
                .replace('.', ',')
        }

    private fun setError(msg: String) {
        _state.update { it.copy(error = msg) }
    }
}
