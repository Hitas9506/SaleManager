package com.example.salemanager.domain

sealed interface QuickAddResult<out T> {
    data class Created<T>(val item: T) : QuickAddResult<T>
    data class Existing<T>(val item: T) : QuickAddResult<T>
    data object BlankName : QuickAddResult<Nothing>
}

object PartyMatcher {
    fun <T> search(
        query: String,
        items: List<T>,
        name: (T) -> String,
        limit: Int = 5,
    ): List<T> {
        if (limit <= 0) return emptyList()
        val foldedQuery = TextFold.fold(query)
        if (foldedQuery.isEmpty()) return emptyList()

        return items
            .map { it to TextFold.fold(name(it)) }
            .filter { (_, foldedName) -> foldedName.contains(foldedQuery) }
            .sortedWith(
                compareBy<Pair<T, String>>(
                    { !it.second.startsWith(foldedQuery) },
                    { it.second },
                ),
            )
            .take(limit)
            .map { it.first }
    }
}
