package com.example.salemanager.feature.catalog

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.salemanager.domain.PriceResolver
import com.example.salemanager.domain.TextFold
import com.example.salemanager.domain.catalog.AliasGenerator
import com.example.salemanager.domain.catalog.TierPricing
import com.example.salemanager.domain.catalog.UnitTemplate
import com.example.salemanager.domain.import.MoneyParser
import com.example.salemanager.domain.model.PriceKind
import com.example.salemanager.domain.model.PriceRule
import com.example.salemanager.domain.model.PriceTier
import com.example.salemanager.domain.model.Product
import com.example.salemanager.domain.model.UnitDef
import com.example.salemanager.domain.repo.ProductRepository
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
    val location: String = "",
    val imageKey: String = "",
    val locationImageKey: String = "",
    val aliases: List<String> = emptyList(),
    val units: List<UnitDef> = emptyList(),
    val purchaseUnitId: String = "",
    val prices: List<PriceRule> = emptyList(),
    val selectedTemplate: UnitTemplate? = null,
    val priceUnitId: String = "",
    val retailPriceText: String = "",
    val tierPercents: Map<PriceTier, Int> = mapOf(
        PriceTier.CONTRACTOR to 0,
        PriceTier.WALK_IN to 0,
    ),
    val priceError: String? = null,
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
    private var customTiers = mutableMapOf<PriceTier, Int>()
    private val removedAutoAliases = mutableSetOf<String>()
    private val _state = MutableStateFlow(ProductEditState())
    val state: StateFlow<ProductEditState> = _state.asStateFlow()

    init {
        if (productId != null) {
            viewModelScope.launch {
                repo.get(productId)?.let { p ->
                    existing = p
                    val retailRule = p.prices.firstOrNull { it.tier == PriceTier.RETAIL && it.kind == PriceKind.FIXED }
                    _state.value = ProductEditState(
                        id = p.id,
                        name = p.name,
                        category = p.category,
                        location = p.location,
                        imageKey = p.imageKey,
                        locationImageKey = p.locationImageKey,
                        aliases = p.aliases,
                        units = p.units,
                        purchaseUnitId = p.purchaseUnitId,
                        prices = p.prices,
                        priceUnitId = retailRule?.unitId ?: p.purchaseUnitId,
                        retailPriceText = retailRule?.value?.toString().orEmpty(),
                    )
                }
            }
        }
    }

    fun setName(value: String) = _state.update { it.copy(name = value, error = null) }
    fun setCategory(value: String) = _state.update { it.copy(category = value, error = null) }
    fun setLocation(value: String) = _state.update { it.copy(location = value, error = null) }
    fun setImageKey(value: String) = _state.update { it.copy(imageKey = value, error = null) }
    fun setLocationImageKey(value: String) = _state.update { it.copy(locationImageKey = value, error = null) }

    fun addAliases(raw: String) {
        val parts = raw.split(',', '\n').map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return
        _state.update { s ->
            val foldedName = TextFold.fold(s.name)
            val seen = s.aliases.map { TextFold.fold(it) }.toMutableSet().apply { add(foldedName) }
            val next = s.aliases.toMutableList()
            for (part in parts) {
                val folded = TextFold.fold(part)
                removedAutoAliases.remove(folded)
                if (seen.add(folded)) {
                    next += part
                }
            }
            s.copy(aliases = next, error = null)
        }
    }

    fun removeAlias(alias: String) {
        val folded = TextFold.fold(alias)
        removedAutoAliases.add(folded)
        _state.update { s ->
            s.copy(
                aliases = s.aliases.filterNot { TextFold.fold(it) == folded },
                error = null,
            )
        }
    }

    fun applyTemplate(t: UnitTemplate) {
        customTiers.clear()
        _state.update {
            it.copy(
                selectedTemplate = t,
                units = t.units,
                purchaseUnitId = t.purchaseUnitId,
                priceUnitId = t.priceUnitId,
                prices = emptyList(),
                retailPriceText = "",
                tierPercents = mapOf(PriceTier.CONTRACTOR to 0, PriceTier.WALK_IN to 0),
                priceError = null,
                error = null,
            )
        }
    }

    fun setRetailPrice(text: String) {
        val parsed = MoneyParser.parse(text)
        if (parsed == null || parsed <= 0L) {
            _state.update {
                it.copy(
                    retailPriceText = text,
                    priceError = "Giá không hợp lệ. Nhập số lớn hơn 0.",
                    error = null,
                )
            }
            return
        }
        _state.update { s ->
            val targetUnitId = s.priceUnitId.ifEmpty {
                s.units.sortedBy { it.factor }.firstOrNull()?.id.orEmpty()
            }
            if (targetUnitId.isEmpty()) {
                return@update s.copy(retailPriceText = text, priceError = null, error = null)
            }
            val remaining = s.prices.filterNot { it.unitId == targetUnitId && it.tier == PriceTier.RETAIL }
            val singleRule = PriceRule(targetUnitId, PriceTier.RETAIL, PriceKind.FIXED, parsed)
            s.copy(
                retailPriceText = text,
                priceUnitId = targetUnitId,
                prices = remaining + singleRule,
                priceError = null,
                error = null,
            )
        }
    }

    fun setTierPercent(tier: PriceTier, percentBp: Int) {
        if (tier == PriceTier.RETAIL) return
        customTiers[tier] = percentBp
        _state.update { s ->
            val nextPercents = s.tierPercents + (tier to percentBp)
            val targetUnitId = s.priceUnitId.ifEmpty {
                s.units.sortedBy { it.factor }.firstOrNull()?.id.orEmpty()
            }
            val retail = MoneyParser.parse(s.retailPriceText)?.takeIf { it > 0L }
                ?: s.prices.firstOrNull {
                    it.unitId == targetUnitId && it.tier == PriceTier.RETAIL && it.kind == PriceKind.FIXED
                }?.value
            if (retail == null || targetUnitId.isEmpty()) {
                return@update s.copy(tierPercents = nextPercents, error = null)
            }
            val derived = TierPricing.derive(retail, percentBp)
            val filtered = s.prices.filterNot { it.unitId == targetUnitId && it.tier == tier }
            s.copy(
                tierPercents = nextPercents,
                prices = filtered + PriceRule(targetUnitId, tier, PriceKind.FIXED, derived),
                error = null,
            )
        }
    }

    fun addUnit(name: String, factor: Long) {
        val unit = UnitDef(id = UUID.randomUUID().toString(), name = name.trim(), factor = factor)
        _state.update { s ->
            val nextUnits = s.units + unit
            val nextPurchase = s.purchaseUnitId.ifEmpty { unit.id }
            val nextPriceUnit = s.priceUnitId.ifEmpty { unit.id }
            s.copy(units = nextUnits, purchaseUnitId = nextPurchase, priceUnitId = nextPriceUnit, error = null)
        }
    }

    fun removeUnit(unitId: String) {
        _state.update { s ->
            val nextUnits = s.units.filterNot { it.id == unitId }
            val nextPurchase = if (s.purchaseUnitId == unitId) nextUnits.firstOrNull()?.id.orEmpty() else s.purchaseUnitId
            val nextPriceUnit = if (s.priceUnitId == unitId) nextUnits.firstOrNull()?.id.orEmpty() else s.priceUnitId
            val nextPrices = s.prices.filterNot { it.unitId == unitId }
            s.copy(
                units = nextUnits,
                purchaseUnitId = nextPurchase,
                priceUnitId = nextPriceUnit,
                prices = nextPrices,
                error = null,
            )
        }
    }

    fun setPurchaseUnit(unitId: String) = _state.update { it.copy(purchaseUnitId = unitId, error = null) }

    fun updateUnitFactor(unitId: String, factor: Long) {
        if (factor < 1L) return
        _state.update { s ->
            val nextUnits = s.units.map { u -> if (u.id == unitId) u.copy(factor = factor) else u }
            s.copy(units = nextUnits, error = null)
        }
    }

    fun setPrice(unitId: String, tier: PriceTier, kind: PriceKind, value: Long) {
        _state.update { s ->
            val filtered = s.prices.filterNot { it.unitId == unitId && it.tier == tier }
            s.copy(prices = filtered + PriceRule(unitId, tier, kind, value), priceError = null, error = null)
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
        if (s.priceError != null) return invalid(s.priceError)
        if (s.selectedTemplate != null && s.prices.none { it.tier == PriceTier.RETAIL && it.value > 0L }) {
            return invalid("Giá bán phải lớn hơn 0")
        }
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

        val finalAliases = AliasGenerator.mergeAliases(
            productName = trimmedName,
            userAliases = s.aliases,
            includeAuto = true,
            excludedFolded = removedAutoAliases,
        )

        val base = existing
        val id = if (base != null) {
            val product = base.copy(
                name = trimmedName,
                category = s.category.trim(),
                location = s.location.trim(),
                imageKey = s.imageKey.trim(),
                locationImageKey = s.locationImageKey.trim(),
                aliases = finalAliases,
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
                location = s.location.trim(),
                imageKey = s.imageKey.trim(),
                locationImageKey = s.locationImageKey.trim(),
                aliases = finalAliases,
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
