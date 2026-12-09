package com.example.hitasshop.data.firestore

import com.example.hitasshop.domain.model.Product
import com.example.hitasshop.domain.repo.ProductRepository
import kotlinx.coroutines.CancellationException
import javax.inject.Inject

class StarterProductSeeder(
    private val products: ProductRepository,
    private val starter: List<Product> = StarterCatalog.products,
) {
    @Inject
    constructor(products: ProductRepository) : this(products, StarterCatalog.products)

    sealed interface Result {
        data class Added(val count: Int) : Result
        data object NothingToAdd : Result
        data class Failed(val cause: Throwable) : Result
    }

    suspend fun seedIfNeeded(): Result = try {
        val added = products.createMissing(starter)
        if (added == 0) Result.NothingToAdd else Result.Added(added)
    } catch (ce: CancellationException) {
        throw ce
    } catch (error: Throwable) {
        Result.Failed(error)
    }
}
