package com.example.salemanager.domain.catalog

import com.example.salemanager.domain.model.UnitDef

enum class UnitTemplate(
    val label: String,
    val units: List<UnitDef>,
    val purchaseUnitId: String,
    val priceUnitId: String,
) {
    PIECE("Cái", listOf(UnitDef("u", "cái", 1L)), "u", "u"),
    BOX("Hộp", listOf(UnitDef("u", "hộp", 1L)), "u", "u"),
    ROLL_METRE(
        "Cuộn + mét",
        listOf(UnitDef("cm", "cm", 1L), UnitDef("m", "m", 100L), UnitDef("roll", "cuộn", 1000L)),
        "roll",
        "m",
    ),
    WEIGHT(
        "Kg",
        listOf(UnitDef("g", "g", 1L), UnitDef("kg", "kg", 1000L)),
        "kg",
        "kg",
    ),
}
