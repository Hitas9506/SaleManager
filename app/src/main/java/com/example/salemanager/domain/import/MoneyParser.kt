package com.example.salemanager.domain.import

object MoneyParser {
    private val validPattern = Regex("""^\d+(?:[., ]\d{3})*$""")

    fun parse(text: String): Long? {
        val cleaned = text.trim()
            .removeSuffix("đ")
            .removeSuffix("Đ")
            .removeSuffix("₫")
            .trim()
        if (cleaned.isEmpty() || !validPattern.matches(cleaned)) return null
        return cleaned.replace(".", "").replace(",", "").replace(" ", "").toLongOrNull()
    }
}
