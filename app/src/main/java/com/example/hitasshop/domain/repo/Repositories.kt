package com.example.hitasshop.domain.repo

import com.example.hitasshop.domain.LedgerResult
import com.example.hitasshop.domain.PurchaseOutcome
import com.example.hitasshop.domain.SaleOutcome
import com.example.hitasshop.domain.import.ImportCommitResult
import com.example.hitasshop.domain.import.PriceChange
import com.example.hitasshop.domain.import.StockPlan
import com.example.hitasshop.domain.model.ColumnMapping
import com.example.hitasshop.domain.model.Customer
import com.example.hitasshop.domain.model.PartyType
import com.example.hitasshop.domain.model.Payment
import com.example.hitasshop.domain.model.Product
import com.example.hitasshop.domain.model.PurchaseInvoice
import com.example.hitasshop.domain.model.SaleInvoice
import com.example.hitasshop.domain.model.Supplier
import kotlinx.coroutines.flow.Flow
import java.time.Instant

const val COMMIT_ACK_TIMEOUT_MS = 3000L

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
    suspend fun delete(id: String) {}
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
}

interface PurchaseRepository {
    suspend fun commit(ok: PurchaseOutcome.Ok): CommitResult
    fun observePurchasesBetween(from: Instant, to: Instant): Flow<List<PurchaseInvoice>>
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
