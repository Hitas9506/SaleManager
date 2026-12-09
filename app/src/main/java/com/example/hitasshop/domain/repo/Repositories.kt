package com.example.hitasshop.domain.repo

import com.example.hitasshop.domain.LedgerResult
import com.example.hitasshop.domain.PurchaseOutcome
import com.example.hitasshop.domain.SaleOutcome
import com.example.hitasshop.domain.model.Cost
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

data class CostUpdate(val productId: String, val cost: Cost)

data class SupplierCodeLink(val productId: String, val supplierId: String, val code: String)

data class StockAdjustmentWrite(val productId: String, val deltaBase: Long, val deltaValue: Long, val note: String)

interface ProductRepository {
    fun observeAll(): Flow<List<Product>>
    suspend fun get(id: String): Product?
    suspend fun upsert(product: Product): String
    suspend fun updateDetails(product: Product)
    suspend fun createMissing(products: List<Product>): Int
    suspend fun updateCosts(updates: List<CostUpdate>)
    suspend fun linkSupplierCode(productId: String, supplierId: String, code: String)
    suspend fun adjustStock(productId: String, deltaBase: Long, deltaValue: Long, note: String)
    suspend fun applyPriceImport(updates: List<CostUpdate>, links: List<SupplierCodeLink>)
    suspend fun applyStockImport(newProducts: List<Product>, adjustments: List<StockAdjustmentWrite>)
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
