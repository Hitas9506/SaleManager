package com.example.salemanager.domain.slip

import com.example.salemanager.domain.Quantities
import com.example.salemanager.domain.assistant.ProductMatcher
import com.example.salemanager.domain.model.PriceKind
import com.example.salemanager.domain.model.PriceRule
import com.example.salemanager.domain.model.PriceTier
import com.example.salemanager.domain.model.Product
import com.example.salemanager.domain.model.UnitDef
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

data class TruthLine(val productId: String, val qtyBase: Long)

data class SlipCase(val id: String, val truth: List<TruthLine>)

data class SlipScore(
    val caseId: String,
    val correct: Int,
    val truthCount: Int,
    val predictedCount: Int,
    val confidentCorrect: Int,
    val confidentCount: Int,
)

data class EvalReport(
    val lineAccuracy: Double,
    val slipAccuracy: Double,
    val confidentPrecision: Double,
    val perSlip: List<SlipScore>,
)

object SlipEvaluator {
    fun scoreSlip(case: SlipCase, predicted: List<ReviewLine>): SlipScore {
        val remaining = case.truth.toMutableList()
        var correct = 0
        var confidentCorrect = 0
        var confidentCount = 0

        for (line in predicted) {
            if (line.status == LineStatus.CONFIDENT) {
                confidentCount++
            }
            val pid = line.product?.id ?: continue
            val qty = line.qtyBase ?: continue
            val target = TruthLine(pid, qty)
            val matchIdx = remaining.indexOf(target)
            if (matchIdx >= 0) {
                remaining.removeAt(matchIdx)
                correct++
                if (line.status == LineStatus.CONFIDENT) {
                    confidentCorrect++
                }
            }
        }

        return SlipScore(
            caseId = case.id,
            correct = correct,
            truthCount = case.truth.size,
            predictedCount = predicted.size,
            confidentCorrect = confidentCorrect,
            confidentCount = confidentCount,
        )
    }

    fun report(scores: List<SlipScore>): EvalReport {
        if (scores.isEmpty()) {
            return EvalReport(0.0, 0.0, 0.0, emptyList())
        }
        val totalCorrect = scores.sumOf { it.correct }
        val totalLines = scores.sumOf { maxOf(it.truthCount, it.predictedCount) }
        val perfectSlips = scores.count { it.correct == it.truthCount && it.truthCount == it.predictedCount }
        val totalConfidentCorrect = scores.sumOf { it.confidentCorrect }
        val totalConfident = scores.sumOf { it.confidentCount }

        val lineAccuracy = if (totalLines == 0) 0.0 else totalCorrect.toDouble() / totalLines.toDouble()
        val slipAccuracy = perfectSlips.toDouble() / scores.size.toDouble()
        val confidentPrecision = if (totalConfident == 0) 0.0 else totalConfidentCorrect.toDouble() / totalConfident.toDouble()

        return EvalReport(
            lineAccuracy = lineAccuracy,
            slipAccuracy = slipAccuracy,
            confidentPrecision = confidentPrecision,
            perSlip = scores,
        )
    }
}

object GoldenSet {
    fun parseCatalog(json: String): List<Product> {
        val array = Json.parseToJsonElement(json).jsonArray
        return array.map { elem ->
            val obj = elem.jsonObject
            val id = obj.getValue("id").jsonPrimitive.content
            val name = obj.getValue("name").jsonPrimitive.content
            val aliases = (obj["aliases"] as? JsonArray)?.map { it.jsonPrimitive.content } ?: emptyList()
            val units = (obj["units"] as? JsonArray).orEmpty().map { u ->
                val uo = u.jsonObject
                UnitDef(
                    id = uo.getValue("id").jsonPrimitive.content,
                    name = uo.getValue("name").jsonPrimitive.content,
                    factor = uo.getValue("factor").jsonPrimitive.long,
                )
            }
            val prices = (obj["prices"] as? JsonArray).orEmpty().map { pr ->
                val po = pr.jsonObject
                PriceRule(
                    unitId = po.getValue("unitId").jsonPrimitive.content,
                    tier = PriceTier.valueOf(po.getValue("tier").jsonPrimitive.content),
                    kind = PriceKind.valueOf(po.getValue("kind").jsonPrimitive.content),
                    value = po.getValue("value").jsonPrimitive.long,
                )
            }
            val purchaseUnitId = units.maxByOrNull { it.factor }?.id.orEmpty()
            Product(
                id = id,
                name = name,
                category = "",
                units = units,
                purchaseUnitId = purchaseUnitId,
                prices = prices,
                aliases = aliases,
            )
        }
    }

    fun parseTruth(id: String, json: String, catalog: List<Product>): SlipCase {
        val byId = catalog.associateBy { it.id }
        val root = Json.parseToJsonElement(json) as? JsonObject
            ?: throw IllegalArgumentException("Truth json must be object for case $id")
        val linesArr = root["lines"] as? JsonArray
            ?: throw IllegalArgumentException("Missing 'lines' array for case $id")

        val truthLines = linesArr.map { elem ->
            val obj = elem as? JsonObject
                ?: throw IllegalArgumentException("Invalid truth line in case $id")
            val pid = (obj["productId"] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content
                ?: throw IllegalArgumentException("Missing productId in case $id")
            val product = byId[pid]
                ?: throw IllegalArgumentException("Unknown productId '$pid' in case $id")
            val unitName = (obj["unit"] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content
                ?: throw IllegalArgumentException("Missing unit in case $id")
            val foldedTarget = ProductMatcher.fold(unitName)
            val unit = product.units.firstOrNull { ProductMatcher.fold(it.name) == foldedTarget }
                ?: throw IllegalArgumentException("Unknown unit '$unitName' for product '$pid' in case $id")
            val qtyStr = (obj["qty"] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content
                ?: throw IllegalArgumentException("Missing qty in case $id")
            val qtyBase = Quantities.parse(qtyStr, unit.factor)
                ?: throw IllegalArgumentException("Invalid qty '$qtyStr' for unit '${unit.name}' in case $id")
            TruthLine(product.id, qtyBase)
        }
        return SlipCase(id = id, truth = truthLines)
    }
}
