package com.example.salemanager.feature.common

import android.content.Context

/**
 * Stores locally hidden item IDs for immutable ledger collections (sales invoices,
 * payment history) where Firestore security rules forbid hard deletes (`allow delete: if false`).
 */
object HiddenItemsPrefs {
    private const val PREFS = "hitas_hidden_items"
    const val KEY_INVOICES = "hidden_invoices"
    const val KEY_PAYMENTS = "hidden_payments"
    const val KEY_CUSTOMERS = "hidden_customers"

    fun load(context: Context, key: String): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(key, emptySet())
            ?.toSet()
            .orEmpty()

    fun hide(context: Context, key: String, id: String): Set<String> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val next = (prefs.getStringSet(key, emptySet()) ?: emptySet()).toMutableSet()
        next.add(id)
        prefs.edit().putStringSet(key, next).apply()
        return next
    }

    fun unhide(context: Context, key: String, id: String): Set<String> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val next = (prefs.getStringSet(key, emptySet()) ?: emptySet()).toMutableSet()
        next.remove(id)
        prefs.edit().putStringSet(key, next).apply()
        return next
    }
}
