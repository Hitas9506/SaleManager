package com.example.hitasshop.data.firestore

import com.example.hitasshop.domain.model.Cost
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

    private fun stockedItem(
        id: String,
        name: String,
        category: String,
        unitId: String,
        unitName: String,
        sellPrice: Long,
        costPrice: Long,
        stockQty: Long,
        aliases: List<String> = emptyList(),
    ): Product = Product(
        id = id,
        name = name,
        category = category,
        units = listOf(UnitDef(id = unitId, name = unitName, factor = 1L)),
        purchaseUnitId = unitId,
        specs = emptyMap(),
        stockBase = stockQty,
        stockValue = stockQty * costPrice,
        currentCost = Cost(unitId = unitId, amount = costPrice),
        prices = listOf(PriceRule(unitId = unitId, tier = PriceTier.RETAIL, kind = PriceKind.FIXED, value = sellPrice)),
        supplierCodes = emptyMap(),
        aliases = aliases,
    )

    val products: List<Product> = listOf(
        item("day-dien-2x1-5", "Dây điện 2x1.5", "Dây điện", 15_000L),
        item("ong-nuoc-pvc-21", "Ống nước PVC 21", "Ống nước", 18_000L),
        item("bang-keo-dien", "Băng keo điện", "Phụ kiện", 8_000L),
        item("co-noi-pvc-21", "Cút nối PVC 21", "Phụ kiện", 5_000L),
        item("voi-nuoc-inox", "Vòi nước inox", "Thiết bị nước", 85_000L),
        item("bong-den-led-9w", "Bóng đèn LED 9W", "Thiết bị điện", 35_000L),
        stockedItem(
            id = "ruot-ga-16",
            name = "Ruột gà 16",
            category = "Ống nước",
            unitId = "cuon",
            unitName = "cuộn",
            sellPrice = 70_000L,
            costPrice = 50_000L,
            stockQty = 10L,
            aliases = listOf("rg 16", "ống ruột gà 16"),
        ),
        stockedItem(
            id = "ruot-ga-20",
            name = "Ruột gà 20",
            category = "Ống nước",
            unitId = "cuon",
            unitName = "cuộn",
            sellPrice = 85_000L,
            costPrice = 61_440L,
            stockQty = 12L,
            aliases = listOf("rg 20", "ruột 20", "ống ruột gà 20"),
        ),
        stockedItem(
            id = "cu-sen-lanh",
            name = "Củ sen lạnh",
            category = "Thiết bị nước",
            unitId = "cai",
            unitName = "cái",
            sellPrice = 195_000L,
            costPrice = 140_000L,
            stockQty = 10L,
            aliases = listOf("sen lạnh", "củ sen"),
        ),
        stockedItem(
            id = "cu-sen-nong-lanh",
            name = "Củ sen nóng lạnh",
            category = "Thiết bị nước",
            unitId = "bo",
            unitName = "bộ",
            sellPrice = 450_000L,
            costPrice = 320_000L,
            stockQty = 8L,
            aliases = listOf("sen nóng lạnh", "củ sen nl"),
        ),
        stockedItem(
            id = "voi-lavabo",
            name = "Vòi lavabo",
            category = "Thiết bị nước",
            unitId = "cai",
            unitName = "cái",
            sellPrice = 250_000L,
            costPrice = 180_000L,
            stockQty = 10L,
            aliases = listOf("vòi rửa mặt", "lavabo"),
        ),
        stockedItem(
            id = "voi-rua-bat",
            name = "Vòi rửa bát",
            category = "Thiết bị nước",
            unitId = "cai",
            unitName = "cái",
            sellPrice = 290_000L,
            costPrice = 210_000L,
            stockQty = 10L,
            aliases = listOf("vòi rửa chén", "vòi bếp"),
        ),
        stockedItem(
            id = "bo-voi-xit-ve-sinh",
            name = "Bộ vòi xịt vệ sinh",
            category = "Thiết bị nước",
            unitId = "bo",
            unitName = "bộ",
            sellPrice = 95_000L,
            costPrice = 65_000L,
            stockQty = 15L,
            aliases = listOf("vòi xịt", "xịt vệ sinh"),
        ),
    )
}
