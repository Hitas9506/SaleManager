package com.example.salemanager.domain.catalog

import com.example.salemanager.domain.PriceResolver
import java.math.BigDecimal
import java.math.RoundingMode

object TierPricing {
    fun derive(retail: Long, percentBp: Int): Long {
        val raw = BigDecimal.valueOf(retail)
            .multiply(BigDecimal.valueOf(10_000L + percentBp))
        val divisor = BigDecimal.valueOf(10_000L * PriceResolver.ROUNDING)
        val rounded = raw.divide(divisor, 0, RoundingMode.HALF_UP).longValueExact() * PriceResolver.ROUNDING
        return maxOf(PriceResolver.ROUNDING, rounded)
    }
}
