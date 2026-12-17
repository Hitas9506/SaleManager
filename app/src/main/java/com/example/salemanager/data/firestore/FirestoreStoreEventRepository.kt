package com.example.salemanager.data.firestore

import com.example.salemanager.core.StorePaths
import com.example.salemanager.domain.model.StoreEvent
import com.example.salemanager.domain.model.StoreEventType
import com.example.salemanager.domain.repo.StoreEventRepository
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.UUID
import javax.inject.Inject

class FirestoreStoreEventRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val paths: StorePaths,
) : StoreEventRepository {

    override suspend fun publish(event: StoreEvent) {
        val id = event.id.ifBlank { UUID.randomUUID().toString() }
        val payload = hashMapOf<String, Any>(
            "id" to id,
            "type" to event.type.name,
            "title" to event.title,
            "body" to event.body,
            "actorUid" to event.actorUid,
            "actorName" to event.actorName,
            "deviceId" to event.deviceId,
            "refId" to event.refId,
            "createdAt" to event.createdAt,
        )
        db.collection(paths.events).document(id).set(payload)
    }

    override fun observeRecent(limit: Int): Flow<List<StoreEvent>> = callbackFlow {
        val reg = db.collection(paths.events)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limit.toLong())
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    if (err.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        trySend(emptyList())
                        close()
                    } else {
                        close(err)
                    }
                    return@addSnapshotListener
                }
                if (snap != null) {
                    val list = snap.documents.mapNotNull { doc ->
                        val data = doc.data ?: return@mapNotNull null
                        val typeStr = data["type"] as? String ?: StoreEventType.OTHER.name
                        val type = runCatching { StoreEventType.valueOf(typeStr) }
                            .getOrDefault(StoreEventType.OTHER)
                        StoreEvent(
                            id = data["id"] as? String ?: doc.id,
                            type = type,
                            title = data["title"] as? String ?: "",
                            body = data["body"] as? String ?: "",
                            actorUid = data["actorUid"] as? String ?: "",
                            actorName = data["actorName"] as? String ?: "",
                            deviceId = data["deviceId"] as? String ?: "",
                            refId = data["refId"] as? String ?: "",
                            createdAt = (data["createdAt"] as? Number)?.toLong() ?: 0L,
                        )
                    }
                    trySend(list)
                }
            }
        awaitClose { reg.remove() }
    }
}
