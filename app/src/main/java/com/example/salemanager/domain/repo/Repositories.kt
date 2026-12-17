package com.example.salemanager.domain.repo

import com.example.salemanager.domain.LedgerResult
import com.example.salemanager.domain.PurchaseOutcome
import com.example.salemanager.domain.SaleOutcome
import com.example.salemanager.domain.import.ImportCommitResult
import com.example.salemanager.domain.import.PriceChange
import com.example.salemanager.domain.import.StockPlan
import com.example.salemanager.domain.model.ColumnMapping
import com.example.salemanager.domain.model.Customer
import com.example.salemanager.domain.model.PartyType
import com.example.salemanager.domain.model.Payment
import com.example.salemanager.domain.model.Product
import com.example.salemanager.domain.model.PurchaseInvoice
import com.example.salemanager.domain.model.SaleInvoice
import com.example.salemanager.domain.model.StoreKeyInfo
import com.example.salemanager.domain.model.Supplier
import com.example.salemanager.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow
import java.time.Instant

const val COMMIT_ACK_TIMEOUT_MS = 350L

sealed interface CommitResult {
    data object Committed : CommitResult
    data object AlreadyCommitted : CommitResult
    data object Queued : CommitResult
    data class Failed(val cause: Throwable) : CommitResult
}

data class StockMovement(
    val id: String,
    val productId: String,
    val type: String,
    val deltaBase: Long,
    val deltaValue: Long,
    val refId: String,
    val note: String,
    val createdAt: Instant,
)

interface ProductRepository {
    fun observeAll(): Flow<List<Product>>
    suspend fun get(id: String): Product?
    suspend fun upsert(product: Product): String
    suspend fun updateDetails(product: Product)
    suspend fun createMissing(products: List<Product>): Int
    suspend fun addAlias(productId: String, alias: String)
    suspend fun adjustStock(productId: String, deltaBase: Long, deltaValue: Long, note: String)
    suspend fun delete(id: String)
}

interface ImportRepository {
    suspend fun applyPriceImport(supplierId: String, mapping: ColumnMapping, approved: List<PriceChange>): ImportCommitResult
    suspend fun applyStockImport(importId: String, plan: StockPlan): ImportCommitResult
}

interface CustomerRepository {
    fun observeCustomers(): Flow<List<Customer>>
    suspend fun getCustomer(id: String): Customer?
    suspend fun upsert(c: Customer): String
    suspend fun updateProfile(c: Customer)
    suspend fun deleteCustomer(id: String) {}
}

interface SupplierRepository {
    fun observeSuppliers(): Flow<List<Supplier>>
    suspend fun getSupplier(id: String): Supplier?
    suspend fun upsert(s: Supplier): String
    suspend fun updateProfile(s: Supplier)
}

interface SaleRepository {
    suspend fun commit(ok: SaleOutcome.Ok): CommitResult
    suspend fun getSale(id: String): SaleInvoice?
    fun observeSalesBetween(from: Instant, to: Instant): Flow<List<SaleInvoice>>
    fun observeSalesForCustomer(customerId: String): Flow<List<SaleInvoice>> = kotlinx.coroutines.flow.emptyFlow()
    suspend fun deleteSale(number: String) {}
}

interface PurchaseRepository {
    suspend fun commit(ok: PurchaseOutcome.Ok): CommitResult
    suspend fun getPurchase(number: String): PurchaseInvoice? = null
    fun observePurchasesBetween(from: Instant, to: Instant): Flow<List<PurchaseInvoice>>
    suspend fun deletePurchase(number: String) {}
}

interface PaymentRepository {
    suspend fun record(
        type: PartyType,
        partyId: String,
        amount: Long,
        note: String,
        now: Instant,
        paymentId: String,
    ): LedgerResult

    fun observeFor(partyId: String): Flow<List<Payment>>
}

interface UserAccountRepository {
    suspend fun getProfile(uid: String): UserProfile?
    suspend fun lookupStoreKey(storeKey: String): StoreKeyInfo?
    suspend fun ensureStoreKey(profile: UserProfile): UserProfile
    suspend fun createOrClaimProfile(
        uid: String,
        email: String,
        displayName: String,
        storeName: String,
        joinStoreKey: String = "",
    ): UserProfile
    fun observeAllUsers(): Flow<List<UserProfile>>
    suspend fun setUserActive(uid: String, active: Boolean)
    suspend fun updateUserInfo(uid: String, displayName: String, storeName: String)
    suspend fun deleteUserProfile(uid: String, storeId: String)
    suspend fun createMemberAccount(
        email: String,
        password: String,
        displayName: String,
        storeName: String,
        joinStoreKey: String = "",
    ): Result<UserProfile>
    suspend fun sendPasswordReset(email: String): Result<Unit>
}

interface StoreEventRepository {
    suspend fun publish(event: com.example.salemanager.domain.model.StoreEvent)
    fun observeRecent(limit: Int = 20): Flow<List<com.example.salemanager.domain.model.StoreEvent>>
}
