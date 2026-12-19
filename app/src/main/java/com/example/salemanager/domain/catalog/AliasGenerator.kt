package com.example.salemanager.domain.catalog

import com.example.salemanager.domain.TextFold

/**
 * Generates clean, non-redundant Vietnamese shorthand/abbreviation aliases for a product name
 * so handwritten abbreviations and supplier variations resolve to the right catalog item.
 */
object AliasGenerator {
    private val PHRASE_SHORTCUTS: List<Pair<String, String>> = listOf(
        "bang keo" to "bk",
        "day dien" to "dd",
        "cong tac" to "ct",
        "o cam" to "oc",
        "ong nuoc" to "on",
        "ong nhua" to "on",
        "bong den" to "bd",
        "cau dao" to "cd",
        "de am" to "da",
        "vit ban ton" to "vbt",
        "ban le" to "bl",
        "keo silicon" to "ks",
        "day nguon" to "dn",
        "ke goc" to "ke",
        "co loi" to "cl",
        "te loi" to "tl",
        "co nhua" to "cn",
        "te nhua" to "tn",
        "van cau" to "vc",
        "mang nong" to "mn",
        "oc vit" to "ov",
        "bang tan dien" to "btd",
    )

    private val NUMERIC_SPEC_REGEX = Regex("""^\d+([.,]\d+)?[a-zA-Z]*$""")

    /**
     * Suggests up to 3 shorthand aliases for [productName] that are not already present
     * in [existingAliases] or identical to [productName] (folded).
     */
    fun suggest(productName: String, existingAliases: List<String> = emptyList()): List<String> {
        val trimmed = productName.trim()
        if (trimmed.isEmpty()) return emptyList()

        val foldedName = TextFold.fold(trimmed)
        val seen = mutableSetOf(foldedName).apply {
            existingAliases.forEach { add(TextFold.fold(it)) }
        }

        val rawWords = trimmed.split(Regex("""\s+""")).filter { it.isNotBlank() }
        val foldedWords = foldedName.split(Regex("""\s+""")).filter { it.isNotBlank() }
        val wordOnlyTokens = foldedWords.filterNot { NUMERIC_SPEC_REGEX.matches(it) }
        val specTokens = rawWords.filter { NUMERIC_SPEC_REGEX.matches(TextFold.fold(it)) }

        val candidates = mutableListOf<String>()

        // 1. Known prefix/phrase shorthand (e.g., "Băng keo điện" -> "bk điện", "Dây điện 2.5" -> "dd 2.5")
        for ((phrase, short) in PHRASE_SHORTCUTS) {
            val phraseParts = phrase.split(' ')
            if (foldedWords.size >= phraseParts.size &&
                foldedWords.take(phraseParts.size) == phraseParts
            ) {
                val rest = rawWords.drop(phraseParts.size).joinToString(" ")
                val combined = if (rest.isBlank()) short else "$short $rest"
                candidates += combined
                break
            }
        }

        // 2. Acronym of non-numeric words (+ trailing numeric specs if any)
        if (wordOnlyTokens.size >= 2) {
            val acro = wordOnlyTokens.joinToString("") { it.first().toString() }
            if (acro.length >= 2) {
                val withSpecs = if (specTokens.isEmpty()) acro else "$acro ${specTokens.joinToString(" ")}"
                candidates += withSpecs
            }
        }

        val result = mutableListOf<String>()
        for (c in candidates) {
            val clean = c.trim()
            val folded = TextFold.fold(clean)
            if (clean.isNotEmpty() && folded !in seen) {
                seen += folded
                result += clean
            }
            if (result.size >= 3) break
        }
        return result
    }

    /**
     * Cleans [userAliases], deduplicates against [productName] and each other,
     * and optionally appends auto-generated shorthand aliases not in [excludedFolded].
     */
    fun mergeAliases(
        productName: String,
        userAliases: List<String>,
        includeAuto: Boolean = true,
        excludedFolded: Set<String> = emptySet(),
    ): List<String> {
        val foldedName = TextFold.fold(productName)
        val seen = mutableSetOf(foldedName)
        val cleaned = mutableListOf<String>()

        for (raw in userAliases) {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) continue
            val folded = TextFold.fold(trimmed)
            if (seen.add(folded)) {
                cleaned += trimmed
            }
        }

        if (includeAuto) {
            for (auto in suggest(productName, cleaned)) {
                val folded = TextFold.fold(auto)
                if (folded !in excludedFolded && seen.add(folded)) {
                    cleaned += auto
                }
            }
        }
        return cleaned
    }
}
