package com.example.salemanager.feature.auth

import android.content.Context
import com.example.salemanager.domain.model.UserProfile
import com.example.salemanager.domain.model.UserRole
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import javax.inject.Inject

interface AuthSessionCache {
    fun isRemembered(): Boolean
    fun setRemembered(remember: Boolean)
    fun saveProfile(profile: UserProfile)
    fun loadProfile(uid: String): UserProfile?
    fun clearProfile()
}

class InMemoryAuthSessionCache(
    private var remembered: Boolean = true,
) : AuthSessionCache {
    private var cached: UserProfile? = null

    override fun isRemembered(): Boolean = remembered

    override fun setRemembered(remember: Boolean) {
        remembered = remember
        if (!remember) cached = null
    }

    override fun saveProfile(profile: UserProfile) {
        if (remembered) cached = profile
    }

    override fun loadProfile(uid: String): UserProfile? =
        if (remembered && cached?.uid == uid) cached else null

    override fun clearProfile() {
        cached = null
    }
}

class PrefsAuthSessionCache @Inject constructor(
    @ApplicationContext private val context: Context,
) : AuthSessionCache {
    private val prefs get() = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun isRemembered(): Boolean = prefs.getBoolean(KEY_REMEMBERED, true)

    override fun setRemembered(remember: Boolean) {
        prefs.edit().putBoolean(KEY_REMEMBERED, remember).apply()
        if (!remember) clearProfile()
    }

    override fun saveProfile(profile: UserProfile) {
        if (!isRemembered()) return
        prefs.edit()
            .putString(KEY_UID, profile.uid)
            .putString(KEY_EMAIL, profile.email)
            .putString(KEY_DISPLAY_NAME, profile.displayName)
            .putString(KEY_STORE_NAME, profile.storeName)
            .putString(KEY_STORE_ID, profile.storeId)
            .putString(KEY_STORE_KEY, profile.storeKey)
            .putString(KEY_ROLE, profile.role.name)
            .putBoolean(KEY_ACTIVE, profile.active)
            .putLong(KEY_CREATED_EPOCH, profile.createdAt.epochSecond)
            .apply()
    }

    override fun loadProfile(uid: String): UserProfile? {
        if (!isRemembered()) return null
        val savedUid = prefs.getString(KEY_UID, null) ?: return null
        if (savedUid != uid) return null
        val role = if (prefs.getString(KEY_ROLE, "") == UserRole.ADMIN.name) UserRole.ADMIN else UserRole.MEMBER
        return UserProfile(
            uid = savedUid,
            email = prefs.getString(KEY_EMAIL, "").orEmpty(),
            displayName = prefs.getString(KEY_DISPLAY_NAME, "").orEmpty(),
            storeName = prefs.getString(KEY_STORE_NAME, "").orEmpty(),
            storeId = prefs.getString(KEY_STORE_ID, savedUid).orEmpty().ifBlank { savedUid },
            storeKey = prefs.getString(KEY_STORE_KEY, "").orEmpty(),
            role = role,
            active = prefs.getBoolean(KEY_ACTIVE, true),
            createdAt = Instant.ofEpochSecond(prefs.getLong(KEY_CREATED_EPOCH, 0L)),
        )
    }

    override fun clearProfile() {
        prefs.edit()
            .remove(KEY_UID)
            .remove(KEY_EMAIL)
            .remove(KEY_DISPLAY_NAME)
            .remove(KEY_STORE_NAME)
            .remove(KEY_STORE_ID)
            .remove(KEY_STORE_KEY)
            .remove(KEY_ROLE)
            .remove(KEY_ACTIVE)
            .remove(KEY_CREATED_EPOCH)
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "sale_manager_auth_session"
        const val KEY_REMEMBERED = "remember_session"
        const val KEY_UID = "uid"
        const val KEY_EMAIL = "email"
        const val KEY_DISPLAY_NAME = "display_name"
        const val KEY_STORE_NAME = "store_name"
        const val KEY_STORE_ID = "store_id"
        const val KEY_STORE_KEY = "store_key"
        const val KEY_ROLE = "role"
        const val KEY_ACTIVE = "active"
        const val KEY_CREATED_EPOCH = "created_epoch"
    }
}

object RememberedEmailPrefs {
    private const val PREFS = "sale_manager_remembered_email"
    private const val KEY_EMAIL = "email"

    fun load(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_EMAIL, "").orEmpty()

    fun save(context: Context, email: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_EMAIL, email.trim())
            .apply()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_EMAIL)
            .apply()
    }
}
