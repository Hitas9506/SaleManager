package com.example.salemanager.feature.importer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.salemanager.data.excel.XlsxReader
import com.example.salemanager.domain.import.ImportBlocker
import com.example.salemanager.domain.import.ImportCommitResult
import com.example.salemanager.domain.import.ImportValidator
import com.example.salemanager.domain.import.StockColumns
import com.example.salemanager.domain.import.StockImportPlanner
import com.example.salemanager.domain.import.StockPlan
import com.example.salemanager.domain.model.Product
import com.example.salemanager.domain.repo.ImportRepository
import com.example.salemanager.domain.repo.ProductRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.InputStream
import java.util.UUID
import javax.inject.Inject

data class StockImportState(
    val columns: StockColumns = StockColumns(1, 0, 1, 2, 3),
    val plan: StockPlan = StockPlan(emptyList(), emptyList(), emptyList()),
    val applied: Boolean = false,
    val blockers: List<ImportBlocker> = emptyList(),
    val error: String? = null,
    val applying: Boolean = false,
)

@HiltViewModel
class StockImportViewModel @Inject constructor(
    private val products: ProductRepository,
    private val imports: ImportRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(StockImportState())
    val state: StateFlow<StockImportState> = _state.asStateFlow()

    private var productList: List<Product> = emptyList()
    private var rawRows: List<List<String>> = emptyList()
    private var widestRow: Int = 0
    private var currentImportId: String = ""

    init {
        viewModelScope.launch {
            products.observeAll().collect { productList = it }
        }
    }

    fun load(input: InputStream) {
        rawRows = XlsxReader.read(input)
        widestRow = rawRows.maxOfOrNull { it.size } ?: 0
        currentImportId = UUID.randomUUID().toString()
        val plan = StockImportPlanner.plan(rawRows, _state.value.columns, productList)
        _state.update {
            it.copy(plan = plan, applied = false, blockers = emptyList(), error = null)
        }
    }

    suspend fun apply(): ImportCommitResult {
        val s = _state.value
        if (s.applying) return ImportCommitResult.Failed(IllegalStateException("Đang nạp tồn kho"))
        val currentMap = products.observeAll().first().associateBy { it.id }
        val blockers = ImportValidator.stockBlockers(s.plan, s.columns, widestRow, currentMap)
        if (blockers.isNotEmpty()) {
            _state.update { it.copy(blockers = blockers, error = null) }
            return ImportCommitResult.Blocked(blockers)
        }
        val importId = currentImportId.ifBlank {
            UUID.randomUUID().toString().also { currentImportId = it }
        }
        _state.update { it.copy(applying = true, blockers = emptyList(), error = null) }
        return try {
            val result = imports.applyStockImport(importId, s.plan)
            when (result) {
                is ImportCommitResult.Applied -> _state.update { it.copy(applied = true, applying = false) }
                is ImportCommitResult.Blocked -> _state.update { it.copy(blockers = result.blockers, applying = false) }
                is ImportCommitResult.Failed -> _state.update {
                    it.copy(error = result.cause.message ?: "Lỗi nạp tồn kho", applying = false)
                }
            }
            result
        } catch (t: Throwable) {
            _state.update { it.copy(applying = false, error = t.message ?: "Lỗi nạp tồn kho") }
            ImportCommitResult.Failed(t)
        }
    }
}
