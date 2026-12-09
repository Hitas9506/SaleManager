package com.example.hitasshop.feature.auth

import android.content.Context

data class QuickFill(val label: String, val email: String, val password: String)

object QuickFillAccounts {
    fun from(email: String, password: String, label: String = "Gia đình"): List<QuickFill> {
        val trimmedEmail = email.trim()
        if (trimmedEmail.isEmpty() || password.isEmpty()) return emptyList()
        return listOf(QuickFill(label = label, email = trimmedEmail, password = password))
    }

    fun resolve(
        savedEmail: String,
        savedPassword: String,
        buildEmail: String,
        buildPassword: String,
        label: String = "Gia đình",
    ): QuickFill? {
        from(savedEmail, savedPassword, label).firstOrNull()?.let { return it }
        return from(buildEmail, buildPassword, label).firstOrNull()
    }
}

object FamilyCredentialPrefs {
    private const val PREFS_NAME = "family_quick_login"
    private const val KEY_EMAIL = "email"
    private const val KEY_PASSWORD = "password"

    fun load(context: Context): QuickFill? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val email = prefs.getString(KEY_EMAIL, "").orEmpty()
        val password = prefs.getString(KEY_PASSWORD, "").orEmpty()
        return QuickFillAccounts.from(email, password).firstOrNull()
    }

    fun save(context: Context, email: String, password: String) {
        val trimmed = email.trim()
        if (trimmed.isEmpty() || password.isEmpty()) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_EMAIL, trimmed)
            .putString(KEY_PASSWORD, password)
            .apply()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }
}
