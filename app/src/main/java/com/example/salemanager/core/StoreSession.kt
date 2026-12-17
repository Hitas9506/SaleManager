package com.example.salemanager.core

import com.example.salemanager.domain.model.UserProfile
import com.example.salemanager.domain.model.UserRole
import com.example.salemanager.feature.invoice.InvoiceText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StoreSession @Inject constructor() {
    private val _currentUser = MutableStateFlow<UserProfile?>(null)
    val currentUser: StateFlow<UserProfile?> = _currentUser.asStateFlow()

    val currentStoreId: String
        get() = _currentUser.value?.storeId?.takeIf { it.isNotBlank() } ?: "unauthenticated"

    val isAdmin: Boolean
        get() = _currentUser.value?.role == UserRole.ADMIN

    fun update(profile: UserProfile?) {
        _currentUser.value = profile
        InvoiceText.STORE_NAME = profile?.storeName?.takeIf { it.isNotBlank() }
            ?: InvoiceText.DEFAULT_STORE_NAME
    }

    fun clear() {
        update(null)
    }
}
