package com.example.salemanager.data.firestore

import com.example.salemanager.domain.model.ColumnMapping
import com.example.salemanager.domain.model.Cost
import com.example.salemanager.domain.model.Customer
import com.example.salemanager.domain.model.PartyType
import com.example.salemanager.domain.model.Payment
import com.example.salemanager.domain.model.PriceKind
import com.example.salemanager.domain.model.PriceRule
import com.example.salemanager.domain.model.PriceTier
import com.example.salemanager.domain.model.Product
import com.example.salemanager.domain.model.PurchaseInvoice
import com.example.salemanager.domain.model.PurchaseLine
import com.example.salemanager.domain.model.SaleInvoice
import com.example.salemanager.domain.model.SaleLine
import com.example.salemanager.domain.model.Supplier
import com.example.salemanager.domain.model.UnitDef
import com.google.firebase.Timestamp
import java.time.Instant

internal object Mappers {
    private const val SCHEMA_VERSION = 1

    fun Timestamp.toInstant(): Instant = Instant.ofEpochSecond(seconds, nanoseconds.toLong())
    fun Instant.toTimestamp(): Timestamp = Timestamp(epochSecond, nano)

    private fun Map<String, Any?>.str(key: String, default: String = ""): String =
        this[key] as? String ?: default

    private fun Map<String, Any?>.long(key: String, default: Long = 0L): Long =
        (this[key] as? Number)?.toLong() ?: default

    private fun Map<String, Any?>.int(key: String, default: Int = 0): Int =
        (this[key] as? Number)?.toInt() ?: default

