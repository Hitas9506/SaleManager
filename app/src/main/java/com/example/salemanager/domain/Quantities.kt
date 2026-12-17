package com.example.salemanager.domain

import com.example.salemanager.domain.model.UnitDef
import java.math.BigDecimal
import kotlin.math.abs

object Quantities {
    fun parse(text: String, factor: Long): Long? {
        if (factor <= 0L) return null
        val normalized = text.trim().replace(',', '.')
        if (normalized.isEmpty()) return null
        val value = try {
            BigDecimal(normalized)
        } catch (_: NumberFormatException) {
            return null
        }
        val base = value.multiply(BigDecimal.valueOf(factor)).stripTrailingZeros()
        if (base.scale() > 0 || base <= BigDecimal.ZERO) return null
        return try {
            base.longValueExact()
        } catch (_: ArithmeticException) {
            null
        }
    }

    fun format(qtyBase: Long, units: List<UnitDef>): String {
        if (units.isEmpty()) return qtyBase.toString()
        val sorted = units.sortedByDescending { it.factor }
        if (qtyBase == 0L) return "0 ${sorted.last().name}"
        var rem = abs(qtyBase)
        val parts = buildList {
            for (u in sorted) {
                if (u.factor <= 0L) continue
                val count = rem / u.factor
                if (count > 0L) {
                    add("$count ${u.name}")
                    rem %= u.factor
                }
            }
        }
        val body = if (parts.isEmpty()) "0 ${sorted.last().name}" else parts.joinToString(" ")
        return if (qtyBase < 0L) "-$body" else body
    }
}
