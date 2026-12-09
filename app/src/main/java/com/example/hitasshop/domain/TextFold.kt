package com.example.hitasshop.domain

import java.text.Normalizer
import java.util.Locale

object TextFold {
    private val multiSpace = Regex("\\s+")
    private val combiningMarks = Regex("\\p{Mn}+")
    private val viLocale = Locale("vi")

    fun fold(s: String): String {
        val decomposed = Normalizer.normalize(s, Normalizer.Form.NFD)
        return combiningMarks.replace(decomposed, "")
            .replace('đ', 'd')
            .replace('Đ', 'd')
            .lowercase(viLocale)
            .trim()
            .replace(multiSpace, " ")
    }
}
