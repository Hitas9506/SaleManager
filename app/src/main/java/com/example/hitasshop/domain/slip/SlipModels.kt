package com.example.hitasshop.domain.slip

data class RawSlipLine(
    val rowIndex: Int,
    val text: String,
    val name: String,
    val qtyText: String,
    val unitText: String,
    val confidence: Double,
)

data class RawSlip(
    val isSlip: Boolean,
    val customerName: String,
    val lines: List<RawSlipLine>,
)
