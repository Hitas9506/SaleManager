package com.example.salemanager.data.firestore

import android.content.Context
import com.example.salemanager.domain.model.StoreKeyInfo
import com.example.salemanager.domain.model.UserProfile
import com.example.salemanager.domain.model.UserRole
import com.example.salemanager.domain.repo.UserAccountRepository
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
import java.time.Instant
import javax.inject.Inject

class FirestoreUserAccountRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
    @ApplicationContext private val context: Context,
) : UserAccountRepository {

    private val usersCol get() = db.collection("users")
    private val storeKeysCol get() = db.collection("store_keys")
    private val adminConfigDoc get() = db.collection("config").document("admin")

    override suspend fun getProfile(uid: String): UserProfile? {
        if (uid.isBlank()) return null
        val snap = usersCol.document(uid).get().await()
        val data = snap.data ?: return null
        return toUserProfile(snap.id, data)
    }

    override suspend fun lookupStoreKey(storeKey: String): StoreKeyInfo? {
        val normalized = normalizeStoreKey(storeKey)
        if (normalized.isBlank()) return null
        val snap = storeKeysCol.document(normalized).get().await()
        val data = snap.data ?: return null
        val storeId = (data["storeId"] as? String).orEmpty()
        if (storeId.isBlank()) return null
        return StoreKeyInfo(
            storeKey = normalized,
            storeId = storeId,
            storeName = (data["storeName"] as? String).orEmpty(),
            ownerUid = (data["ownerUid"] as? String).orEmpty(),
        )
    }

    override suspend fun ensureStoreKey(profile: UserProfile): UserProfile {
        if (profile.storeKey.isNotBlank()) return profile
        val generated = generateUniqueStoreKey()
        val now = Instant.now()
        val batch = db.batch()
        batch.set(
            storeKeysCol.document(generated),
            mapOf(
                "storeKey" to generated,
                "storeId" to profile.storeId,
                "storeName" to profile.storeName,
                "ownerUid" to profile.uid,
                "createdAt" to Timestamp(now.epochSecond, now.nano),
            ),
        )
        batch.update(usersCol.document(profile.uid), "storeKey", generated)
        batch.commit().await()
        return profile.copy(storeKey = generated)
    }

    override suspend fun createOrClaimProfile(
        uid: String,
        email: String,
        displayName: String,
        storeName: String,
        joinStoreKey: String,
    ): UserProfile {
        val existing = getProfile(uid)
        if (existing != null) return ensureStoreKey(existing)

        val normalizedJoin = normalizeStoreKey(joinStoreKey)
        val joinedStore = if (normalizedJoin.isNotBlank()) {
            lookupStoreKey(normalizedJoin)
                ?: error("Mã cửa hàng $normalizedJoin không tồn tại. Vui lòng kiểm tra lại.")
        } else {
            null
        }

        val adminSnap = adminConfigDoc.get().await()
        val claimAdmin = joinedStore == null && !adminSnap.exists()
        val role = if (claimAdmin) UserRole.ADMIN else UserRole.MEMBER
        val now = Instant.now()
        val cleanName = displayName.trim().ifBlank { email.substringBefore('@') }
        val targetStoreId = joinedStore?.storeId ?: uid
        val targetStoreName = joinedStore?.storeName?.ifBlank { storeName.trim() }
            ?: storeName.trim().ifBlank { "Cửa hàng của $cleanName" }
        val finalStoreKey = joinedStore?.storeKey ?: generateUniqueStoreKey()

        val profile = UserProfile(
            uid = uid,
            email = email.trim(),
            displayName = cleanName,
            storeName = targetStoreName,
            storeId = targetStoreId,
            storeKey = finalStoreKey,
            role = role,
            active = true,
            createdAt = now,
        )

        val batch = db.batch()
        if (claimAdmin) {
            batch.set(
                adminConfigDoc,
                mapOf(
                    "adminUid" to uid,
                    "email" to profile.email,
                    "createdAt" to Timestamp(now.epochSecond, now.nano),
                ),
            )
        }
        if (joinedStore == null) {
            batch.set(
                storeKeysCol.document(finalStoreKey),
                mapOf(
                    "storeKey" to finalStoreKey,
                    "storeId" to targetStoreId,
                    "storeName" to targetStoreName,
                    "ownerUid" to uid,
                    "createdAt" to Timestamp(now.epochSecond, now.nano),
                ),
            )
        }
        batch.set(usersCol.document(uid), profile.toMap())
        val memberMap = mutableMapOf<String, Any>(
            "uid" to uid,
            "email" to profile.email,
            "role" to if (joinedStore == null) "OWNER" else "MEMBER",
            "createdAt" to Timestamp(now.epochSecond, now.nano),
        )
        if (joinedStore != null) {
            memberMap["joinedViaKey"] = joinedStore.storeKey
        }
        batch.set(
            db.collection("stores").document(targetStoreId).collection("members").document(uid),
            memberMap,
        )
        batch.commit().await()
        return profile
    }

    override fun observeAllUsers(): Flow<List<UserProfile>> = callbackFlow {
        val reg = usersCol.addSnapshotListener { snap, err ->
            if (err != null) {
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snap?.documents.orEmpty().mapNotNull { doc ->
                doc.data?.let { toUserProfile(doc.id, it) }
            }
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    override suspend fun setUserActive(uid: String, active: Boolean) {
        if (uid.isBlank()) return
        usersCol.document(uid).update("active", active).await()
    }

    override suspend fun updateUserInfo(uid: String, displayName: String, storeName: String) {
        if (uid.isBlank()) return
        val cleanName = displayName.trim()
        val cleanStore = storeName.trim()
        usersCol.document(uid).update(
            mapOf(
                "displayName" to cleanName,
                "storeName" to cleanStore,
            ),
        ).await()
        val current = getProfile(uid)
        if (current != null && current.storeKey.isNotBlank() && current.storeId == uid) {
            runCatching {
                storeKeysCol.document(current.storeKey).update("storeName", cleanStore).await()
            }
        }
    }

    override suspend fun deleteUserProfile(uid: String, storeId: String) {
        if (uid.isBlank()) return
        val batch = db.batch()
        batch.delete(usersCol.document(uid))
        if (storeId.isNotBlank()) {
            batch.delete(db.collection("stores").document(storeId).collection("members").document(uid))
        }
        batch.commit().await()
    }

    override suspend fun createMemberAccount(
        email: String,
        password: String,
        displayName: String,
        storeName: String,
        joinStoreKey: String,
    ): Result<UserProfile> = runCatching {
        val normalizedJoin = normalizeStoreKey(joinStoreKey)
        val joinedStore = if (normalizedJoin.isNotBlank()) {
            lookupStoreKey(normalizedJoin)
                ?: error("Mã cửa hàng $normalizedJoin không tồn tại. Vui lòng kiểm tra lại.")
        } else {
            null
        }

        val secondaryApp = getOrCreateSecondaryApp()
        val secondaryAuth = FirebaseAuth.getInstance(secondaryApp)
        try {
            val authResult = secondaryAuth.createUserWithEmailAndPassword(email.trim(), password).await()
            val newUid = authResult.user?.uid ?: error("Không lấy được mã tài khoản mới")
            val now = Instant.now()
            val cleanName = displayName.trim().ifBlank { email.substringBefore('@') }
            val targetStoreId = joinedStore?.storeId ?: newUid
            val targetStoreName = joinedStore?.storeName?.ifBlank { storeName.trim() }
                ?: storeName.trim().ifBlank { "Cửa hàng của $cleanName" }
            val finalStoreKey = joinedStore?.storeKey ?: generateUniqueStoreKey()

            val profile = UserProfile(
                uid = newUid,
                email = email.trim(),
                displayName = cleanName,
                storeName = targetStoreName,
                storeId = targetStoreId,
                storeKey = finalStoreKey,
                role = UserRole.MEMBER,
                active = true,
                createdAt = now,
            )
            val batch = db.batch()
            if (joinedStore == null) {
                batch.set(
                    storeKeysCol.document(finalStoreKey),
                    mapOf(
                        "storeKey" to finalStoreKey,
                        "storeId" to targetStoreId,
                        "storeName" to targetStoreName,
                        "ownerUid" to newUid,
                        "createdAt" to Timestamp(now.epochSecond, now.nano),
                    ),
                )
            }
            batch.set(usersCol.document(newUid), profile.toMap())
            val memberMap = mutableMapOf<String, Any>(
                "uid" to newUid,
                "email" to profile.email,
                "role" to if (joinedStore == null) "OWNER" else "MEMBER",
                "createdAt" to Timestamp(now.epochSecond, now.nano),
            )
            if (joinedStore != null) {
                memberMap["joinedViaKey"] = joinedStore.storeKey
            }
            batch.set(
                db.collection("stores").document(targetStoreId).collection("members").document(newUid),
                memberMap,
            )
            batch.commit().await()
            profile
        } finally {
            secondaryAuth.signOut()
        }
    }

    override suspend fun sendPasswordReset(email: String): Result<Unit> = runCatching {
        auth.sendPasswordResetEmail(email.trim()).await()
        Unit
    }

    private suspend fun generateUniqueStoreKey(): String {
        repeat(6) {
            val candidate = randomStoreKey()
            val exists = storeKeysCol.document(candidate).get().await().exists()
            if (!exists) return candidate
        }
        return randomStoreKey()
    }

    private fun randomStoreKey(): String {
        val sb = StringBuilder("SM-")
        repeat(6) {
            sb.append(KEY_ALPHABET[random.nextInt(KEY_ALPHABET.length)])
        }
        return sb.toString()
    }

    private fun getOrCreateSecondaryApp(): FirebaseApp {
        val existing = FirebaseApp.getApps(context).firstOrNull { it.name == SECONDARY_APP_NAME }
        if (existing != null) return existing
        val defaultApp = FirebaseApp.getInstance()
        return FirebaseApp.initializeApp(context, defaultApp.options, SECONDARY_APP_NAME)
    }

    private fun UserProfile.toMap(): Map<String, Any> = mapOf(
        "uid" to uid,
        "email" to email,
        "displayName" to displayName,
        "storeName" to storeName,
        "storeId" to storeId,
        "storeKey" to storeKey,
        "role" to role.name,
        "active" to active,
        "createdAt" to Timestamp(createdAt.epochSecond, createdAt.nano),
    )

    private fun toUserProfile(id: String, data: Map<String, Any>): UserProfile {
        val roleStr = (data["role"] as? String).orEmpty()
        val role = if (roleStr.equals("ADMIN", ignoreCase = true)) UserRole.ADMIN else UserRole.MEMBER
        val ts = data["createdAt"] as? Timestamp
        val createdAt = ts?.let { Instant.ofEpochSecond(it.seconds, it.nanoseconds.toLong()) } ?: Instant.EPOCH
        return UserProfile(
            uid = (data["uid"] as? String)?.ifBlank { id } ?: id,
            email = (data["email"] as? String).orEmpty(),
            displayName = (data["displayName"] as? String).orEmpty(),
            storeName = (data["storeName"] as? String).orEmpty(),
            storeId = (data["storeId"] as? String)?.ifBlank { id } ?: id,
            storeKey = (data["storeKey"] as? String).orEmpty(),
            role = role,
            active = (data["active"] as? Boolean) ?: true,
            createdAt = createdAt,
        )
    }

    companion object {
        private const val SECONDARY_APP_NAME = "sale_manager_admin_creator"
        private const val KEY_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
        private val random = SecureRandom()

        fun normalizeStoreKey(raw: String): String =
            raw.trim().uppercase().replace(" ", "")
    }
}
