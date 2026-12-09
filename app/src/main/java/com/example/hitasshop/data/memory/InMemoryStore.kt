package com.example.hitasshop.data.memory

import com.example.hitasshop.domain.Ledger
import com.example.hitasshop.domain.LedgerResult
import com.example.hitasshop.domain.PurchaseOutcome
import com.example.hitasshop.domain.SaleOutcome
import com.example.hitasshop.domain.StockEffect
import com.example.hitasshop.domain.model.Customer
import com.example.hitasshop.domain.model.PartyType
import com.example.hitasshop.domain.model.Payment
import com.example.hitasshop.domain.model.Product
import com.example.hitasshop.domain.model.PurchaseInvoice
import com.example.hitasshop.domain.model.SaleInvoice
import com.example.hitasshop.domain.model.Supplier
import com.example.hitasshop.domain.repo.CommitResult
import com.example.hitasshop.domain.repo.CostUpdate
import com.example.hitasshop.domain.repo.StockAdjustmentWrite
import com.example.hitasshop.domain.repo.StockMovement
import com.example.hitasshop.domain.repo.SupplierCodeLink
import com.example.hitasshop.domain.repo.CustomerRepository
import com.example.hitasshop.domain.repo.PaymentRepository
import com.example.hitasshop.domain.repo.ProductRepository
import com.example.hitasshop.domain.repo.PurchaseRepository
import com.example.hitasshop.domain.repo.SaleRepository
import com.example.hitasshop.domain.repo.SupplierRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.Instant
import java.util.UUID

