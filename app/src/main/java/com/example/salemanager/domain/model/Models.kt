package com.example.salemanager.domain.model

import java.time.Instant

enum class PriceTier { RETAIL, CONTRACTOR, WALK_IN }

enum class PriceKind { FIXED, MARKUP_BP }

enum class PartyType { CUSTOMER, SUPPLIER }

data class UnitDef(
    val id: String,
    val name: String,
    val factor: Long,
)

data class Cost(
    val unitId: String,
    val amount: Long,
)

data class PriceRule(
    val unitId: String,
    val tier: PriceTier,
    val kind: PriceKind,
    val value: Long,
)

data class Product(
    val id: String,
    val name: String,
    val category: String,
    val units: List<UnitDef>,
    val purchaseUnitId: String,
    val specs: Map<String, String> = emptyMap(),
    val stockBase: Long = 0,
    val stockValue: Long = 0,
    val currentCost: Cost? = null,
    val prices: List<PriceRule> = emptyList(),
    val supplierCodes: Map<String, String> = emptyMap(),
    val aliases: List<String> = emptyList(),
    val location: String = "",
    val imageKey: String = "",
    val locationImageKey: String = "",
)

data class Customer(
    val id: String,
    val name: String,
    val phone: String = "",
    val defaultTier: PriceTier = PriceTier.RETAIL,
    val balance: Long = 0,
)

data class Supplier(
    val id: String,
    val name: String,
    val phone: String = "",
    val balance: Long = 0,
    val importMapping: ColumnMapping? = null,
)

data class ColumnMapping(
    val headerRows: Int,
    val codeCol: Int,
    val nameCol: Int?,
    val priceCol: Int,
    val unitCol: Int?,
)

data class SaleLine(
    val productId: String,
    val productName: String,
    val unitId: String,
    val unitName: String,
    val factor: Long,
    val qtyBase: Long,
    val listPrice: Long,
    val unitPrice: Long,
    val lineTotal: Long,
    val costTotal: Long,
)

data class SaleInvoice(
    val id: String,
    val number: String,
    val customerId: String?,
    val customerName: String,
    val tier: PriceTier,
    val lines: List<SaleLine>,
    val total: Long,
    val paid: Long,
    val debt: Long,
    val createdAt: Instant,
)

data class PurchaseLine(
    val productId: String,
    val productName: String,
    val unitId: String,
    val unitName: String,
    val factor: Long,
    val qtyBase: Long,
    val unitCost: Long,
    val lineTotal: Long,
)

data class PurchaseInvoice(
    val id: String,
    val number: String,
    val supplierId: String,
    val supplierName: String,
    val lines: List<PurchaseLine>,
    val total: Long,
    val paid: Long,
    val debt: Long,
    val createdAt: Instant,
)

data class Payment(
    val id: String,
    val partyType: PartyType,
    val partyId: String,
    val amount: Long,
    val note: String,
    val createdAt: Instant,
)

enum class UserRole { ADMIN, MEMBER }

data class UserProfile(
    val uid: String,
    val email: String,
    val displayName: String = "",
    val storeName: String = "",
    val storeId: String = uid,
    val storeKey: String = "",
    val role: UserRole = UserRole.MEMBER,
    val active: Boolean = true,
    val createdAt: Instant = Instant.EPOCH,
)

enum class StoreEventType { SALE, CREDIT_SALE, PURCHASE, PAYMENT, OTHER }

data class StoreEvent(
    val id: String = "",
    val type: StoreEventType = StoreEventType.OTHER,
    val title: String = "",
    val body: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val deviceId: String = "",
    val refId: String = "",
    val createdAt: Long = 0L,
)

data class StoreKeyInfo(
    val storeKey: String,
    val storeId: String,
    val storeName: String,
    val ownerUid: String,
)
