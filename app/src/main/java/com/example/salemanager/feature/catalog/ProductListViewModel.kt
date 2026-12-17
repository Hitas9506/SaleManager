package com.example.salemanager.feature.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.salemanager.domain.Quantities
import com.example.salemanager.domain.catalog.CatalogFilter
import com.example.salemanager.domain.catalog.StockFilter
import com.example.salemanager.domain.model.Product
import com.example.salemanager.domain.repo.ProductRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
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
    private var cachedProductsForCategories: List<Product>? = null
    private var cachedCategories: List<String> = emptyList()

    val state: StateFlow<ProductListState> = combine(
        repo.observeAll(),
        query,
        category,
        stock,
    ) { all, q, cat, st ->
        if (cachedProductsForCategories !== all) {
            cachedProductsForCategories = all
            cachedCategories = CatalogFilter.categories(all)
        }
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
            categories = cachedCategories,
            rows = rows,
        )
    }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, ProductListState())

    val items: StateFlow<List<ProductRow>> = state
        .map { it.rows }
        .distinctUntilChanged()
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

    suspend fun deleteProduct(id: String): Boolean =
        runCatching { repo.delete(id) }.isSuccess

    suspend fun restoreProduct(product: Product): Boolean =
        runCatching { repo.upsert(product) }.isSuccess
}
