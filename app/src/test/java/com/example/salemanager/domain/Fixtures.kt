package com.example.salemanager.domain

import com.example.salemanager.domain.model.Cost
import com.example.salemanager.domain.model.PriceKind
import com.example.salemanager.domain.model.PriceRule
import com.example.salemanager.domain.model.PriceTier
import com.example.salemanager.domain.model.Product
import com.example.salemanager.domain.model.UnitDef

object Fixtures {
    fun wire(stockBase: Long = 2500L, stockValue: Long = 500_000L): Product = Product(
        id = "p1",
        name = "Dây điện 2.5",
        category = "Đồ điện",
        units = listOf(
            UnitDef("roll", "cuộn", 1000),
            UnitDef("m", "m", 100),
            UnitDef("cm", "cm", 1),
        ),
        purchaseUnitId = "roll",
        stockBase = stockBase,
        stockValue = stockValue,
        currentCost = Cost("roll", 200_000L),
        prices = listOf(
            PriceRule("roll", PriceTier.RETAIL, PriceKind.FIXED, 230_000L),
            PriceRule("m", PriceTier.RETAIL, PriceKind.FIXED, 25_000L),
        ),
    )
}
