package com.example.hitasshop.feature.catalog

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.hitasshop.domain.PriceResolver
import com.example.hitasshop.domain.model.PriceKind
import com.example.hitasshop.domain.model.PriceRule
import com.example.hitasshop.domain.model.PriceTier
import com.example.hitasshop.domain.model.Product
import com.example.hitasshop.domain.model.UnitDef
import com.example.hitasshop.domain.repo.ProductRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class ProductEditState(
    val id: String = "",
    val name: String = "",
    val category: String = "",
    val units: List<UnitDef> = emptyList(),
    val purchaseUnitId: String = "",
    val prices: List<PriceRule> = emptyList(),
    val error: String? = null,
)

sealed interface SaveResult {
    data class Saved(val id: String) : SaveResult
    data class Invalid(val reason: String) : SaveResult
}

@HiltViewModel
class ProductEditViewModel(
    private val repo: ProductRepository,
    private val productId: String?,
) : ViewModel() {

    @Inject
    constructor(
        repo: ProductRepository,
        savedStateHandle: SavedStateHandle,
    ) : this(repo, savedStateHandle.get<String>("productId")?.takeIf { it != "new" })

    private var existing: Product? = null
    private val _state = MutableStateFlow(ProductEditState())
    val state: StateFlow<ProductEditState> = _state.asStateFlow()

    init {
        if (productId != null) {
            viewModelScope.launch {
                repo.get(productId)?.let { p ->
                    existing = p
                    _state.value = ProductEditState(
                        id = p.id,
                        name = p.name,
                        category = p.category,
                        units = p.units,
                        purchaseUnitId = p.purchaseUnitId,
                        prices = p.prices,
                    )
                }
            }
        }
    }

    fun setName(value: String) = _state.update { it.copy(name = value, error = null) }
    fun setCategory(value: String) = _state.update { it.copy(category = value, error = null) }

    fun addUnit(name: String, factor: Long) {
        val unit = UnitDef(id = UUID.randomUUID().toString(), name = name.trim(), factor = factor)
        _state.update { s ->
            val nextUnits = s.units + unit
            val nextPurchase = s.purchaseUnitId.ifEmpty { unit.id }
            s.copy(units = nextUnits, purchaseUnitId = nextPurchase, error = null)
        }
    }

    fun removeUnit(unitId: String) {
        _state.update { s ->
            val nextUnits = s.units.filterNot { it.id == unitId }
            val nextPurchase = if (s.purchaseUnitId == unitId) nextUnits.firstOrNull()?.id.orEmpty() else s.purchaseUnitId
            val nextPrices = s.prices.filterNot { it.unitId == unitId }
            s.copy(units = nextUnits, purchaseUnitId = nextPurchase, prices = nextPrices, error = null)
        }
    }

    fun setPurchaseUnit(unitId: String) = _state.update { it.copy(purchaseUnitId = unitId, error = null) }

    fun setPrice(unitId: String, tier: PriceTier, kind: PriceKind, value: Long) {
        _state.update { s ->
            val filtered = s.prices.filterNot { it.unitId == unitId && it.tier == tier }
            s.copy(prices = filtered + PriceRule(unitId, tier, kind, value), error = null)
        }
    }

    fun previewPrice(unitId: String, tier: PriceTier): Long? {
        val s = _state.value
        val draft = Product(
            id = s.id,
            name = s.name,
            category = s.category,
            units = s.units,
            purchaseUnitId = s.purchaseUnitId,
            currentCost = existing?.currentCost,
            prices = s.prices,
        )
        return PriceResolver.price(draft, unitId, tier)
    }

    suspend fun save(): SaveResult {
        val s = _state.value
        val trimmedName = s.name.trim()
        if (trimmedName.isEmpty()) return invalid("Tên hàng không được để trống")
        if (s.units.isEmpty()) return invalid("Cần ít nhất một đơn vị")
        if (s.units.any { it.name.isBlank() || it.factor < 1L }) return invalid("Đơn vị không hợp lệ")
        if (s.units.count { it.factor == 1L } != 1) return invalid("Phải có đúng một đơn vị gốc hệ số 1")
        val names = s.units.map { it.name.lowercase() }
        if (names.distinct().size != names.size) return invalid("Tên đơn vị không được trùng")
        if (s.units.none { it.id == s.purchaseUnitId }) return invalid("Đơn vị nhập không hợp lệ")
        val unitIds = s.units.map { it.id }.toSet()
        if (s.prices.any { it.unitId !in unitIds || it.value <= 0L }) {
            return invalid("Quy tắc giá không hợp lệ")
        }

        val base = existing
        val id = if (base != null) {
            val product = base.copy(
                name = trimmedName,
                category = s.category.trim(),
                units = s.units,
                purchaseUnitId = s.purchaseUnitId,
                prices = s.prices,
            )
            repo.updateDetails(product)
            base.id
        } else {
            val product = Product(
                id = "",
                name = trimmedName,
                category = s.category.trim(),
                units = s.units,
                purchaseUnitId = s.purchaseUnitId,
                stockBase = 0L,
                stockValue = 0L,
                currentCost = null,
                prices = s.prices,
            )
            repo.upsert(product)
        }
        return SaveResult.Saved(id)
    }

    private fun invalid(reason: String): SaveResult.Invalid {
        _state.update { it.copy(error = reason) }
        return SaveResult.Invalid(reason)
    }
}