class InMemoryStore :
    ProductRepository,
    CustomerRepository,
    SupplierRepository,
    SaleRepository,
    PurchaseRepository,
    PaymentRepository {

    private val products = MutableStateFlow<Map<String, Product>>(emptyMap())
    private val customers = MutableStateFlow<Map<String, Customer>>(emptyMap())
    private val suppliers = MutableStateFlow<Map<String, Supplier>>(emptyMap())
    private val sales = MutableStateFlow<Map<String, SaleInvoice>>(emptyMap())
    private val purchases = MutableStateFlow<Map<String, PurchaseInvoice>>(emptyMap())
    private val payments = MutableStateFlow<List<Payment>>(emptyList())
    private val _movements = MutableStateFlow<List<StockMovement>>(emptyList())
    val movements: List<StockMovement> get() = _movements.value

    override fun observeAll(): Flow<List<Product>> = products.map { it.values.toList() }

    override fun observeCustomers(): Flow<List<Customer>> = customers.map { it.values.toList() }

    override fun observeSuppliers(): Flow<List<Supplier>> = suppliers.map { it.values.toList() }
    override suspend fun get(id: String): Product? = products.value[id]
    override suspend fun upsert(product: Product): String {
        val id = product.id.ifBlank { UUID.randomUUID().toString() }
        products.update { it + (id to product.copy(id = id)) }
        return id
    }

    override suspend fun updateDetails(product: Product) {
        if (product.id.isBlank()) return
        products.update { map ->
            val current = map[product.id] ?: return@update map
            map + (
                product.id to current.copy(
                    name = product.name,
                    category = product.category,
                    units = product.units,
                    purchaseUnitId = product.purchaseUnitId,
                    specs = product.specs,
                    prices = product.prices,
                )
            )
        }
    }

    override suspend fun createMissing(products: List<Product>): Int {
        if (products.isEmpty()) return 0
        var added = 0
        this.products.update { map ->
            val next = map.toMutableMap()
            for (p in products) {
                require(p.id.isNotBlank()) { "Starter product id must not be blank" }
                if (!next.containsKey(p.id)) {
                    next[p.id] = p
                    added++
                }
            }
            next
        }
        return added
    }

    override suspend fun updateCosts(updates: List<CostUpdate>) {
        products.update { map ->
            val next = map.toMutableMap()
            for (u in updates) {
                next[u.productId]?.let { next[u.productId] = it.copy(currentCost = u.cost) }
            }
            next
        }
    }

    override suspend fun linkSupplierCode(productId: String, supplierId: String, code: String) {
        products.update { map ->
            val p = map[productId] ?: return@update map
            map + (productId to p.copy(supplierCodes = p.supplierCodes + (supplierId to code)))
        }
    }

    override suspend fun adjustStock(productId: String, deltaBase: Long, deltaValue: Long, note: String) {
        products.update { map ->
            val p = map[productId] ?: return@update map
            map + (productId to p.copy(
                stockBase = p.stockBase + deltaBase,
                stockValue = p.stockValue + deltaValue,
            ))
        }
    }

    override suspend fun applyPriceImport(updates: List<CostUpdate>, links: List<SupplierCodeLink>) {
        if (updates.isEmpty() && links.isEmpty()) return
        val snapshot = products.value.toMutableMap()
        updates.forEach { u ->
            val current = snapshot[u.productId] ?: error("Missing product: ${u.productId}")
            snapshot[u.productId] = current.copy(currentCost = u.cost)
        }
        links.forEach { l ->
            val current = snapshot[l.productId] ?: error("Missing product: ${l.productId}")
            snapshot[l.productId] = current.copy(supplierCodes = current.supplierCodes + (l.supplierId to l.code))
        }
        products.value = snapshot
    }

    override suspend fun applyStockImport(newProducts: List<Product>, adjustments: List<StockAdjustmentWrite>) {
        if (newProducts.isEmpty() && adjustments.isEmpty()) return
        val snapshot = products.value.toMutableMap()
        newProducts.forEach { product ->
            val id = product.id.ifBlank { UUID.randomUUID().toString() }
            snapshot[id] = product.copy(id = id)
        }
        adjustments.forEach { adj ->
            val current = snapshot[adj.productId] ?: error("Missing product: ${adj.productId}")
            snapshot[adj.productId] = current.copy(
                stockBase = current.stockBase + adj.deltaBase,
                stockValue = current.stockValue + adj.deltaValue,
            )
        }
        products.value = snapshot
    }

    override suspend fun getCustomer(id: String): Customer? = customers.value[id]
    override suspend fun upsert(c: Customer): String {
        val id = c.id.ifBlank { UUID.randomUUID().toString() }
        customers.update { it + (id to c.copy(id = id)) }
        return id
    }

    override suspend fun updateProfile(c: Customer) {
        if (c.id.isBlank()) return
        customers.update { map ->
            val current = map[c.id] ?: return@update map
            map + (
                c.id to current.copy(
                    name = c.name,
                    phone = c.phone,
                    defaultTier = c.defaultTier,
                )
            )
        }
    }

    override suspend fun getSupplier(id: String): Supplier? = suppliers.value[id]
    override suspend fun upsert(s: Supplier): String {
        val id = s.id.ifBlank { UUID.randomUUID().toString() }
        suppliers.update { it + (id to s.copy(id = id)) }
        return id
    }

    override suspend fun updateProfile(s: Supplier) {
        if (s.id.isBlank()) return
        suppliers.update { map ->
            val current = map[s.id] ?: return@update map
            map + (
                s.id to current.copy(
                    name = s.name,
                    phone = s.phone,
                )
            )
        }
    }

    override suspend fun commit(ok: SaleOutcome.Ok): CommitResult {
        if (sales.value.containsKey(ok.invoice.number)) return CommitResult.AlreadyCommitted
        applyStockEffects(ok.stockEffects)
        ok.invoice.customerId?.let { cid ->
            if (ok.customerBalanceDelta != 0L) {
                customers.update { map ->
                    val c = map[cid] ?: return@update map
                    map + (cid to c.copy(balance = c.balance + ok.customerBalanceDelta))
                }
            }
        }
        _movements.update { list ->
            list + ok.stockEffects.map { e ->
                StockMovement(
                    id = "${ok.invoice.number}_${e.productId}",
                    productId = e.productId,
                    type = "SALE",
                    deltaBase = e.deltaBase,
                    deltaValue = e.deltaValue,
                    refId = ok.invoice.number,
                    note = "",
                    createdAt = ok.invoice.createdAt,
                )
            }
        }
        sales.update { it + (ok.invoice.number to ok.invoice) }
        return CommitResult.Committed
    }

    override suspend fun getSale(id: String): SaleInvoice? = sales.value[id]

    override fun observeSalesBetween(from: Instant, to: Instant): Flow<List<SaleInvoice>> =
        sales.map { map -> map.values.filter { !it.createdAt.isBefore(from) && it.createdAt.isBefore(to) } }

    override fun observePurchasesBetween(from: Instant, to: Instant): Flow<List<PurchaseInvoice>> =
        purchases.map { map -> map.values.filter { !it.createdAt.isBefore(from) && it.createdAt.isBefore(to) } }

    override suspend fun commit(ok: PurchaseOutcome.Ok): CommitResult {
        if (purchases.value.containsKey(ok.invoice.number)) return CommitResult.AlreadyCommitted
        applyStockEffects(ok.stockEffects)
        if (ok.supplierBalanceDelta != 0L) {
            val sid = ok.invoice.supplierId
            suppliers.update { map ->
                val s = map[sid] ?: return@update map
                map + (sid to s.copy(balance = s.balance + ok.supplierBalanceDelta))
            }
        }
        _movements.update { list ->
            list + ok.stockEffects.map { e ->
                StockMovement(
                    id = "${ok.invoice.number}_${e.productId}",
                    productId = e.productId,
                    type = "PURCHASE",
                    deltaBase = e.deltaBase,
                    deltaValue = e.deltaValue,
                    refId = ok.invoice.number,
                    note = "",
                    createdAt = ok.invoice.createdAt,
                )
            }
        }
        purchases.update { it + (ok.invoice.number to ok.invoice) }
        return CommitResult.Committed
    }

    override suspend fun record(
        type: PartyType,
        partyId: String,
        amount: Long,
        note: String,
        now: Instant,
        paymentId: String,
    ): LedgerResult {
        val balance = when (type) {
            PartyType.CUSTOMER -> customers.value[partyId]?.balance ?: 0L
            PartyType.SUPPLIER -> suppliers.value[partyId]?.balance ?: 0L
        }
        if (paymentId.isNotBlank() && payments.value.any { it.id == paymentId }) {
            return LedgerResult.Ok(balance)
        }
        val res = Ledger.pay(balance, amount)
        if (res is LedgerResult.Ok) {
            when (type) {
                PartyType.CUSTOMER -> customers.update { map ->
                    val c = map[partyId] ?: return@update map
                    map + (partyId to c.copy(balance = res.newBalance))
                }
                PartyType.SUPPLIER -> suppliers.update { map ->
                    val s = map[partyId] ?: return@update map
                    map + (partyId to s.copy(balance = res.newBalance))
                }
            }
            val finalId = paymentId.ifBlank { UUID.randomUUID().toString() }
            payments.update {
                it + Payment(finalId, type, partyId, amount, note, now)
            }
        }
        return res
    }

    override fun observeFor(partyId: String): Flow<List<Payment>> =
        payments.map { list -> list.filter { it.partyId == partyId } }

    private fun applyStockEffects(effects: List<StockEffect>) {
        products.update { map ->
            val next = map.toMutableMap()
            for (e in effects) {
                next[e.productId]?.let { p ->
                    next[e.productId] = p.copy(
                        stockBase = p.stockBase + e.deltaBase,
                        stockValue = p.stockValue + e.deltaValue,
                        currentCost = e.newCost ?: p.currentCost,
                    )
                }
            }
            next
        }
    }
}
