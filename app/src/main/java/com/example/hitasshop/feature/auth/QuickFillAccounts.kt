package com.example.hitasshop.feature.auth

data class QuickFill(val label: String, val email: String, val password: String)

object QuickFillAccounts {
    fun from(debug: Boolean, email: String, password: String): List<QuickFill> {
        if (!debug) return emptyList()
        val trimmedEmail = email.trim()
        if (trimmedEmail.isEmpty() || password.isEmpty()) return emptyList()
        return listOf(QuickFill(label = "Demo", email = trimmedEmail, password = password))
    }
}
