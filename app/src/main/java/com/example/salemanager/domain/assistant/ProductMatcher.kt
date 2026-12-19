package com.example.salemanager.domain.assistant

import com.example.salemanager.domain.TextFold
import com.example.salemanager.domain.model.Product
import java.util.Locale

object NameNormalizer {
    private val multiSpace = Regex("\\s+")
    private val viLocale = Locale("vi")

    fun normalize(s: String): String =
        s.trim().lowercase(viLocale).replace(multiSpace, " ")
}

data class Scored(
    val product: Product,
    val score: Double,
)

object ProductMatcher {
    private val ABBREVIATIONS: Map<String, List<String>> = mapOf(
        "dd" to listOf("day", "dien"),
        "bk" to listOf("bang", "keo"),
        "oc" to listOf("o", "cam"),
        "ct" to listOf("cong", "tac"),
        "da" to listOf("de", "am"),
        "bd" to listOf("bong", "den"),
        "cd" to listOf("cau", "dao"),
        "td" to listOf("tu", "dien"),
        "rg" to listOf("ruot", "ga"),
        "pc" to listOf("phich", "cam"),
        "bt" to listOf("bang", "tan"),
        "vn" to listOf("voi", "nuoc"),
        "kn" to listOf("khoa", "nuoc"),
        "ms" to listOf("mang", "song"),
        "cc" to listOf("cau", "chi"),
        "dc" to listOf("day", "cap"),
        "on" to listOf("ong", "nuoc"),
        "cb" to listOf("cb", "aptomat"),
        "at" to listOf("aptomat"),
        "bkd" to listOf("bang", "keo", "dien"),
        "bkt" to listOf("bang", "keo", "trong"),
        "bkn" to listOf("bang", "keo", "nano"),
        "bkx" to listOf("bang", "keo", "xop"),
        "dn" to listOf("day", "nguon"),
        "vbt" to listOf("vit", "ban", "ton"),
        "bl" to listOf("ban", "le"),
        "ks" to listOf("keo", "silicon"),
        "ke" to listOf("ke", "goc"),
        "cl" to listOf("co", "loi"),
        "tl" to listOf("te", "loi"),
        "cn" to listOf("co", "nhua"),
        "tn" to listOf("te", "nhua"),
        "vc" to listOf("van", "cau"),
        "mn" to listOf("mang", "nong"),
        "ov" to listOf("oc", "vit"),
        "btd" to listOf("bang", "tan", "dien"),
    )

    private data class IndexedProduct(
        val product: Product,
        val foldedName: String,
        val foldedAliases: List<String>,
        val haystackFolded: String,
    )

    @Volatile
    private var cachedSource: List<Product>? = null

    @Volatile
    private var cachedIndex: List<IndexedProduct> = emptyList()

    private fun indexOf(products: List<Product>): List<IndexedProduct> {
        if (cachedSource === products) return cachedIndex
        val built = products.map { p ->
            val fName = fold(p.name)
            val fAliases = p.aliases.map { fold(it) }
            val haystack = buildString {
                append(fName)
                if (p.category.isNotBlank()) {
                    append(' '); append(fold(p.category))
                }
                if (p.location.isNotBlank()) {
                    append(' '); append(fold(p.location))
                }
                for (a in fAliases) {
                    if (a.isNotEmpty()) {
                        append(' '); append(a)
                    }
                }
                for (s in p.specs.values) {
                    if (s.isNotBlank()) {
                        append(' '); append(fold(s))
                    }
                }
                for (c in p.supplierCodes.values) {
                    if (c.isNotBlank()) {
                        append(' '); append(fold(c))
                    }
                }
            }
            IndexedProduct(p, fName, fAliases, haystack)
        }
        cachedSource = products
        cachedIndex = built
        return built
    }

    internal fun fold(s: String): String = TextFold.fold(s)

    private fun tokenList(s: String): List<String> =
        fold(s).split(' ').filter { it.isNotEmpty() }

    private fun jaccard(a: Set<String>, b: Set<String>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val inter = a.count { it in b }
        if (inter == 0) return 0.0
        val union = a.size + b.size - inter
        return inter.toDouble() / union.toDouble()
    }

    private fun findAcronymMatch(token: String, labelTokens: List<String>): List<String>? {
        if (token.length !in 2..4 || !token.all { it in 'a'..'z' }) return null
        if (labelTokens.size < token.length) return null
        for (start in 0..(labelTokens.size - token.length)) {
            val matched = (0 until token.length).all { offset ->
                labelTokens[start + offset].firstOrNull() == token[offset]
            }
            if (matched) return labelTokens.subList(start, start + token.length)
        }
        return null
    }

