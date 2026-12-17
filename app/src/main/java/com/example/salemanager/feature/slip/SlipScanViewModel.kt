package com.example.salemanager.feature.slip

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.salemanager.domain.DiscountMath
import com.example.salemanager.domain.PriceResolver
import com.example.salemanager.domain.PurchaseDraftLine
import com.example.salemanager.domain.Quantities
import com.example.salemanager.domain.SaleDraftLine
import com.example.salemanager.domain.TextFold
import com.example.salemanager.domain.assistant.ProductMatcher
import com.example.salemanager.domain.catalog.DefaultCategories
import com.example.salemanager.domain.catalog.DefaultUnit
import com.example.salemanager.domain.model.Cost
import com.example.salemanager.domain.model.PriceKind
import com.example.salemanager.domain.model.PriceRule
import com.example.salemanager.domain.model.PriceTier
import com.example.salemanager.domain.model.Product
import com.example.salemanager.domain.model.UnitDef
import com.example.salemanager.domain.repo.ProductRepository
import com.example.salemanager.domain.slip.LineIssue
import com.example.salemanager.domain.slip.LineStatus
import com.example.salemanager.domain.slip.QualityIssue
import com.example.salemanager.domain.slip.ReviewLine
import com.example.salemanager.domain.slip.ScanOutcome
import com.example.salemanager.domain.slip.SlipMatcher
import com.example.salemanager.domain.slip.SlipMode
import com.example.salemanager.domain.slip.SlipScanner
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

sealed interface SlipScanUiState {
    data object Idle : SlipScanUiState
    data class Scanning(
        val previewBytes: ByteArray? = null,
        val mode: SlipMode = SlipMode.SALE,
    ) : SlipScanUiState
    data class Review(
        val lines: List<ReviewLine>,
        val customerName: String = "",
        val supplierName: String = "",
        val mode: SlipMode = SlipMode.SALE,
        val previewBytes: ByteArray? = null,
    ) : SlipScanUiState {
        val validCount: Int
            get() = lines.count { line ->
                if (mode == SlipMode.PURCHASE) {
                    val costOk = (line.unitCost ?: 0L) > 0L
                    if (line.product != null) {
                        line.unit != null && (line.qtyBase ?: 0L) > 0L && costOk
                    } else {
                        val qtyOk = (Quantities.parse(line.qtyText, 1L) ?: 0L) > 0L
                        line.rawName.isNotBlank() && qtyOk && costOk
                    }
                } else {
                    line.product != null && line.unit != null && (line.qtyBase ?: 0L) > 0L
                }
            }
    }
    data class Error(
        val message: String,
        val previewBytes: ByteArray? = null,
    ) : SlipScanUiState
}

