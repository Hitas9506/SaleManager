package com.example.salemanager.domain.slip

enum class SlipMode { SALE, PURCHASE }

data class RawSlipLine(
    val rowIndex: Int,
    val text: String,
    val name: String,
    val qtyText: String,
    val unitText: String,
    val confidence: Double,
    val unitCost: Long? = null,
    val discountPercent: Double = 0.0,
    val lineTotal: Long? = null,
)

data class RawSlip(
    val isSlip: Boolean,
    val customerName: String,
    val lines: List<RawSlipLine>,
    val supplierName: String = "",
)
