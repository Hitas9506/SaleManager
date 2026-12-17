package com.example.salemanager.domain

object PayPresets {
    fun options(balance: Long): List<Long> {
        if (balance <= 0L) return emptyList()
        val halfRounded = ((balance / 2L) / 1_000L) * 1_000L
        return if (halfRounded >= 1_000L && halfRounded < balance) {
            listOf(balance, halfRounded)
        } else {
            listOf(balance)
        }
    }
}
