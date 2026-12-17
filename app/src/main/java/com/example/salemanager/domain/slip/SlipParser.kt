package com.example.salemanager.domain.slip

import com.example.salemanager.domain.DiscountMath
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

object SlipParser {
    private fun stripFences(raw: String): String {
        var text = raw.trim()
        if (text.startsWith("```")) {
            val firstNewline = text.indexOf('\n')
            text = if (firstNewline < 0) {
                text.removePrefix("```").removeSuffix("```").trim()
            } else {
                text.substring(firstNewline + 1).trimEnd().removeSuffix("```").trim()
            }
        }
        if (!text.startsWith("{")) {
            val start = text.indexOf('{')
            val end = text.lastIndexOf('}')
            if (start >= 0 && end > start) {
                text = text.substring(start, end + 1)
            }
        }
        return text
    }

    private fun JsonObject.str(key: String): String {
        val prim = this[key] as? JsonPrimitive ?: return ""
        if (prim is JsonNull) return ""
        return prim.content
    }

    private fun parseCost(element: JsonPrimitive?): Long? {
        if (element == null || element is JsonNull) return null
        element.longOrNull?.let { return it.takeIf { v -> v > 0L } }
        element.doubleOrNull?.let { return kotlin.math.round(it).toLong().takeIf { v -> v > 0L } }
        val digits = element.content.filter(Char::isDigit)
        return digits.toLongOrNull()?.takeIf { it > 0L }
    }

    private fun parsePercent(element: JsonPrimitive?): Double {
        if (element == null || element is JsonNull) return 0.0
        element.doubleOrNull?.let { return if (it.isFinite()) it.coerceIn(0.0, 100.0) else 0.0 }
        return DiscountMath.parsePercent(element.content) ?: 0.0
    }

    fun parse(text: String): Result<RawSlip> = runCatching {
        val root = Json.parseToJsonElement(stripFences(text)) as? JsonObject
            ?: throw IllegalArgumentException("Slip response root must be a JSON object")

        val customerName = root.str("customerName").trim()
        val supplierName = root.str("supplierName").trim()
        val explicitIsSlip = (root["isSlip"] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.booleanOrNull

        if (explicitIsSlip == false) {
            return@runCatching RawSlip(
                isSlip = false,
                customerName = customerName,
                supplierName = supplierName,
                lines = emptyList(),
            )
        }

        val rawLines = (root["lines"] as? JsonArray).orEmpty()
        val parsedLines = rawLines.mapIndexedNotNull { idx, element ->
            val obj = element as? JsonObject ?: return@mapIndexedNotNull null
            val rawText = obj.str("text").trim()
            val name = obj.str("name").trim()
            val qtyText = obj.str("qty").trim()
            if (name.isEmpty() && qtyText.isEmpty()) return@mapIndexedNotNull null
            val unitText = obj.str("unit").trim()
            val unitCost = parseCost(obj["unitCost"] as? JsonPrimitive)
            val discountElement = (obj["discountPercent"] ?: obj["discount"] ?: obj["ck"]) as? JsonPrimitive
            val discountPercent = parsePercent(discountElement)
            val lineTotal = parseCost(obj["lineTotal"] as? JsonPrimitive)
            val conf = (obj["confidence"] as? JsonPrimitive)
                ?.takeIf { it !is JsonNull }
                ?.doubleOrNull
                ?.coerceIn(0.0, 1.0)
                ?: 0.5
            RawSlipLine(
                rowIndex = idx + 1,
                text = rawText,
                name = name,
                qtyText = qtyText,
                unitText = unitText,
                unitCost = unitCost,
                discountPercent = discountPercent,
                lineTotal = lineTotal,
                confidence = conf,
            )
        }

        val isSlip = explicitIsSlip ?: parsedLines.isNotEmpty()
        RawSlip(
            isSlip = isSlip,
            customerName = customerName,
            supplierName = supplierName,
            lines = parsedLines,
        )
    }
}
