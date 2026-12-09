package com.example.hitasshop.feature.purchase

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.hitasshop.domain.InvoiceNumber
import com.example.hitasshop.domain.LineMath
import com.example.hitasshop.domain.PurchaseBuilder
import com.example.hitasshop.domain.PurchaseDraft
import com.example.hitasshop.domain.PurchaseDraftLine
import com.example.hitasshop.domain.PurchaseError
import com.example.hitasshop.domain.PurchaseOutcome
import com.example.hitasshop.domain.Quantities
import com.example.hitasshop.domain.model.Product
import com.example.hitasshop.domain.model.Supplier
import com.example.hitasshop.domain.repo.CommitResult
import com.example.hitasshop.domain.repo.ProductRepository
import com.example.hitasshop.domain.repo.PurchaseRepository
import com.example.hitasshop.domain.repo.SupplierRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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
                _state.update { it.copy(products = list.sortedBy { p -> p.name.lowercase() }) }
            }
        }
        viewModelScope.launch {
            suppliers.observeSuppliers().collect { list ->
                supplierMap = list.associateBy { it.id }
                _state.update { it.copy(suppliers = list.sortedBy { s -> s.name.lowercase() }) }
            }
        }
    }

    fun selectSupplier(id: String) {
        _state.update { it.copy(selectedSupplierId = id, error = null) }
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
                            it.copy(lines = emptyList(), total = 0L, paid = 0L, paidText = "", debt = 0L, error = null)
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
        return s.copy(total = total, paid = paid, paidText = paidText, debt = total - paid)
    }

    private fun setError(msg: String) {
        _state.update { it.copy(error = msg) }
    }
}
