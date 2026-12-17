package com.example.salemanager.feature.parties

import com.example.salemanager.domain.TextFold
import com.example.salemanager.domain.model.Customer
import com.example.salemanager.domain.model.PartyType
import com.example.salemanager.domain.model.PriceTier
import com.example.salemanager.domain.model.Supplier
import com.example.salemanager.domain.repo.CustomerRepository
import com.example.salemanager.domain.repo.SupplierRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

sealed interface PartyQuickAddResult {
    data class Created(val id: String) : PartyQuickAddResult
    data class Existing(val id: String) : PartyQuickAddResult
    data object BlankName : PartyQuickAddResult
    data class Invalid(val reason: String) : PartyQuickAddResult
}

data class PartyQuickAddState(
    val type: PartyType,
    val name: String = "",
    val tier: PriceTier = PriceTier.RETAIL,
    val phone: String = "",
    val saving: Boolean = false,
    val error: String? = null,
)

class PartyQuickAddViewModel(
    private val type: PartyType,
    private val customers: CustomerRepository,
    private val suppliers: SupplierRepository,
) {
    private val _state = MutableStateFlow(PartyQuickAddState(type = type))
    val state: StateFlow<PartyQuickAddState> = _state.asStateFlow()

    fun setName(value: String) {
        _state.value = _state.value.copy(name = value, error = null)
    }

    fun setTier(value: PriceTier) {
        _state.value = _state.value.copy(tier = value, error = null)
    }

    fun setPhone(value: String) {
        _state.value = _state.value.copy(phone = value, error = null)
    }

    suspend fun save(): PartyQuickAddResult {
        val current = _state.value
        if (current.saving) return PartyQuickAddResult.Invalid("Đang lưu...")

        val trimmedName = current.name.trim()
        if (trimmedName.isEmpty()) {
            _state.value = current.copy(error = "Vui lòng nhập tên")
            return PartyQuickAddResult.BlankName
        }

        val compactPhone = current.phone.replace(" ", "")
        if (compactPhone.isNotEmpty()) {
            val cleaned = compactPhone.removePrefix("+").replace("-", "").replace(".", "")
            if (cleaned.isEmpty() || !cleaned.all { it.isDigit() }) {
                val msg = "Số điện thoại chỉ gồm chữ số"
                _state.value = current.copy(error = msg)
                return PartyQuickAddResult.Invalid(msg)
            }
        }

        _state.value = current.copy(saving = true, error = null)
        return try {
            val folded = TextFold.fold(trimmedName)
            when (type) {
                PartyType.CUSTOMER -> {
                    val existing = customers.observeCustomers().first()
                        .firstOrNull { TextFold.fold(it.name) == folded }
                    if (existing != null) {
                        _state.value = _state.value.copy(saving = false)
                        PartyQuickAddResult.Existing(existing.id)
                    } else {
                        val id = customers.upsert(
                            Customer(
                                id = "",
                                name = trimmedName,
                                phone = compactPhone,
                                defaultTier = current.tier,
                            ),
                        )
                        _state.value = _state.value.copy(saving = false)
                        PartyQuickAddResult.Created(id)
                    }
                }
                PartyType.SUPPLIER -> {
                    val existing = suppliers.observeSuppliers().first()
                        .firstOrNull { TextFold.fold(it.name) == folded }
                    if (existing != null) {
                        _state.value = _state.value.copy(saving = false)
                        PartyQuickAddResult.Existing(existing.id)
                    } else {
                        val id = suppliers.upsert(
                            Supplier(
                                id = "",
                                name = trimmedName,
                                phone = compactPhone,
                            ),
                        )
                        _state.value = _state.value.copy(saving = false)
                        PartyQuickAddResult.Created(id)
                    }
                }
            }
        } catch (e: Throwable) {
            val msg = e.message ?: "Không lưu được"
            _state.value = _state.value.copy(saving = false, error = msg)
            PartyQuickAddResult.Invalid(msg)
        }
    }
}