    private fun Map<String, Any?>.instant(key: String): Instant =
        (this[key] as? Timestamp)?.toInstant() ?: Instant.EPOCH

    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any?>.mapList(key: String): List<Map<String, Any?>> =
        (this[key] as? List<*>)?.mapNotNull { it as? Map<String, Any?> } ?: emptyList()

    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any?>.strMap(key: String): Map<String, String> =
        (this[key] as? Map<*, *>)?.entries
            ?.mapNotNull { (k, v) -> (k as? String)?.let { ks -> (v as? String)?.let { vs -> ks to vs } } }
            ?.toMap()
            ?: emptyMap()

    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any?>.strList(key: String): List<String> =
        (this[key] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

    private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
        name?.let { runCatching { enumValueOf<E>(it) }.getOrNull() } ?: default

    fun Cost.toMap(): Map<String, Any?> = mapOf("unitId" to unitId, "amount" to amount)

    private fun Map<String, Any?>.toCost(): Cost = Cost(str("unitId"), long("amount"))

    fun Product.toDetailsMap(): Map<String, Any?> = mapOf(
        "schemaVersion" to SCHEMA_VERSION,
        "name" to name,
        "category" to category,
        "units" to units.map { mapOf("id" to it.id, "name" to it.name, "factor" to it.factor) },
        "purchaseUnitId" to purchaseUnitId,
        "specs" to specs,
        "location" to location,
        "imageKey" to imageKey,
        "locationImageKey" to locationImageKey,
        "prices" to prices.map {
            mapOf("unitId" to it.unitId, "tier" to it.tier.name, "kind" to it.kind.name, "value" to it.value)
        },
    )

    fun Product.toMap(): Map<String, Any?> = toDetailsMap() + mapOf(
        "stockBase" to stockBase,
        "stockValue" to stockValue,
        "currentCost" to currentCost?.toMap(),
        "supplierCodes" to supplierCodes,
        "aliases" to aliases,
    )

    @Suppress("UNCHECKED_CAST")
    fun toProduct(id: String, data: Map<String, Any?>): Product = Product(
        id = id,
        name = data.str("name"),
        category = data.str("category"),
        units = data.mapList("units").map { UnitDef(it.str("id"), it.str("name"), it.long("factor", 1L)) },
        purchaseUnitId = data.str("purchaseUnitId"),
        specs = data.strMap("specs"),
        stockBase = data.long("stockBase"),
        stockValue = data.long("stockValue"),
        currentCost = (data["currentCost"] as? Map<String, Any?>)?.toCost(),
        prices = data.mapList("prices").map {
            PriceRule(
                unitId = it.str("unitId"),
                tier = enumOr(it["tier"] as? String, PriceTier.RETAIL),
                kind = enumOr(it["kind"] as? String, PriceKind.FIXED),
                value = it.long("value"),
            )
        },
        supplierCodes = data.strMap("supplierCodes"),
        aliases = data.strList("aliases"),
        location = data.str("location"),
        imageKey = data.str("imageKey"),
        locationImageKey = data.str("locationImageKey"),
    )

    fun Customer.toProfileMap(): Map<String, Any?> = mapOf(
        "schemaVersion" to SCHEMA_VERSION,
        "name" to name,
        "phone" to phone,
        "defaultTier" to defaultTier.name,
    )

    fun Customer.toMap(): Map<String, Any?> = toProfileMap() + mapOf(
        "balance" to balance,
    )

    fun toCustomer(id: String, data: Map<String, Any?>): Customer = Customer(
        id = id,
        name = data.str("name"),
        phone = data.str("phone"),
        defaultTier = enumOr(data["defaultTier"] as? String, PriceTier.RETAIL),
        balance = data.long("balance"),
    )

    fun Supplier.toProfileMap(): Map<String, Any?> = mapOf(
        "schemaVersion" to SCHEMA_VERSION,
        "name" to name,
        "phone" to phone,
    )

    fun Supplier.toMap(): Map<String, Any?> = toProfileMap() + mapOf(
        "balance" to balance,
        "importMapping" to importMapping?.let {
            mapOf(
                "headerRows" to it.headerRows,
                "codeCol" to it.codeCol,
                "nameCol" to it.nameCol,
                "priceCol" to it.priceCol,
                "unitCol" to it.unitCol,
            )
        },
    )

    @Suppress("UNCHECKED_CAST")
    fun toSupplier(id: String, data: Map<String, Any?>): Supplier {
        val mapping = (data["importMapping"] as? Map<String, Any?>)?.let {
            ColumnMapping(
                headerRows = it.int("headerRows"),
                codeCol = it.int("codeCol"),
                nameCol = (it["nameCol"] as? Number)?.toInt(),
                priceCol = it.int("priceCol"),
                unitCol = (it["unitCol"] as? Number)?.toInt(),
            )
        }
        return Supplier(
            id = id,
            name = data.str("name"),
            phone = data.str("phone"),
            balance = data.long("balance"),
            importMapping = mapping,
        )
    }

    fun SaleInvoice.toMap(): Map<String, Any?> = mapOf(
        "schemaVersion" to SCHEMA_VERSION,
        "number" to number,
        "customerId" to customerId,
        "customerName" to customerName,
        "tier" to tier.name,
        "lines" to lines.map {
            mapOf(
                "productId" to it.productId,
                "productName" to it.productName,
                "unitId" to it.unitId,
                "unitName" to it.unitName,
                "factor" to it.factor,
                "qtyBase" to it.qtyBase,
                "listPrice" to it.listPrice,
                "unitPrice" to it.unitPrice,
                "lineTotal" to it.lineTotal,
                "costTotal" to it.costTotal,
            )
        },
        "total" to total,
        "paid" to paid,
        "debt" to debt,
        "createdAt" to createdAt.toTimestamp(),
    )

    fun toSaleInvoice(id: String, data: Map<String, Any?>): SaleInvoice = SaleInvoice(
        id = id,
        number = data.str("number", id),
        customerId = data["customerId"] as? String,
        customerName = data.str("customerName", "Khách lẻ"),
        tier = enumOr(data["tier"] as? String, PriceTier.RETAIL),
        lines = data.mapList("lines").map {
            SaleLine(
                productId = it.str("productId"),
                productName = it.str("productName"),
                unitId = it.str("unitId"),
                unitName = it.str("unitName"),
                factor = it.long("factor", 1L),
                qtyBase = it.long("qtyBase"),
                listPrice = it.long("listPrice"),
                unitPrice = it.long("unitPrice"),
                lineTotal = it.long("lineTotal"),
                costTotal = it.long("costTotal"),
            )
        },
        total = data.long("total"),
        paid = data.long("paid"),
        debt = data.long("debt"),
        createdAt = data.instant("createdAt"),
    )

    fun PurchaseInvoice.toMap(): Map<String, Any?> = mapOf(
        "schemaVersion" to SCHEMA_VERSION,
        "number" to number,
        "supplierId" to supplierId,
        "supplierName" to supplierName,
        "lines" to lines.map {
            mapOf(
                "productId" to it.productId,
                "productName" to it.productName,
                "unitId" to it.unitId,
                "unitName" to it.unitName,
                "factor" to it.factor,
                "qtyBase" to it.qtyBase,
                "unitCost" to it.unitCost,
                "lineTotal" to it.lineTotal,
            )
        },
        "total" to total,
        "paid" to paid,
        "debt" to debt,
        "createdAt" to createdAt.toTimestamp(),
    )

    fun toPurchaseInvoice(id: String, data: Map<String, Any?>): PurchaseInvoice = PurchaseInvoice(
        id = id,
        number = data.str("number", id),
        supplierId = data.str("supplierId"),
        supplierName = data.str("supplierName"),
        lines = data.mapList("lines").map {
            PurchaseLine(
                productId = it.str("productId"),
                productName = it.str("productName"),
                unitId = it.str("unitId"),
                unitName = it.str("unitName"),
                factor = it.long("factor", 1L),
                qtyBase = it.long("qtyBase"),
                unitCost = it.long("unitCost"),
                lineTotal = it.long("lineTotal"),
            )
        },
        total = data.long("total"),
        paid = data.long("paid"),
        debt = data.long("debt"),
        createdAt = data.instant("createdAt"),
    )

    fun Payment.toMap(): Map<String, Any?> = mapOf(
        "schemaVersion" to SCHEMA_VERSION,
        "partyType" to partyType.name,
        "partyId" to partyId,
        "amount" to amount,
        "note" to note,
        "createdAt" to createdAt.toTimestamp(),
    )

    fun toPayment(id: String, data: Map<String, Any?>): Payment = Payment(
        id = id,
        partyType = enumOr(data["partyType"] as? String, PartyType.CUSTOMER),
        partyId = data.str("partyId"),
        amount = data.long("amount"),
        note = data.str("note"),
        createdAt = data.instant("createdAt"),
    )

    fun movementMap(
        productId: String,
        type: String,
        deltaBase: Long,
        deltaValue: Long,
        refId: String,
        note: String,
        createdAt: Instant,
    ): Map<String, Any?> = mapOf(
        "schemaVersion" to SCHEMA_VERSION,
        "productId" to productId,
        "type" to type,
        "deltaBase" to deltaBase,
        "deltaValue" to deltaValue,
        "refId" to refId,
        "note" to note,
        "createdAt" to createdAt.toTimestamp(),
    )
}