    private fun scoreLabel(queryFolded: String, rawQueryTokens: List<String>, labelRaw: String): Double {
        val labelFolded = fold(labelRaw)
        if (labelFolded == queryFolded) return 1.0
        val labelTokens = labelFolded.split(' ').filter { it.isNotEmpty() }
        if (labelTokens.isEmpty()) return 0.0

        val qSet = rawQueryTokens.toSet()
        val lSet = labelTokens.toSet()
        val rawJaccard = jaccard(qSet, lSet)

        var usedAbbrev = false
        val expandedTokens = buildList {
            for (tok in rawQueryTokens) {
                val dictExp = if (tok !in lSet) ABBREVIATIONS[tok] else null
                if (dictExp != null && dictExp.any { it in lSet }) {
                    addAll(dictExp)
                    usedAbbrev = true
                } else {
                    val acro = if (tok !in lSet) findAcronymMatch(tok, labelTokens) else null
                    if (acro != null) {
                        addAll(acro)
                        usedAbbrev = true
                    } else {
                        add(tok)
                    }
                }
            }
        }

        val expandedScore = when {
            usedAbbrev -> {
                val expSet = expandedTokens.toSet()
                jaccard(expSet, lSet) * 0.92
            }
            rawQueryTokens.any { tok -> tok.any(Char::isDigit) } &&
                lSet.size >= rawQueryTokens.size + 2 &&
                rawQueryTokens.all { qt ->
                    qt in lSet || (qt.length >= 3 && lSet.any { lt -> lt.startsWith(qt) || qt.startsWith(lt) })
                } -> maxOf(rawJaccard, 0.85)
            else -> 0.0
        }

        var score = maxOf(rawJaccard, expandedScore)
        val expSet = expandedTokens.toSet()
        val qNums = rawQueryTokens.filter { it.any(Char::isDigit) }.toSet()
        val lNums = labelTokens.filter { it.any(Char::isDigit) }.toSet()
        val hasNumericConflict = qNums.isNotEmpty() && lNums.isNotEmpty() && qNums.none { it in lNums }

        // Stored-label containment boost: e.g., "băng keo điện nano" matches stored "băng keo điện"
        // without creating a duplicate product, provided there is no numeric spec conflict.
        if (lSet.size >= 2 && lSet.all { it in expSet } && !hasNumericConflict) {
            val containment = 0.80 + 0.12 * (lSet.size.toDouble() / expSet.size.toDouble())
            score = maxOf(score, containment)
        }

        if (score > 0.0 && hasNumericConflict) {
            score *= 0.35
        }
        return score
    }

    fun rank(query: String, products: List<Product>, limit: Int = 3): List<Scored> {
        if (limit <= 0) return emptyList()
        val queryFolded = fold(query)
        val qTokens = queryFolded.split(' ').filter { it.isNotEmpty() }
        if (qTokens.isEmpty()) return emptyList()

        return products
            .mapNotNull { product ->
                val labels = listOf(product.name) + product.aliases
                val best = labels.maxOfOrNull { scoreLabel(queryFolded, qTokens, it) } ?: 0.0
                if (best > 0.0) Scored(product, best) else null
            }
            .sortedWith(compareByDescending<Scored> { it.score }.thenBy { fold(it.product.name) })
            .take(limit)
    }

    fun search(
        query: String,
        products: List<Product>,
        limit: Int = 5,
        requireAllTokens: Boolean = false,
    ): List<Product> {
        val foldedQuery = fold(query)
        if (foldedQuery.isEmpty() || limit <= 0) return emptyList()
        val tokens = tokenList(foldedQuery)
        if (tokens.isEmpty()) return emptyList()

        val indexed = indexOf(products)
        return indexed
            .mapNotNull { entry ->
                val haystack = entry.haystackFolded
                var matchedCount = 0
                for (tok in tokens) {
                    val hit = haystack.contains(tok) || (ABBREVIATIONS[tok]?.all { haystack.contains(it) } == true)
                    if (hit) {
                        matchedCount++
                    } else if (requireAllTokens) {
                        return@mapNotNull null
                    }
                }
                if (matchedCount > 0) entry to matchedCount else null
            }
            .sortedWith(compareByDescending<Pair<IndexedProduct, Int>> { it.second }.thenBy { it.first.foldedName })
            .take(limit)
            .map { it.first.product }
    }
}
