package com.example.hitasshop.domain.slip

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull

object SlipParser {
    private fun stripFences(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        val firstNewline = trimmed.indexOf('\n')
        if (firstNewline < 0) return trimmed.removePrefix("```").removeSuffix("```").trim()
        val body = trimmed.substring(firstNewline + 1)
        return body.trimEnd().removeSuffix("```").trim()
    }

    private fun JsonObject.str(key: String): String {
        val prim = this[key] as? JsonPrimitive ?: return ""
        if (prim is JsonNull) return ""
        return prim.content
    }

    fun parse(text: String): Result<RawSlip> = runCatching {
        val root = Json.parseToJsonElement(stripFences(text)) as? JsonObject
            ?: throw IllegalArgumentException("Slip response root must be a JSON object")

        val customerName = root.str("customerName").trim()
        val explicitIsSlip = (root["isSlip"] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.booleanOrNull

        if (explicitIsSlip == false) {
            return@runCatching RawSlip(isSlip = false, customerName = customerName, lines = emptyList())
        }

        val rawLines = (root["lines"] as? JsonArray).orEmpty()
        val parsedLines = rawLines.mapIndexedNotNull { idx, element ->
            val obj = element as? JsonObject ?: return@mapIndexedNotNull null
            val rawText = obj.str("text").trim()
            val name = obj.str("name").trim()
            val qtyText = obj.str("qty").trim()
            if (name.isEmpty() && qtyText.isEmpty()) return@mapIndexedNotNull null
            val unitText = obj.str("unit").trim()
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
                confidence = conf,
            )
        }

        val isSlip = explicitIsSlip ?: parsedLines.isNotEmpty()
        RawSlip(isSlip = isSlip, customerName = customerName, lines = parsedLines)
    }
}
