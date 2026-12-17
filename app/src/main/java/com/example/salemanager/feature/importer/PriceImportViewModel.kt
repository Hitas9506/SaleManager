package com.example.salemanager.feature.importer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.salemanager.data.excel.XlsxReader
import com.example.salemanager.domain.import.ImportBlocker
import com.example.salemanager.domain.import.ImportCommitResult
import com.example.salemanager.domain.import.ImportPlan
import com.example.salemanager.domain.import.ImportRow
import com.example.salemanager.domain.import.ImportValidator
import com.example.salemanager.domain.import.MatchKey
import com.example.salemanager.domain.import.ParseResult
import com.example.salemanager.domain.import.PriceImportPlanner
import com.example.salemanager.domain.import.PriceListParser
import com.example.salemanager.domain.import.SkippedRow
import com.example.salemanager.domain.model.ColumnMapping
import com.example.salemanager.domain.model.Product
import com.example.salemanager.domain.model.Supplier
import com.example.salemanager.domain.repo.ImportRepository
import com.example.salemanager.domain.repo.ProductRepository
import com.example.salemanager.domain.repo.SupplierRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.InputStream
import javax.inject.Inject

data class PriceImportState(
    val suppliers: List<Supplier> = emptyList(),
    val products: List<Product> = emptyList(),
    val selectedSupplierId: String? = null,
    val rawRows: List<List<String>> = emptyList(),
    val mapping: ColumnMapping = ColumnMapping(1, 0, 1, 2, 3),
    val skipped: List<SkippedRow> = emptyList(),
    val plan: ImportPlan = ImportPlan(emptyList(), emptyList()),
    val approvedIds: Set<String> = emptySet(),
    val appliedCount: Int? = null,
    val blockers: List<ImportBlocker> = emptyList(),
    val error: String? = null,
    val applying: Boolean = false,
)

@HiltViewModel
class PriceImportViewModel @Inject constructor(
    private val products: ProductRepository,
    private val suppliers: SupplierRepository,
    private val imports: ImportRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(PriceImportState())
    val state: StateFlow<PriceImportState> = _state.asStateFlow()

    private var productList: List<Product> = emptyList()
    private var supplierList: List<Supplier> = emptyList()
    private var lastParsed: ParseResult = ParseResult(emptyList(), emptyList())
    private var widestRow: Int = 0

    init {
        viewModelScope.launch {
            products.observeAll().collect { list ->
                productList = list
                _state.update { it.copy(products = list.sortedBy { p -> p.name.lowercase() }) }
            }
        }
        viewModelScope.launch {
            suppliers.observeSuppliers().collect { list ->
                supplierList = list
                _state.update { it.copy(suppliers = list.sortedBy { s -> s.name.lowercase() }) }
            }
        }
    }

    fun load(supplierId: String, input: InputStream) {
        val raw = XlsxReader.read(input)
        widestRow = raw.maxOfOrNull { it.size } ?: 0
        val sup = supplierList.find { it.id == supplierId }
        val mapping = sup?.importMapping ?: _state.value.mapping
        _state.update {
            it.copy(
                selectedSupplierId = supplierId,
                rawRows = raw,
                mapping = mapping,
                appliedCount = null,
                blockers = emptyList(),
                error = null,
            )
        }
        replan()
    }

    fun setMapping(m: ColumnMapping) {
        _state.update { it.copy(mapping = m, blockers = emptyList(), error = null) }
        replan()
    }

    fun link(row: ImportRow, productId: String) {
        val product = productList.find { it.id == productId } ?: return
        val change = PriceImportPlanner.buildChange(product, row, MatchKey.NAME)
        _state.update { s ->
            val nextChanges = s.plan.changes + change
            val nextUnmatched = s.plan.unmatched.filterNot { it.rowNumber == row.rowNumber }
            s.copy(
                plan = ImportPlan(nextChanges, nextUnmatched),
                approvedIds = s.approvedIds + productId,
                blockers = emptyList(),
                error = null,
            )
        }
    }

    fun toggle(productId: String, apply: Boolean) {
        _state.update { s ->
            val next = if (apply) s.approvedIds + productId else s.approvedIds - productId
            s.copy(approvedIds = next, blockers = emptyList(), error = null)
        }
    }

    suspend fun apply(): ImportCommitResult {
        val s = _state.value
        if (s.applying) return ImportCommitResult.Failed(IllegalStateException("Đang áp dụng bảng giá"))
        val sid = s.selectedSupplierId
            ?: return ImportCommitResult.Failed(IllegalStateException("Chưa chọn nhà cung cấp"))
        val approved = s.plan.changes.filter { it.product.id in s.approvedIds }
        val currentMap = products.observeAll().first().associateBy { it.id }
        val blockers = ImportValidator.priceBlockers(lastParsed, approved, s.mapping, widestRow, currentMap)
        if (blockers.isNotEmpty()) {
            _state.update { it.copy(blockers = blockers, error = null) }
            return ImportCommitResult.Blocked(blockers)
        }
        _state.update { it.copy(applying = true, blockers = emptyList(), error = null) }
        return try {
            val result = imports.applyPriceImport(sid, s.mapping, approved)
            when (result) {
                is ImportCommitResult.Applied -> _state.update {
                    it.copy(appliedCount = result.count, applying = false)
                }
                is ImportCommitResult.Blocked -> _state.update {
                    it.copy(blockers = result.blockers, applying = false)
                }
                is ImportCommitResult.Failed -> _state.update {
                    it.copy(error = result.cause.message ?: "Lỗi áp dụng bảng giá", applying = false)
                }
            }
            result
        } catch (t: Throwable) {
            _state.update { it.copy(applying = false, error = t.message ?: "Lỗi áp dụng bảng giá") }
            ImportCommitResult.Failed(t)
        }
    }

    private fun replan() {
        val s = _state.value
        val sup = supplierList.find { it.id == s.selectedSupplierId } ?: return
        val parsed = PriceListParser.parse(s.rawRows, s.mapping)
        lastParsed = parsed
        val plan = PriceImportPlanner.plan(parsed.rows, sup, productList)
        _state.update {
            it.copy(
                skipped = parsed.skipped,
                plan = plan,
                approvedIds = emptySet(),
            )
        }
    }
}
