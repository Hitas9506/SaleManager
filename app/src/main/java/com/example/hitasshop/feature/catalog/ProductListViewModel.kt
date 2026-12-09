package com.example.hitasshop.feature.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.hitasshop.domain.Quantities
import com.example.hitasshop.domain.catalog.CatalogFilter
import com.example.hitasshop.domain.catalog.StockFilter
import com.example.hitasshop.domain.model.Product
import com.example.hitasshop.domain.repo.ProductRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class ProductRow(
    val product: Product,
    val stockText: String,
    val negativeStock: Boolean,
)

data class ProductListState(
    val query: String = "",
    val category: String? = null,
    val stock: StockFilter = StockFilter.ALL,
    val categories: List<String> = emptyList(),
    val rows: List<ProductRow> = emptyList(),
)

@HiltViewModel
class ProductListViewModel @Inject constructor(
    private val repo: ProductRepository,
) : ViewModel() {
    private val query = MutableStateFlow("")
    private val category = MutableStateFlow<String?>(null)
    private val stock = MutableStateFlow(StockFilter.ALL)

    val state: StateFlow<ProductListState> = combine(
        repo.observeAll(),
        query,
        category,
        stock,
    ) { all, q, cat, st ->
        val filtered = CatalogFilter.apply(all, q, cat, st)
        val rows = filtered.map { p ->
            ProductRow(
                product = p,
                stockText = Quantities.format(p.stockBase, p.units),
                negativeStock = p.stockBase < 0L,
            )
        }
        ProductListState(
            query = q,
            category = cat,
            stock = st,
            categories = CatalogFilter.categories(all),
            rows = rows,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ProductListState())

    val items: StateFlow<List<ProductRow>> = state
        .map { it.rows }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setQuery(q: String) {
        query.value = q
    }

    fun setCategory(c: String?) {
        category.value = c
    }

    fun setStockFilter(s: StockFilter) {
        stock.value = s
    }

    suspend fun deleteProduct(id: String) {
        repo.delete(id)
    }
}
