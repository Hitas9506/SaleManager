package com.example.salemanager.data.memory

import com.example.salemanager.domain.Ledger
import com.example.salemanager.domain.LedgerResult
import com.example.salemanager.domain.PurchaseOutcome
import com.example.salemanager.domain.SaleOutcome
import com.example.salemanager.domain.StockEffect
import com.example.salemanager.domain.assistant.NameNormalizer
import com.example.salemanager.domain.import.ImportCommitResult
import com.example.salemanager.domain.import.MatchKey
import com.example.salemanager.domain.import.PriceChange
import com.example.salemanager.domain.import.StockPlan
import com.example.salemanager.domain.model.ColumnMapping
import com.example.salemanager.domain.model.Customer
import com.example.salemanager.domain.model.PartyType
import com.example.salemanager.domain.model.Payment
import com.example.salemanager.domain.model.Product
import com.example.salemanager.domain.model.PurchaseInvoice
import com.example.salemanager.domain.model.SaleInvoice
import com.example.salemanager.domain.model.StoreEvent
import com.example.salemanager.domain.model.StoreKeyInfo
import com.example.salemanager.domain.model.Supplier
import com.example.salemanager.domain.model.UserProfile
import com.example.salemanager.domain.model.UserRole
import com.example.salemanager.domain.repo.CommitResult
import com.example.salemanager.domain.repo.CustomerRepository
import com.example.salemanager.domain.repo.ImportRepository
import com.example.salemanager.domain.repo.PaymentRepository
import com.example.salemanager.domain.repo.ProductRepository
import com.example.salemanager.domain.repo.PurchaseRepository
import com.example.salemanager.domain.repo.SaleRepository
import com.example.salemanager.domain.repo.StockMovement
import com.example.salemanager.domain.repo.StoreEventRepository
import com.example.salemanager.domain.repo.SupplierRepository
import com.example.salemanager.domain.repo.UserAccountRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.Instant
import java.util.UUID

