package com.example.salemanager.feature.importer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.salemanager.domain.import.ProductCsvService
import com.example.salemanager.domain.model.Product
import com.example.salemanager.domain.repo.ProductRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

data class CsvImportReport(
    val createdCount: Int,
    val updatedCount: Int,
    val skippedCount: Int,
)

data class CsvImportUiState(
    val preview: ProductCsvService.CsvPreview? = null,
    val importing: Boolean = false,
    val report: CsvImportReport? = null,
    val error: String? = null,
)

@HiltViewModel
class CsvImportViewModel @Inject constructor(
    private val products: ProductRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(CsvImportUiState())
    val state: StateFlow<CsvImportUiState> = _state.asStateFlow()

    val catalog: StateFlow<List<Product>> = products.observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun parseCsv(content: String) {
        val currentCatalog = catalog.value
        val preview = ProductCsvService.parsePreview(content, currentCatalog)
        _state.update {
            it.copy(
                preview = preview,
                report = null,
                error = preview.globalError.ifBlank { null },
            )
        }
    }

    fun clearPreview() {
        _state.update { CsvImportUiState() }
    }

    fun buildTemplateCsv(): String = ProductCsvService.templateCsv()

    suspend fun buildExportCsv(): String {
        val latest = products.observeAll().first()
        return ProductCsvService.exportCsv(latest)
    }

    suspend fun importValidRows(): CsvImportReport? {
        val current = _state.value
        val preview = current.preview ?: return null
        if (current.importing || !preview.canImport) return null

        _state.update { it.copy(importing = true, error = null) }
        return try {
            var created = 0
            var updated = 0
            var skipped = 0
            preview.rows.forEach { row ->
                val value = row.value
                if (!row.isValid || value == null) {
                    skipped++
                    return@forEach
                }
                val matched = value.matchedProduct
                if (matched == null) {
                    val draft = ProductCsvService.buildNewProduct(value)
                    products.upsert(draft)
                    created++
                } else {
                    val next = ProductCsvService.buildUpdatedProduct(matched, value)
                    products.updateDetails(next)
                    updated++
                }
            }
            val report = CsvImportReport(
                createdCount = created,
                updatedCount = updated,
                skippedCount = skipped,
            )
            _state.update { it.copy(importing = false, preview = null, report = report) }
            report
        } catch (t: Throwable) {
            _state.update {
                it.copy(
                    importing = false,
                    error = "Không nhập được file CSV. Vui lòng kiểm tra kết nối và thử lại.",
                )
            }
            null
        }
    }
}
