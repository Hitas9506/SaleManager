package com.example.salemanager.feature.parties

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.salemanager.domain.model.Customer
import com.example.salemanager.domain.model.Supplier
import com.example.salemanager.domain.repo.CustomerRepository
import com.example.salemanager.domain.repo.SupplierRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class PartiesViewModel @Inject constructor(
    customers: CustomerRepository,
    suppliers: SupplierRepository,
) : ViewModel() {

    val customersOwing: StateFlow<List<Customer>> = customers.observeCustomers()
        .map { list -> list.filter { it.balance > 0L }.sortedByDescending { it.balance } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val suppliersOwed: StateFlow<List<Supplier>> = suppliers.observeSuppliers()
        .map { list -> list.filter { it.balance > 0L }.sortedByDescending { it.balance } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val totalReceivable: StateFlow<Long> = customersOwing
        .map { list -> list.sumOf { it.balance } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    val totalPayable: StateFlow<Long> = suppliersOwed
        .map { list -> list.sumOf { it.balance } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)
}