class InMemoryStore :
    ProductRepository,
    ImportRepository,
    CustomerRepository,
    SupplierRepository,
    SaleRepository,
    PurchaseRepository,
    PaymentRepository,
    UserAccountRepository,
    StoreEventRepository {

    private val products = MutableStateFlow<Map<String, Product>>(emptyMap())
    private val customers = MutableStateFlow<Map<String, Customer>>(emptyMap())
    private val suppliers = MutableStateFlow<Map<String, Supplier>>(emptyMap())
    private val sales = MutableStateFlow<Map<String, SaleInvoice>>(emptyMap())
    private val purchases = MutableStateFlow<Map<String, PurchaseInvoice>>(emptyMap())
    private val payments = MutableStateFlow<List<Payment>>(emptyList())
    private val users = MutableStateFlow<Map<String, UserProfile>>(emptyMap())
    private val storeKeys = mutableMapOf<String, StoreKeyInfo>()
    private var adminUid: String? = null
    private var keyCounter = 0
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

    override suspend fun delete(id: String) {
        if (id.isBlank()) return
        products.update { it - id }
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
                    location = product.location,
                    aliases = product.aliases,
                    imageKey = product.imageKey,
                    locationImageKey = product.locationImageKey,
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

    override suspend fun adjustStock(productId: String, deltaBase: Long, deltaValue: Long, note: String) {
        products.update { map ->
            val p = map[productId] ?: return@update map
            map + (productId to p.copy(
                stockBase = p.stockBase + deltaBase,
                stockValue = p.stockValue + deltaValue,
            ))
        }
    }

    override suspend fun addAlias(productId: String, alias: String) {
        val trimmed = alias.trim()
        if (trimmed.isEmpty()) return
        val normalized = NameNormalizer.normalize(trimmed)
        products.update { map ->
            val current = map[productId] ?: return@update map
            if (current.aliases.any { NameNormalizer.normalize(it) == normalized }) return@update map
            map + (productId to current.copy(aliases = current.aliases + trimmed))
        }
    }

    override suspend fun applyPriceImport(
        supplierId: String,
        mapping: ColumnMapping,
        approved: List<PriceChange>,
    ): ImportCommitResult {
        if (approved.isEmpty()) return ImportCommitResult.Applied(0)
        val prodSnapshot = products.value.toMutableMap()
        val sup = suppliers.value[supplierId]
            ?: return ImportCommitResult.Failed(IllegalStateException("Missing supplier: $supplierId"))
        for (c in approved) {
            val current = prodSnapshot[c.product.id]
                ?: return ImportCommitResult.Failed(IllegalStateException("Missing product: ${c.product.id}"))
            val nextCodes = if (c.matchedBy == MatchKey.NAME) {
                current.supplierCodes + (supplierId to c.row.code)
            } else {
                current.supplierCodes
            }
            prodSnapshot[c.product.id] = current.copy(currentCost = c.newCost, supplierCodes = nextCodes)
        }
        products.value = prodSnapshot
        suppliers.update { it + (supplierId to sup.copy(importMapping = mapping)) }
        return ImportCommitResult.Applied(approved.size)
    }

    override suspend fun applyStockImport(importId: String, plan: StockPlan): ImportCommitResult {
        val total = plan.newProducts.size + plan.adjustments.size
        if (total == 0) return ImportCommitResult.Applied(0)
        if (_movements.value.any { it.type == "ADJUSTMENT" && it.refId == importId }) {
            return ImportCommitResult.Applied(0)
        }
        val prodSnapshot = products.value.toMutableMap()
        val newMovements = mutableListOf<StockMovement>()
        val now = Instant.now()
        plan.newProducts.forEach { entry ->
            val id = entry.product.id.ifBlank { "imp-$importId-new-${entry.row.rowNumber}" }
            prodSnapshot[id] = entry.product.copy(id = id)
            newMovements += StockMovement(
                id = "imp-$importId-${entry.row.rowNumber}",
                productId = id,
                type = "ADJUSTMENT",
                deltaBase = entry.product.stockBase,
                deltaValue = entry.product.stockValue,
                refId = importId,
                note = "Nạp tồn ban đầu",
                createdAt = now,
            )
        }
        for (adj in plan.adjustments) {
            val current = prodSnapshot[adj.productId]
                ?: return ImportCommitResult.Failed(IllegalStateException("Missing product: ${adj.productId}"))
            prodSnapshot[adj.productId] = current.copy(
                stockBase = current.stockBase + adj.deltaBase,
                stockValue = current.stockValue + adj.deltaValue,
            )
            newMovements += StockMovement(
                id = "imp-$importId-${adj.row.rowNumber}",
                productId = adj.productId,
                type = "ADJUSTMENT",
                deltaBase = adj.deltaBase,
                deltaValue = adj.deltaValue,
                refId = importId,
                note = "Nạp tồn ban đầu",
                createdAt = now,
            )
        }
        products.value = prodSnapshot
        _movements.update { it + newMovements }
        return ImportCommitResult.Applied(total)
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

    override suspend fun deleteCustomer(id: String) {
        customers.update { it - id }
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

    override fun observeSalesForCustomer(customerId: String): Flow<List<SaleInvoice>> =
        sales.map { map -> map.values.filter { it.customerId == customerId } }

    override suspend fun deleteSale(number: String) {
        if (number.isBlank()) return
        sales.update { it - number }
    }

    override suspend fun getPurchase(number: String): PurchaseInvoice? = purchases.value[number]

    override fun observePurchasesBetween(from: Instant, to: Instant): Flow<List<PurchaseInvoice>> =
        purchases.map { map -> map.values.filter { !it.createdAt.isBefore(from) && it.createdAt.isBefore(to) } }

    override suspend fun deletePurchase(number: String) {
        if (number.isBlank()) return
        purchases.update { it - number }
    }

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

    override suspend fun getProfile(uid: String): UserProfile? = users.value[uid]

    override suspend fun lookupStoreKey(storeKey: String): StoreKeyInfo? {
        val norm = storeKey.trim().uppercase().replace(" ", "")
        return storeKeys[norm]
    }

    override suspend fun ensureStoreKey(profile: UserProfile): UserProfile {
        if (profile.storeKey.isNotBlank()) return profile
        val key = "SM-${(++keyCounter).toString().padStart(6, '0')}"
        storeKeys[key] = StoreKeyInfo(key, profile.storeId, profile.storeName, profile.uid)
        val updated = profile.copy(storeKey = key)
        users.update { it + (profile.uid to updated) }
        return updated
    }

    override suspend fun createOrClaimProfile(
        uid: String,
        email: String,
        displayName: String,
        storeName: String,
        joinStoreKey: String,
    ): UserProfile {
        users.value[uid]?.let { return ensureStoreKey(it) }
        val normJoin = joinStoreKey.trim().uppercase().replace(" ", "")
        val joined = if (normJoin.isNotBlank()) {
            storeKeys[normJoin] ?: error("Mã cửa hàng $normJoin không tồn tại")
        } else {
            null
        }
        val role = if (joined == null && adminUid == null) {
            adminUid = uid
            UserRole.ADMIN
        } else {
            UserRole.MEMBER
        }
        val cleanName = displayName.trim().ifBlank { email.substringBefore('@') }
        val targetStoreId = joined?.storeId ?: uid
        val targetStoreName = joined?.storeName?.ifBlank { storeName.trim() }
            ?: storeName.trim().ifBlank { "Cửa hàng của $cleanName" }
        val finalKey = joined?.storeKey ?: "SM-${(++keyCounter).toString().padStart(6, '0')}"
        if (joined == null) {
            storeKeys[finalKey] = StoreKeyInfo(finalKey, targetStoreId, targetStoreName, uid)
        }
        val profile = UserProfile(
            uid = uid,
            email = email.trim(),
            displayName = cleanName,
            storeName = targetStoreName,
            storeId = targetStoreId,
            storeKey = finalKey,
            role = role,
            active = true,
            createdAt = Instant.now(),
        )
        users.update { it + (uid to profile) }
        return profile
    }

    override fun observeAllUsers(): Flow<List<UserProfile>> =
        users.map { it.values.toList() }

    override suspend fun setUserActive(uid: String, active: Boolean) {
        users.update { map ->
            val u = map[uid] ?: return@update map
            map + (uid to u.copy(active = active))
        }
    }

    override suspend fun updateUserInfo(uid: String, displayName: String, storeName: String) {
        users.update { map ->
            val u = map[uid] ?: return@update map
            map + (uid to u.copy(displayName = displayName.trim(), storeName = storeName.trim()))
        }
    }

    override suspend fun deleteUserProfile(uid: String, storeId: String) {
        users.update { it - uid }
    }

    override suspend fun createMemberAccount(
        email: String,
        password: String,
        displayName: String,
        storeName: String,
        joinStoreKey: String,
    ): Result<UserProfile> = runCatching {
        if (users.value.values.any { it.email.equals(email.trim(), ignoreCase = true) }) {
            error("Email này đã được đăng ký")
        }
        val normJoin = joinStoreKey.trim().uppercase().replace(" ", "")
        val joined = if (normJoin.isNotBlank()) {
            storeKeys[normJoin] ?: error("Mã cửa hàng $normJoin không tồn tại")
        } else {
            null
        }
        val newUid = "uid_${UUID.randomUUID().toString().take(8)}"
        val cleanName = displayName.trim().ifBlank { email.substringBefore('@') }
        val targetStoreId = joined?.storeId ?: newUid
        val targetStoreName = joined?.storeName?.ifBlank { storeName.trim() }
            ?: storeName.trim().ifBlank { "Cửa hàng của $cleanName" }
        val finalKey = joined?.storeKey ?: "SM-${(++keyCounter).toString().padStart(6, '0')}"
        if (joined == null) {
            storeKeys[finalKey] = StoreKeyInfo(finalKey, targetStoreId, targetStoreName, newUid)
        }
        val profile = UserProfile(
            uid = newUid,
            email = email.trim(),
            displayName = cleanName,
            storeName = targetStoreName,
            storeId = targetStoreId,
            storeKey = finalKey,
            role = UserRole.MEMBER,
            active = true,
            createdAt = Instant.now(),
        )
        users.update { it + (newUid to profile) }
        profile
    }

    private val storeEvents = MutableStateFlow<List<StoreEvent>>(emptyList())

    override suspend fun publish(event: StoreEvent) {
        val finalEvent = if (event.id.isBlank()) event.copy(id = UUID.randomUUID().toString()) else event
        storeEvents.update { (listOf(finalEvent) + it).sortedByDescending { e -> e.createdAt } }
    }

    override fun observeRecent(limit: Int): Flow<List<StoreEvent>> =
        storeEvents.map { it.take(limit) }

    override suspend fun sendPasswordReset(email: String): Result<Unit> = Result.success(Unit)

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
