package com.example.hitasshop.data.firestore

import com.example.hitasshop.core.StorePaths
import com.example.hitasshop.data.firestore.Mappers.toDetailsMap
import com.example.hitasshop.data.firestore.Mappers.toMap
import com.example.hitasshop.data.firestore.Mappers.toProfileMap
import com.example.hitasshop.data.firestore.Mappers.toTimestamp
import com.example.hitasshop.domain.Ledger
import com.example.hitasshop.domain.LedgerResult
import com.example.hitasshop.domain.PurchaseOutcome
import com.example.hitasshop.domain.SaleOutcome
import com.example.hitasshop.domain.model.Customer
import com.example.hitasshop.domain.model.PartyType
import com.example.hitasshop.domain.model.Payment
import com.example.hitasshop.domain.model.Product
import com.example.hitasshop.domain.model.PurchaseInvoice
import com.example.hitasshop.domain.model.SaleInvoice
import com.example.hitasshop.domain.model.Supplier
import com.example.hitasshop.domain.repo.COMMIT_ACK_TIMEOUT_MS
import com.example.hitasshop.domain.repo.CommitResult
import com.example.hitasshop.domain.repo.CostUpdate
import com.example.hitasshop.domain.repo.StockAdjustmentWrite
import com.example.hitasshop.domain.repo.SupplierCodeLink
import com.example.hitasshop.domain.repo.CustomerRepository
import com.example.hitasshop.domain.repo.PaymentRepository
import com.example.hitasshop.domain.repo.ProductRepository
import com.example.hitasshop.domain.repo.PurchaseRepository
import com.example.hitasshop.domain.repo.SaleRepository
import com.example.hitasshop.domain.repo.SupplierRepository
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.WriteBatch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import javax.inject.Inject

private fun <T> Query.observeSnapshots(mapper: (String, Map<String, Any?>) -> T): Flow<List<T>> =
    callbackFlow {
        val reg = addSnapshotListener { snap, err ->
            if (err != null) {
                close(err)
                return@addSnapshotListener
            }
            if (snap != null) {
                trySend(snap.documents.mapNotNull { doc -> doc.data?.let { mapper(doc.id, it) } })
            }
        }
        awaitClose { reg.remove() }
    }

private fun CollectionReference.docOrNew(id: String): DocumentReference =
    if (id.isBlank()) document() else document(id)

class FirestoreProductRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val paths: StorePaths,
) : ProductRepository {
    private val col get() = db.collection(paths.products)

    override fun observeAll(): Flow<List<Product>> = col.observeSnapshots(Mappers::toProduct)

    override suspend fun get(id: String): Product? {
        val snap = col.document(id).get().await()
        return snap.data?.let { Mappers.toProduct(snap.id, it) }
    }

    override suspend fun upsert(product: Product): String {
        val ref = col.docOrNew(product.id)
        ref.set(product.copy(id = ref.id).toMap()).await()
        return ref.id
    }

    override suspend fun updateDetails(product: Product) {
        require(product.id.isNotBlank()) { "Product id is required for updateDetails" }
        col.document(product.id).update(product.toDetailsMap()).await()
    }

    override suspend fun createMissing(products: List<Product>): Int {
        if (products.isEmpty()) return 0
        var totalAdded = 0
        for (chunk in products.chunked(400)) {
            val chunkAdded = db.runTransaction { tx ->
                val refs = chunk.map { p ->
                    require(p.id.isNotBlank()) { "Product id is required for createMissing" }
                    col.document(p.id) to p
                }
                val missing = refs.filter { (ref, _) -> !tx.get(ref).exists() }
                for ((ref, product) in missing) {
                    tx.set(ref, product.toMap())
                }
                missing.size
            }.await()
            totalAdded += chunkAdded
        }
        return totalAdded
    }

    override suspend fun updateCosts(updates: List<CostUpdate>) {
        if (updates.isEmpty()) return
        val batch = db.batch()
        for (u in updates) {
            batch.update(col.document(u.productId), "currentCost", u.cost.toMap())
        }
        batch.awaitCommit()
    }

    override suspend fun linkSupplierCode(productId: String, supplierId: String, code: String) {
        col.document(productId).update("supplierCodes.$supplierId", code).await()
    }

    override suspend fun adjustStock(productId: String, deltaBase: Long, deltaValue: Long, note: String) {
        val batch = db.batch()
        batch.update(
            col.document(productId),
            mapOf(
                "stockBase" to FieldValue.increment(deltaBase),
                "stockValue" to FieldValue.increment(deltaValue),
            ),
        )
        val movRef = db.collection(paths.movements).document()
        batch.set(
            movRef,
            Mappers.movementMap(
                productId = productId,
                type = "ADJUSTMENT",
                deltaBase = deltaBase,
                deltaValue = deltaValue,
                refId = movRef.id,
                note = note,
                createdAt = Instant.now(),
            ),
        )
        batch.awaitCommit()
    }

    override suspend fun applyPriceImport(updates: List<CostUpdate>, links: List<SupplierCodeLink>) {
        if (updates.isEmpty() && links.isEmpty()) return
        val batch = db.batch()
        updates.forEach { u ->
            batch.update(col.document(u.productId), "currentCost", u.cost.toMap())
        }
        links.forEach { l ->
            batch.update(col.document(l.productId), "supplierCodes.${l.supplierId}", l.code)
        }
        batch.awaitCommit()
    }

    override suspend fun applyStockImport(newProducts: List<Product>, adjustments: List<StockAdjustmentWrite>) {
        if (newProducts.isEmpty() && adjustments.isEmpty()) return
        val batch = db.batch()
        val now = Instant.now()
        newProducts.forEach { product ->
            val ref = col.docOrNew(product.id)
            batch.set(ref, product.copy(id = ref.id).toMap())
        }
        adjustments.forEach { adj ->
            batch.update(
                col.document(adj.productId),
                mapOf(
                    "stockBase" to FieldValue.increment(adj.deltaBase),
                    "stockValue" to FieldValue.increment(adj.deltaValue),
                ),
            )
            val movRef = db.collection(paths.movements).document()
            batch.set(
                movRef,
                Mappers.movementMap(
                    productId = adj.productId,
                    type = "ADJUSTMENT",
                    deltaBase = adj.deltaBase,
                    deltaValue = adj.deltaValue,
                    refId = movRef.id,
                    note = adj.note,
                    createdAt = now,
                ),
            )
        }
        batch.awaitCommit()
    }
}

class FirestoreCustomerRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val paths: StorePaths,
) : CustomerRepository {
    private val col get() = db.collection(paths.customers)

    override fun observeCustomers(): Flow<List<Customer>> = col.observeSnapshots(Mappers::toCustomer)

    override suspend fun getCustomer(id: String): Customer? {
        val snap = col.document(id).get().await()
        return snap.data?.let { Mappers.toCustomer(snap.id, it) }
    }

    override suspend fun upsert(c: Customer): String {
        val ref = col.docOrNew(c.id)
        ref.set(c.copy(id = ref.id).toMap()).await()
        return ref.id
    }

    override suspend fun updateProfile(c: Customer) {
        require(c.id.isNotBlank()) { "Customer id is required for updateProfile" }
        col.document(c.id).update(c.toProfileMap()).await()
    }
}

class FirestoreSupplierRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val paths: StorePaths,
) : SupplierRepository {
    private val col get() = db.collection(paths.suppliers)

    override fun observeSuppliers(): Flow<List<Supplier>> = col.observeSnapshots(Mappers::toSupplier)

    override suspend fun getSupplier(id: String): Supplier? {
        val snap = col.document(id).get().await()
        return snap.data?.let { Mappers.toSupplier(snap.id, it) }
    }

    override suspend fun upsert(s: Supplier): String {
        val ref = col.docOrNew(s.id)
        ref.set(s.copy(id = ref.id).toMap()).await()
        return ref.id
    }

    override suspend fun updateProfile(s: Supplier) {
        require(s.id.isNotBlank()) { "Supplier id is required for updateProfile" }
        col.document(s.id).update(s.toProfileMap()).await()
    }
}

class FirestoreSaleRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val paths: StorePaths,
) : SaleRepository {
    private val col get() = db.collection(paths.sales)

    override suspend fun commit(ok: SaleOutcome.Ok): CommitResult {
        val invoiceRef = col.document(ok.invoice.number)
        return db.commitIdempotentBatch(invoiceRef) { batch ->
            batch.set(invoiceRef, ok.invoice.toMap())
            ok.stockEffects.forEach { effect ->
                val productRef = db.collection(paths.products).document(effect.productId)
                batch.update(
                    productRef,
                    mapOf(
                        "stockBase" to FieldValue.increment(effect.deltaBase),
                        "stockValue" to FieldValue.increment(effect.deltaValue),
                    ),
                )
                batch.set(
                    db.collection(paths.movements).document("${ok.invoice.number}_${effect.productId}"),
                    Mappers.movementMap(effect.productId, "SALE", effect.deltaBase, effect.deltaValue, ok.invoice.number, "", ok.invoice.createdAt),
                )
            }
            ok.invoice.customerId?.let { cid ->
                if (ok.customerBalanceDelta != 0L) {
                    batch.update(
                        db.collection(paths.customers).document(cid),
                        "balance",
                        FieldValue.increment(ok.customerBalanceDelta),
                    )
                }
            }
        }
    }

    override suspend fun getSale(id: String): SaleInvoice? {
        val snap = col.document(id).get().await()
        return snap.data?.let { Mappers.toSaleInvoice(snap.id, it) }
    }

    override fun observeSalesBetween(from: Instant, to: Instant): Flow<List<SaleInvoice>> =
        col.whereGreaterThanOrEqualTo("createdAt", from.toTimestamp())
            .whereLessThan("createdAt", to.toTimestamp())
            .limit(1000)
            .observeSnapshots(Mappers::toSaleInvoice)
}

class FirestorePurchaseRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val paths: StorePaths,
) : PurchaseRepository {
    private val col get() = db.collection(paths.purchases)

    override suspend fun commit(ok: PurchaseOutcome.Ok): CommitResult {
        val invoiceRef = col.document(ok.invoice.number)
        return db.commitIdempotentBatch(invoiceRef) { batch ->
            batch.set(invoiceRef, ok.invoice.toMap())
            ok.stockEffects.forEach { effect ->
                val productRef = db.collection(paths.products).document(effect.productId)
                val updates = mutableMapOf<String, Any>(
                    "stockBase" to FieldValue.increment(effect.deltaBase),
                    "stockValue" to FieldValue.increment(effect.deltaValue),
                )
                effect.newCost?.let { updates["currentCost"] = it.toMap() }
                batch.update(productRef, updates)
                batch.set(
                    db.collection(paths.movements).document("${ok.invoice.number}_${effect.productId}"),
                    Mappers.movementMap(effect.productId, "PURCHASE", effect.deltaBase, effect.deltaValue, ok.invoice.number, "", ok.invoice.createdAt),
                )
            }
            if (ok.supplierBalanceDelta != 0L) {
                batch.update(
                    db.collection(paths.suppliers).document(ok.invoice.supplierId),
                    "balance",
                    FieldValue.increment(ok.supplierBalanceDelta),
                )
            }
        }
    }

    override fun observePurchasesBetween(from: Instant, to: Instant): Flow<List<PurchaseInvoice>> =
        col.whereGreaterThanOrEqualTo("createdAt", from.toTimestamp())
            .whereLessThan("createdAt", to.toTimestamp())
            .limit(1000)
            .observeSnapshots(Mappers::toPurchaseInvoice)
}

class FirestorePaymentRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val paths: StorePaths,
) : PaymentRepository {
    private val col get() = db.collection(paths.payments)

    override suspend fun record(
        type: PartyType,
        partyId: String,
        amount: Long,
        note: String,
        now: Instant,
        paymentId: String,
    ): LedgerResult {
        val partyCol = when (type) {
            PartyType.CUSTOMER -> paths.customers
            PartyType.SUPPLIER -> paths.suppliers
        }
        val payRef = if (paymentId.isBlank()) col.document() else col.document(paymentId)
        val partyRef = db.collection(partyCol).document(partyId)
        val snap = partyRef.get().await()
        val balance = (snap.data?.get("balance") as? Number)?.toLong() ?: 0L
        val cachedExists = if (paymentId.isNotBlank()) payRef.existsInCache() else false
        if (cachedExists) return LedgerResult.Ok(balance)

        val res = Ledger.pay(balance, amount)
        if (res is LedgerResult.Ok) {
            val payment = Payment(payRef.id, type, partyId, amount, note, now)
            val batch = db.batch()
            batch.set(payRef, payment.toMap())
            batch.update(partyRef, "balance", FieldValue.increment(-amount))
            try {
                withTimeoutOrNull(COMMIT_ACK_TIMEOUT_MS) {
                    batch.commit().await()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED && paymentId.isNotBlank()) {
                    if (payRef.existsOnServer()) {
                        val freshBalance = (partyRef.get().await().data?.get("balance") as? Number)?.toLong() ?: balance
                        return LedgerResult.Ok(freshBalance)
                    }
                }
                throw e
            }
        }
        return res
    }

    override fun observeFor(partyId: String): Flow<List<Payment>> =
        col.whereEqualTo("partyId", partyId).observeSnapshots(Mappers::toPayment)
}

private suspend fun DocumentReference.existsInCache(): Boolean = try {
    get(Source.CACHE).await().exists()
} catch (e: CancellationException) {
    throw e
} catch (_: Throwable) {
    false
}

private suspend fun DocumentReference.existsOnServer(): Boolean = try {
    get(Source.SERVER).await().exists()
} catch (e: CancellationException) {
    throw e
} catch (_: Throwable) {
    false
}

private suspend fun FirebaseFirestore.commitIdempotentBatch(
    docRef: DocumentReference,
    build: (WriteBatch) -> Unit,
): CommitResult {
    if (docRef.existsInCache()) return CommitResult.AlreadyCommitted
    val batch = batch()
    build(batch)
    return try {
        val acked = withTimeoutOrNull(COMMIT_ACK_TIMEOUT_MS) {
            batch.commit().await()
            true
        }
        if (acked == true) CommitResult.Committed else CommitResult.Queued
    } catch (e: CancellationException) {
        throw e
    } catch (e: FirebaseFirestoreException) {
        if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED && docRef.existsOnServer()) {
            CommitResult.AlreadyCommitted
        } else {
            CommitResult.Failed(e)
        }
    } catch (t: Throwable) {
        CommitResult.Failed(t)
    }
}

private suspend fun WriteBatch.awaitCommit() {
    commit().await()
}
