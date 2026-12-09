package com.example.hitasshop.domain.catalog

import com.example.hitasshop.domain.TextFold

object DefaultCategories {
    val PRESETS: List<String> = listOf(
        "Đồ điện",
        "Đồ nước",
        "Phụ kiện nhôm kính",
        "Các vật phẩm khác",
    )

    val DEFAULT: String = PRESETS.first()

    /**
     * Merges the 4 default presets (always first, in fixed order) with any unique
     * non-blank custom or existing product categories sorted case/diacritic-insensitively.
     */
    fun merge(existing: Collection<String>): List<String> {
        val seen = linkedMapOf<String, String>()
        PRESETS.forEach { preset ->
            seen[TextFold.fold(preset)] = preset
        }
        val extras = mutableListOf<String>()
        existing.forEach { raw ->
            val trimmed = raw.trim()
            if (trimmed.isNotEmpty()) {
                val key = TextFold.fold(trimmed)
                if (key !in seen) {
                    seen[key] = trimmed
                    extras.add(trimmed)
                }
            }
        }
        extras.sortBy { TextFold.fold(it) }
        return PRESETS + extras
    }
}