@HiltViewModel
class SlipScanViewModel @Inject constructor(
    private val scanner: SlipScanner,
    private val productRepo: ProductRepository,
    private val pending: PendingSaleLines,
    private val pendingPurchase: PendingPurchaseLines = PendingPurchaseLines(),
) : ViewModel() {

    private var confirmingPurchase = false

    private val _mode = MutableStateFlow(SlipMode.SALE)
    val mode: StateFlow<SlipMode> = _mode.asStateFlow()

    private val _state = MutableStateFlow<SlipScanUiState>(SlipScanUiState.Idle)
    val state: StateFlow<SlipScanUiState> = _state.asStateFlow()

    val catalog: StateFlow<List<Product>> = productRepo.observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun setMode(newMode: SlipMode) {
        if (_mode.value == newMode) return
        _mode.value = newMode
        val cur = _state.value
        if (cur is SlipScanUiState.Review && cur.mode != newMode) {
            _state.value = SlipScanUiState.Idle
        } else if (cur is SlipScanUiState.Error) {
            _state.value = SlipScanUiState.Idle
        }
    }

    fun scan(jpeg: ByteArray, tier: PriceTier = PriceTier.RETAIL) {
        val currentMode = _mode.value
        if (jpeg.isEmpty()) {
            _state.value = SlipScanUiState.Error("Không đọc được dữ liệu ảnh. Vui lòng chụp lại.")
            return
        }
        _state.value = SlipScanUiState.Scanning(previewBytes = jpeg, mode = currentMode)
        viewModelScope.launch {
            when (val outcome = scanner.scan(jpeg, tier, currentMode)) {
                is ScanOutcome.Ready -> {
                    _state.value = SlipScanUiState.Review(
                        lines = outcome.lines,
                        customerName = outcome.customerName,
                        supplierName = outcome.supplierName,
                        mode = outcome.mode,
                        previewBytes = jpeg,
                    )
                }
                is ScanOutcome.BadImage -> {
                    val reason = when (outcome.issue) {
                        QualityIssue.TOO_SMALL -> "Ảnh quá nhỏ hoặc độ phân giải thấp. Hãy đưa máy lại gần chứng từ hơn."
                        QualityIssue.TOO_DARK -> "Ảnh quá tối. Hãy chụp ở nơi đủ sáng hoặc bật đèn."
                        QualityIssue.TOO_BLURRY -> "Ảnh bị mờ/rung tay. Giữ chắc máy và chụp lại."
                    }
                    _state.value = SlipScanUiState.Error(reason, previewBytes = jpeg)
                }
                ScanOutcome.NotASlip -> {
                    val msg = if (currentMode == SlipMode.PURCHASE) {
                        "Không nhận diện được hóa đơn nhập hàng trong ảnh này."
                    } else {
                        "Không nhận diện được phiếu bán hàng trong ảnh này."
                    }
                    _state.value = SlipScanUiState.Error(msg, previewBytes = jpeg)
                }
                ScanOutcome.QuotaExceeded -> {
                    _state.value = SlipScanUiState.Error(
                        "Đã hết lượt quét AI trong ngày. Bạn có thể chọn hàng trực tiếp.",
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
            ?: if (current.mode == SlipMode.PURCHASE) {
                product.units.firstOrNull { it.id == product.purchaseUnitId } ?: product.units.firstOrNull()
            } else {
                if (product.units.isNotEmpty()) DefaultUnit.pick(product, tier) else null
            }
        val reparsedQty = pickedUnit?.let { Quantities.parse(line.qtyText, it.factor) } ?: line.qtyBase
        val hasScannedGross = line.grossUnitCost?.let { it > 0L } == true
        val hasScannedNet = line.unitCost?.let { it > 0L } == true
        val fallbackCost = if (current.mode == SlipMode.PURCHASE && !hasScannedGross && !hasScannedNet && pickedUnit != null) {
            PriceResolver.costPerUnit(product, pickedUnit.id)?.takeIf { it > 0L }
        } else {
            null
        }
        val nextGross = if (hasScannedGross || hasScannedNet) line.grossUnitCost else fallbackCost
        val nextPct = if (hasScannedGross || hasScannedNet) line.discountPercent else 0.0
        val nextNet = if (hasScannedGross || hasScannedNet) line.unitCost else fallbackCost
        val nextDiscountText = if (hasScannedGross || hasScannedNet) line.discountText else ""
        val nextIssues = buildSet {
            if (pickedUnit == null) add(LineIssue.UNIT_UNKNOWN)
            if (reparsedQty == null || reparsedQty <= 0L) add(LineIssue.QTY_UNREADABLE)
            if (current.mode == SlipMode.PURCHASE && (nextNet == null || nextNet <= 0L)) {
                add(LineIssue.COST_MISSING)
            }
        }
        if (line.rawName.isNotBlank()) {
            learnAliasIfNeeded(product, line.rawName)
        }
        updateLine(index) {
            it.copy(
                product = product,
                unit = pickedUnit,
                qtyBase = reparsedQty,
                unitCost = nextNet,
                unitCostText = nextGross?.toString().orEmpty(),
                grossUnitCost = nextGross,
                discountPercent = nextPct,
                discountText = nextDiscountText,
                issues = nextIssues,
                status = if (nextIssues.isEmpty()) LineStatus.CONFIDENT else LineStatus.NEEDS_REVIEW,
            )
        }
    }

    private fun learnAliasIfNeeded(product: Product, rawName: String) {
        val trimmed = rawName.trim()
        val foldedRaw = TextFold.fold(trimmed)
        if (foldedRaw.isEmpty()) return
        if (TextFold.fold(product.name) == foldedRaw) return
        if (product.aliases.any { TextFold.fold(it) == foldedRaw }) return
        viewModelScope.launch {
            runCatching { productRepo.addAlias(product.id, trimmed) }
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
        val factor = unit?.factor ?: if (current.mode == SlipMode.PURCHASE && line.product == null) 1L else null
        val parsed = factor?.let { Quantities.parse(qtyText, it) }?.takeIf { it > 0L }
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
                status = computeStatus(it.product, it.unit, nextIssues),
            )
        }
    }

    fun setUnitCostText(index: Int, text: String) {
        val current = _state.value as? SlipScanUiState.Review ?: return
        val line = current.lines.getOrNull(index) ?: return
        val digits = text.filter(Char::isDigit)
        val gross = digits.toLongOrNull()?.takeIf { it > 0L }
        val net = gross?.let { DiscountMath.applyDiscount(it, line.discountPercent) }?.takeIf { it > 0L }
        val nextIssues = if (net != null) {
            line.issues - LineIssue.COST_MISSING
        } else {
            line.issues + LineIssue.COST_MISSING
        }
        updateLine(index) {
            it.copy(
                grossUnitCost = gross,
                unitCost = net,
                unitCostText = digits,
                issues = nextIssues,
                status = computeStatus(it.product, it.unit, nextIssues),
            )
        }
    }

    fun setDiscountText(index: Int, text: String) {
        val current = _state.value as? SlipScanUiState.Review ?: return
        val line = current.lines.getOrNull(index) ?: return
        val sanitized = DiscountMath.sanitizePercentInput(text)
        val pct = DiscountMath.parsePercent(sanitized) ?: 0.0
        val gross = line.grossUnitCost ?: line.unitCost
        val net = gross?.let { DiscountMath.applyDiscount(it, pct) }?.takeIf { it > 0L }
        val nextIssues = if (net != null) {
            line.issues - LineIssue.COST_MISSING
        } else {
            line.issues + LineIssue.COST_MISSING
        }
        updateLine(index) {
            it.copy(
                discountPercent = pct,
                discountText = sanitized,
                grossUnitCost = gross,
                unitCost = net,
                issues = nextIssues,
                status = computeStatus(it.product, it.unit, nextIssues),
            )
        }
    }

    suspend fun quickCreateProduct(
        index: Int,
        name: String,
        unitName: String,
        costPerUnit: Long,
        sellPrice: Long,
        category: String = DefaultCategories.DEFAULT,
    ): Product? {
        val trimmedName = name.trim()
        val trimmedUnit = unitName.trim().ifEmpty { "cái" }
        if (trimmedName.isEmpty() || costPerUnit <= 0L || sellPrice <= 0L) return null
        val unitId = UUID.randomUUID().toString()
        val unitDef = UnitDef(id = unitId, name = trimmedUnit, factor = 1L)
        val draft = Product(
            id = "",
            name = trimmedName,
            category = category.trim().ifEmpty { DefaultCategories.DEFAULT },
            units = listOf(unitDef),
            purchaseUnitId = unitId,
            stockBase = 0L,
            stockValue = 0L,
            currentCost = Cost(unitId, costPerUnit),
            prices = listOf(PriceRule(unitId, PriceTier.RETAIL, PriceKind.FIXED, sellPrice)),
        )
        val newId = productRepo.upsert(draft)
        val saved = productRepo.get(newId) ?: draft.copy(id = newId)
        val current = _state.value as? SlipScanUiState.Review
        if (current != null && index in current.lines.indices) {
            val line = current.lines[index]
            val parsedQty = Quantities.parse(line.qtyText, 1L)?.takeIf { it > 0L } ?: 1L
            val nextIssues = if (parsedQty > 0L) emptySet() else setOf(LineIssue.QTY_UNREADABLE)
            updateLine(index) {
                it.copy(
                    product = saved,
                    unit = unitDef,
                    qtyBase = parsedQty,
                    unitCost = costPerUnit,
                    unitCostText = costPerUnit.toString(),
                    grossUnitCost = costPerUnit,
                    discountPercent = 0.0,
                    discountText = "",
                    issues = nextIssues,
                    status = if (nextIssues.isEmpty()) LineStatus.CONFIDENT else LineStatus.NEEDS_REVIEW,
                )
            }
        }
        return saved
    }

    fun removeLine(index: Int) {
        val current = _state.value as? SlipScanUiState.Review ?: return
        if (index !in current.lines.indices) return
        _state.value = current.copy(lines = current.lines.filterIndexed { i, _ -> i != index })
    }

    fun insertLine(index: Int, line: ReviewLine) {
        val current = _state.value as? SlipScanUiState.Review ?: return
        val target = index.coerceIn(0, current.lines.size)
        val updated = current.lines.toMutableList().apply { add(target, line) }
        _state.value = current.copy(lines = updated)
    }

    fun reset() {
        _state.value = SlipScanUiState.Idle
    }

    fun confirmToCart(): Boolean {
        val current = _state.value as? SlipScanUiState.Review ?: return false
        if (current.mode != SlipMode.SALE) return false
        val draftLines = current.lines.mapNotNull { line ->
            val p = line.product ?: return@mapNotNull null
            val u = line.unit ?: return@mapNotNull null
            val q = line.qtyBase?.takeIf { it > 0L } ?: return@mapNotNull null
            if (line.rawName.isNotBlank()) {
                learnAliasIfNeeded(p, line.rawName)
            }
            SaleDraftLine(productId = p.id, unitId = u.id, qtyBase = q)
        }
        if (draftLines.isEmpty()) return false
        pending.offer(PendingSaleLines.Payload(lines = draftLines, customerName = current.customerName))
        return true
    }

    suspend fun confirmToPurchase(): Boolean {
        val current = _state.value as? SlipScanUiState.Review ?: return false
        if (current.mode != SlipMode.PURCHASE || confirmingPurchase) return false
        confirmingPurchase = true
        try {
            val latestCatalog = productRepo.observeAll().first().toMutableList()
            val draftLines = mutableListOf<PurchaseDraftLine>()

            for (line in current.lines) {
                val unitCost = line.unitCost?.takeIf { it > 0L } ?: continue
                val grossCost = line.grossUnitCost ?: unitCost
                val discountPct = line.discountPercent
                val existingProduct = line.product
                if (existingProduct != null) {
                    val u = line.unit ?: continue
                    val q = line.qtyBase?.takeIf { it > 0L } ?: continue
                    if (line.rawName.isNotBlank()) {
                        learnAliasIfNeeded(existingProduct, line.rawName)
                    }
                    draftLines += PurchaseDraftLine(
                        productId = existingProduct.id,
                        unitId = u.id,
                        qtyBase = q,
                        unitCost = unitCost,
                        grossUnitCost = grossCost,
                        discountPercent = discountPct,
                    )
                    continue
                }

                val rawName = line.rawName.trim()
                if (rawName.isEmpty()) continue
                val foldedRaw = TextFold.fold(rawName)
                val exactMatch = latestCatalog.firstOrNull { p ->
                    TextFold.fold(p.name) == foldedRaw || p.aliases.any { TextFold.fold(it) == foldedRaw }
                }
                val aliasMatch = exactMatch ?: ProductMatcher.rank(rawName, latestCatalog, limit = 1)
                    .firstOrNull { it.score >= SlipMatcher.CONFIDENT_SCORE }
                    ?.product

                if (aliasMatch != null) {
                    val unit = SlipMatcher.resolve(aliasMatch, line.unitText, line.qtyText, PriceTier.RETAIL).unit
                        ?: aliasMatch.units.firstOrNull { it.id == aliasMatch.purchaseUnitId }
                        ?: aliasMatch.units.firstOrNull()
                        ?: continue
                    val qtyBase = Quantities.parse(line.qtyText, unit.factor)?.takeIf { it > 0L } ?: continue
                    learnAliasIfNeeded(aliasMatch, rawName)
                    draftLines += PurchaseDraftLine(
                        productId = aliasMatch.id,
                        unitId = unit.id,
                        qtyBase = qtyBase,
                        unitCost = unitCost,
                        grossUnitCost = grossCost,
                        discountPercent = discountPct,
                    )
                } else {
                    val qtyBase = Quantities.parse(line.qtyText, 1L)?.takeIf { it > 0L } ?: continue
                    val unitName = line.unitText.trim().ifEmpty { "cái" }
                    val unitId = UUID.randomUUID().toString()
                    val unitDef = UnitDef(id = unitId, name = unitName, factor = 1L)
                    val newProduct = Product(
                        id = "",
                        name = rawName,
                        category = DefaultCategories.DEFAULT,
                        units = listOf(unitDef),
                        purchaseUnitId = unitId,
                        stockBase = 0L,
                        stockValue = 0L,
                        currentCost = Cost(unitId, unitCost),
                        prices = listOf(PriceRule(unitId, PriceTier.RETAIL, PriceKind.FIXED, suggestSellPrice(unitCost))),
                    )
                    val newId = productRepo.upsert(newProduct)
                    val saved = productRepo.get(newId) ?: newProduct.copy(id = newId)
                    latestCatalog += saved
                    draftLines += PurchaseDraftLine(
                        productId = saved.id,
                        unitId = unitId,
                        qtyBase = qtyBase,
                        unitCost = unitCost,
                        grossUnitCost = grossCost,
                        discountPercent = discountPct,
                    )
                }
            }

            if (draftLines.isEmpty()) return false
            pendingPurchase.offer(
                PendingPurchaseLines.Payload(
                    lines = draftLines,
                    supplierName = current.supplierName,
                ),
            )
            return true
        } finally {
            confirmingPurchase = false
        }
    }

    private fun suggestSellPrice(cost: Long): Long {
        val raw = (cost * 125L + 50L) / 100L
        val step = if (raw >= 5_000L) 500L else 100L
        val rounded = ((raw + step - 1L) / step) * step
        return maxOf(cost, rounded)
    }

    private fun computeStatus(product: Product?, unit: UnitDef?, issues: Set<LineIssue>): LineStatus = when {
        product == null -> LineStatus.UNMATCHED
        unit != null && issues.isEmpty() -> LineStatus.CONFIDENT
        else -> LineStatus.NEEDS_REVIEW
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
