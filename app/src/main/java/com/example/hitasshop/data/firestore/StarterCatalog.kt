package com.example.hitasshop.data.firestore

import com.example.hitasshop.domain.model.PriceKind
import com.example.hitasshop.domain.model.PriceRule
import com.example.hitasshop.domain.model.PriceTier
import com.example.hitasshop.domain.model.Product
import com.example.hitasshop.domain.model.UnitDef

object StarterCatalog {
    private fun item(id: String, name: String, category: String, price: Long): Product = Product(
        id = id,
        name = name,
        category = category,
        units = listOf(UnitDef(id = "cai", name = "cái", factor = 1L)),
        purchaseUnitId = "cai",
        specs = emptyMap(),
        stockBase = 0L,
        stockValue = 0L,
        currentCost = null,
        prices = listOf(PriceRule(unitId = "cai", tier = PriceTier.RETAIL, kind = PriceKind.FIXED, value = price)),
        supplierCodes = emptyMap(),
    )

    val products: List<Product> = listOf(
        item("day-dien-2x1-5", "Dây điện 2x1.5", "Dây điện", 15_000L),
        item("ong-nuoc-pvc-21", "Ống nước PVC 21", "Ống nước", 18_000L),
        item("bang-keo-dien", "Băng keo điện", "Phụ kiện", 8_000L),
        item("co-noi-pvc-21", "Cút nối PVC 21", "Phụ kiện", 5_000L),
        item("voi-nuoc-inox", "Vòi nước inox", "Thiết bị nước", 85_000L),
        item("bong-den-led-9w", "Bóng đèn LED 9W", "Thiết bị điện", 35_000L),
    )
}
