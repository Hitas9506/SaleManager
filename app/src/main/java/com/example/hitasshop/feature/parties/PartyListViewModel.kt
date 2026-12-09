package com.example.hitasshop.feature.parties

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.hitasshop.domain.PartyMatcher
import com.example.hitasshop.domain.TextFold
import com.example.hitasshop.domain.model.PartyType
import com.example.hitasshop.domain.model.PriceTier
import com.example.hitasshop.domain.repo.CustomerRepository
import com.example.hitasshop.domain.repo.SupplierRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

enum class PartySegment { CUSTOMERS, SUPPLIERS }

data class PartyRow(
    val id: String,
    val name: String,
    val balance: Long,
    val tier: PriceTier?,
    val phone: String = "",
    val type: PartyType = if (tier != null) PartyType.CUSTOMER else PartyType.SUPPLIER,
)

data class PartyListState(
    val segment: PartySegment = PartySegment.CUSTOMERS,
    val query: String = "",
    val rows: List<PartyRow> = emptyList(),
    val total: Long = 0L,
    val totalReceivable: Long = 0L,
    val totalPayable: Long = 0L,
    val error: String? = null,
)

@HiltViewModel
class PartyListViewModel @Inject constructor(
    private val customers: CustomerRepository,
    private val suppliers: SupplierRepository,
) : ViewModel() {
    private val segment = MutableStateFlow(PartySegment.CUSTOMERS)
    private val query = MutableStateFlow("")
    private val error = MutableStateFlow<String?>(null)

    val state: StateFlow<PartyListState> = combine(
        customers.observeCustomers(),
        suppliers.observeSuppliers(),
        segment,
        query,
        error,
    ) { custs, supps, seg, q, err ->
        val totalReceivable = custs.sumOf { it.balance }
        val totalPayable = supps.sumOf { it.balance }
        val allRows = when (seg) {
            PartySegment.CUSTOMERS -> custs.map {
                PartyRow(
                    id = it.id,
                    name = it.name,
                    balance = it.balance,
                    tier = it.defaultTier,
                    phone = it.phone,
                    type = PartyType.CUSTOMER,
                )
            }
            PartySegment.SUPPLIERS -> supps.map {
                PartyRow(
                    id = it.id,
                    name = it.name,
                    balance = it.balance,
                    tier = null,
                    phone = it.phone,
                    type = PartyType.SUPPLIER,
                )
            }
        }
        val sorted = allRows.sortedWith(
            compareByDescending<PartyRow> { it.balance > 0L }
                .thenByDescending { it.balance }
                .thenBy { TextFold.fold(it.name) },
        )
        val rows = if (TextFold.fold(q).isEmpty()) {
            sorted
        } else {
            PartyMatcher.search(q, sorted, { it.name }, limit = Int.MAX_VALUE)
        }
        PartyListState(
            segment = seg,
            query = q,
            rows = rows,
            total = if (seg == PartySegment.CUSTOMERS) totalReceivable else totalPayable,
            totalReceivable = totalReceivable,
            totalPayable = totalPayable,
            error = err,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, PartyListState())

    fun setSegment(s: PartySegment) {
        segment.value = s
        error.value = null
    }

    fun setQuery(q: String) {
        query.value = q
    }

    fun clearError() {
        error.value = null
    }

    suspend fun cycleTier(customerId: String) {
        val latest = customers.getCustomer(customerId) ?: return
        val next = when (latest.defaultTier) {
            PriceTier.RETAIL -> PriceTier.CONTRACTOR
            PriceTier.CONTRACTOR -> PriceTier.WALK_IN
            PriceTier.WALK_IN -> PriceTier.RETAIL
        }
        runCatching {
            customers.updateProfile(latest.copy(defaultTier = next))
        }.onFailure { e ->
            error.value = e.message ?: "Không cập nhật được mức giá"
        }
    }

    fun newQuickAddViewModel(type: PartyType): PartyQuickAddViewModel =
        PartyQuickAddViewModel(type, customers, suppliers)
}
