package com.example.salemanager.domain

import kotlin.math.abs

object VndFormat {
    fun format(amount: Long): String {
        val digits = abs(amount).toString()
        val grouped = buildString {
            for (i in digits.indices) {
                if (i > 0 && (digits.length - i) % 3 == 0) append('.')
                append(digits[i])
            }
        }
        return if (amount < 0L) "-$grouped" else grouped
    }
}
