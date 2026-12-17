package com.example.salemanager.data.firestore

import com.example.salemanager.core.StorePaths
import com.example.salemanager.data.firestore.Mappers.toMap
import com.example.salemanager.domain.import.ImportCommitResult
import com.example.salemanager.domain.import.MatchKey
import com.example.salemanager.domain.import.PriceChange
import com.example.salemanager.domain.import.StockPlan
import com.example.salemanager.domain.model.ColumnMapping
import com.example.salemanager.domain.repo.ImportRepository
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.time.Instant
import javax.inject.Inject

class FirestoreImportRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val paths: StorePaths,
) : ImportRepository {

    override suspend fun applyPriceImport(
        supplierId: String,
        mapping: ColumnMapping,
        approved: List<PriceChange>,
    ): ImportCommitResult {
        if (approved.isEmpty()) return ImportCommitResult.Applied(0)
        return try {
            val batch = db.batch()
            approved.forEach { change ->
                val prodRef = db.collection(paths.products).document(change.product.id)
                val fields = mutableMapOf<String, Any?>(
                    "currentCost" to change.newCost.toMap(),
                )
                if (change.matchedBy == MatchKey.NAME) {
                    fields["supplierCodes.$supplierId"] = change.row.code
                }
                batch.update(prodRef, fields)
            }
            val mappingMap = mapOf(
                "headerRows" to mapping.headerRows,
                "codeCol" to mapping.codeCol,
                "nameCol" to mapping.nameCol,
                "priceCol" to mapping.priceCol,
                "unitCol" to mapping.unitCol,
            )
            batch.update(db.collection(paths.suppliers).document(supplierId), "importMapping", mappingMap)
            batch.commit().await()
            ImportCommitResult.Applied(approved.size)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            ImportCommitResult.Failed(t)
        }
    }

    override suspend fun applyStockImport(importId: String, plan: StockPlan): ImportCommitResult {
        val total = plan.newProducts.size + plan.adjustments.size
        if (total == 0) return ImportCommitResult.Applied(0)
        val firstRowNum = plan.newProducts.firstOrNull()?.row?.rowNumber
            ?: plan.adjustments.first().row.rowNumber
        val firstMovRef = db.collection(paths.movements).document("imp-$importId-$firstRowNum")

        return try {
            if (firstMovRef.existsInCache()) return ImportCommitResult.Applied(0)
            val batch = db.batch()
            val now = Instant.now()
            plan.newProducts.forEach { entry ->
                val prodId = entry.product.id.ifBlank { "imp-$importId-new-${entry.row.rowNumber}" }
                val prodRef = db.collection(paths.products).document(prodId)
                batch.set(prodRef, entry.product.copy(id = prodId).toMap())
                val movRef = db.collection(paths.movements).document("imp-$importId-${entry.row.rowNumber}")
                batch.set(
                    movRef,
                    Mappers.movementMap(
                        productId = prodId,
                        type = "ADJUSTMENT",
                        deltaBase = entry.product.stockBase,
                        deltaValue = entry.product.stockValue,
                        refId = importId,
                        note = "Nạp tồn ban đầu",
                        createdAt = now,
                    ),
                )
            }
            plan.adjustments.forEach { adj ->
                val prodRef = db.collection(paths.products).document(adj.productId)
                batch.update(
                    prodRef,
                    mapOf(
                        "stockBase" to FieldValue.increment(adj.deltaBase),
                        "stockValue" to FieldValue.increment(adj.deltaValue),
                    ),
                )
                val movRef = db.collection(paths.movements).document("imp-$importId-${adj.row.rowNumber}")
                batch.set(
                    movRef,
                    Mappers.movementMap(
                        productId = adj.productId,
                        type = "ADJUSTMENT",
                        deltaBase = adj.deltaBase,
                        deltaValue = adj.deltaValue,
                        refId = importId,
                        note = "Nạp tồn ban đầu",
                        createdAt = now,
                    ),
                )
            }
            batch.commit().await()
            ImportCommitResult.Applied(total)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED && firstMovRef.existsOnServer()) {
                ImportCommitResult.Applied(0)
            } else {
                ImportCommitResult.Failed(e)
            }
        } catch (t: Throwable) {
            ImportCommitResult.Failed(t)
        }
    }

    private suspend fun DocumentReference.existsInCache(): Boolean = try {
        get(Source.CACHE).await().exists()
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: Throwable) {
        false
    }

    private suspend fun DocumentReference.existsOnServer(): Boolean = try {
        get(Source.SERVER).await().exists()
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: Throwable) {
        false
    }
}
