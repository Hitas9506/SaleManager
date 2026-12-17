package com.example.salemanager.core

class StorePaths(private val storeIdProvider: () -> String) {
    constructor(storeId: String) : this({ storeId })

    val storeId: String get() = storeIdProvider()
    private val root: String get() = "stores/$storeId"
    val products: String get() = "$root/products"
    val customers: String get() = "$root/customers"
    val suppliers: String get() = "$root/suppliers"
    val sales: String get() = "$root/sales"
    val purchases: String get() = "$root/purchases"
    val payments: String get() = "$root/payments"
    val movements: String get() = "$root/movements"
    val members: String get() = "$root/members"
    val events: String get() = "$root/events"
}
