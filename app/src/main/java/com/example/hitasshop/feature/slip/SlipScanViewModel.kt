package com.example.hitasshop.feature.slip

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.hitasshop.domain.Quantities
import com.example.hitasshop.domain.SaleDraftLine
import com.example.hitasshop.domain.catalog.DefaultUnit
import com.example.hitasshop.domain.model.PriceTier
import com.example.hitasshop.domain.model.Product
import com.example.hitasshop.domain.model.UnitDef
import com.example.hitasshop.domain.repo.ProductRepository
import com.example.hitasshop.domain.slip.LineIssue
import com.example.hitasshop.domain.slip.LineStatus
import com.example.hitasshop.domain.slip.QualityIssue
import com.example.hitasshop.domain.slip.ReviewLine
import com.example.hitasshop.domain.slip.ScanOutcome
import com.example.hitasshop.domain.slip.SlipScanner
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface SlipScanUiState {
    data object Idle : SlipScanUiState
    data class Scanning(val previewBytes: ByteArray? = null) : SlipScanUiState
    data class Review(
        val lines: List<ReviewLine>,
        val customerName: String = "",
        val previewBytes: ByteArray? = null,
    ) : SlipScanUiState {
        val validCount: Int
            get() = lines.count { it.product != null && it.unit != null && (it.qtyBase ?: 0L) > 0L }
    }
    data class Error(
        val message: String,
        val previewBytes: ByteArray? = null,
    ) : SlipScanUiState
}

@HiltViewModel
class SlipScanViewModel @Inject constructor(
    private val scanner: SlipScanner,
    products: ProductRepository,
    private val pending: PendingSaleLines,
) : ViewModel() {

    private val _state = MutableStateFlow<SlipScanUiState>(SlipScanUiState.Idle)
    val state: StateFlow<SlipScanUiState> = _state.asStateFlow()

    val catalog: StateFlow<List<Product>> = products.observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun scan(jpeg: ByteArray, tier: PriceTier = PriceTier.RETAIL) {
        if (jpeg.isEmpty()) {
            _state.value = SlipScanUiState.Error("Không đọc được dữ liệu ảnh. Vui lòng chụp lại.")
            return
        }
        _state.value = SlipScanUiState.Scanning(previewBytes = jpeg)
        viewModelScope.launch {
            when (val outcome = scanner.scan(jpeg, tier)) {
                is ScanOutcome.Ready -> {
                    _state.value = SlipScanUiState.Review(
                        lines = outcome.lines,
                        customerName = outcome.customerName,
                        previewBytes = jpeg,
                    )
                }
                is ScanOutcome.BadImage -> {
                    val reason = when (outcome.issue) {
                        QualityIssue.TOO_SMALL -> "Ảnh quá nhỏ hoặc độ phân giải thấp. Hãy đưa máy lại gần phiếu hơn."
                        QualityIssue.TOO_DARK -> "Ảnh quá tối. Hãy chụp ở nơi đủ sáng hoặc bật đèn."
                        QualityIssue.TOO_BLURRY -> "Ảnh bị mờ/rung tay. Giữ chắc máy và chụp lại."
                    }
                    _state.value = SlipScanUiState.Error(reason, previewBytes = jpeg)
                }
                ScanOutcome.NotASlip -> {
                    _state.value = SlipScanUiState.Error(
                        "Không nhận diện được phiếu hàng trong ảnh này.",
                        previewBytes = jpeg,
                    )
                }
                ScanOutcome.QuotaExceeded -> {
                    _state.value = SlipScanUiState.Error(
                        "Đã hết lượt quét AI trong ngày. Bạn có thể chọn hàng trực tiếp ở tab Bán.",
                        previewBytes = jpeg,
                    )
                }
                is ScanOutcome.Failed -> {
                    _state.value = SlipScanUiState.Error(readableReason(outcome.reason), previewBytes = jpeg)
                }
            }
        }
    }

    fun selectProduct(index: Int, product: Product, tier: PriceTier = PriceTier.RETAIL) {
        val current = _state.value as? SlipScanUiState.Review ?: return
        val line = current.lines.getOrNull(index) ?: return
        val pickedUnit = line.unit?.takeIf { u -> product.units.any { it.id == u.id } }
            ?: if (product.units.isNotEmpty()) DefaultUnit.pick(product, tier) else null
        val reparsedQty = pickedUnit?.let { Quantities.parse(line.qtyText, it.factor) } ?: line.qtyBase
        val nextIssues = buildSet {
            if (pickedUnit == null) add(LineIssue.UNIT_UNKNOWN)
            if (reparsedQty == null || reparsedQty <= 0L) add(LineIssue.QTY_UNREADABLE)
        }
        updateLine(index) {
            it.copy(
                product = product,
                unit = pickedUnit,
                qtyBase = reparsedQty,
                issues = nextIssues,
                status = if (nextIssues.isEmpty()) LineStatus.CONFIDENT else LineStatus.NEEDS_REVIEW,
            )
        }
    }

    fun selectUnit(index: Int, unit: UnitDef) {
        val current = _state.value as? SlipScanUiState.Review ?: return
        val line = current.lines.getOrNull(index) ?: return
        val reparsedQty = Quantities.parse(line.qtyText, unit.factor) ?: unit.factor
        val remaining = line.issues - LineIssue.UNIT_ASSUMED - LineIssue.UNIT_UNKNOWN - LineIssue.QTY_UNREADABLE
        updateLine(index) {
            it.copy(
                unit = unit,
                qtyBase = reparsedQty,
                issues = remaining,
                status = if (remaining.isEmpty()) LineStatus.CONFIDENT else LineStatus.NEEDS_REVIEW,
            )
        }
    }

    fun setQtyText(index: Int, qtyText: String) {
        val current = _state.value as? SlipScanUiState.Review ?: return
        val line = current.lines.getOrNull(index) ?: return
        val unit = line.unit
        val parsed = unit?.let { Quantities.parse(qtyText, it.factor) }?.takeIf { it > 0L }
        val nextIssues = if (parsed != null) {
            line.issues - LineIssue.QTY_UNREADABLE
        } else {
            line.issues + LineIssue.QTY_UNREADABLE
        }
        updateLine(index) {
            it.copy(
                qtyText = qtyText,
                qtyBase = parsed,
                issues = nextIssues,
                status = if (it.product != null && it.unit != null && nextIssues.isEmpty()) {
                    LineStatus.CONFIDENT
                } else if (it.product == null) {
                    LineStatus.UNMATCHED
                } else {
                    LineStatus.NEEDS_REVIEW
                },
            )
        }
    }

    fun removeLine(index: Int) {
        val current = _state.value as? SlipScanUiState.Review ?: return
        if (index !in current.lines.indices) return
        _state.value = current.copy(lines = current.lines.filterIndexed { i, _ -> i != index })
    }

    fun reset() {
        _state.value = SlipScanUiState.Idle
    }

    fun confirmToCart(): Boolean {
        val current = _state.value as? SlipScanUiState.Review ?: return false
        val draftLines = current.lines.mapNotNull { line ->
            val p = line.product ?: return@mapNotNull null
            val u = line.unit ?: return@mapNotNull null
            val q = line.qtyBase?.takeIf { it > 0L } ?: return@mapNotNull null
            SaleDraftLine(productId = p.id, unitId = u.id, qtyBase = q)
        }
        if (draftLines.isEmpty()) return false
        pending.offer(PendingSaleLines.Payload(lines = draftLines, customerName = current.customerName))
        return true
    }

    private fun updateLine(index: Int, transform: (ReviewLine) -> ReviewLine) {
        val current = _state.value as? SlipScanUiState.Review ?: return
        if (index !in current.lines.indices) return
        val updated = current.lines.toMutableList().apply {
            this[index] = transform(this[index])
        }
        _state.value = current.copy(lines = updated)
    }

    companion object {
        const val GENERIC_READ_ERROR = "Không đọc được phiếu. Hãy chụp lại rõ hơn."
        private val VIETNAMESE_LETTERS = Regex("[àáạảãâầấậẩẫăằắặẳẵèéẹẻẽêềếệểễìíịỉĩòóọỏõôồốộổỗơờớợởỡùúụủũưừứựửữỳýỵỷỹđ]", RegexOption.IGNORE_CASE)

        /** Lỗi kỹ thuật bằng tiếng Anh (JSON, exception) không được hiện cho người bán hàng. */
        fun readableReason(reason: String): String =
            if (VIETNAMESE_LETTERS.containsMatchIn(reason)) reason else GENERIC_READ_ERROR
    }
}
