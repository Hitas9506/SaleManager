package com.example.hitasshop.data.firestore

import com.example.hitasshop.data.memory.InMemoryStore
import com.example.hitasshop.domain.model.PriceKind
import com.example.hitasshop.domain.model.PriceRule
import com.example.hitasshop.domain.model.PriceTier
import com.example.hitasshop.domain.model.Product
import com.example.hitasshop.domain.model.UnitDef
import com.example.hitasshop.domain.repo.ProductRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class StarterProductSeederTest {
    private val sample = listOf(
        Product(
            id = "s1",
            name = "Dây điện",
            category = "Dây điện",
            units = listOf(UnitDef("cai", "cái", 1L)),
            purchaseUnitId = "cai",
            prices = listOf(PriceRule("cai", PriceTier.RETAIL, PriceKind.FIXED, 15_000L)),
        ),
        Product(
            id = "s2",
            name = "Ống nước",
            category = "Ống nước",
            units = listOf(UnitDef("cai", "cái", 1L)),
            purchaseUnitId = "cai",
            prices = listOf(PriceRule("cai", PriceTier.RETAIL, PriceKind.FIXED, 18_000L)),
        ),
    )

    @Test
    fun `empty store inserts all starter products and second run adds nothing`() = runTest {
        val store = InMemoryStore()
        val seeder = StarterProductSeeder(store, sample)

        val first = seeder.seedIfNeeded()
        assertEquals(StarterProductSeeder.Result.Added(2), first)
        assertNotNull(store.get("s1"))
        assertNotNull(store.get("s2"))

        val second = seeder.seedIfNeeded()
        assertEquals(StarterProductSeeder.Result.NothingToAdd, second)
    }

    @Test
    fun `partial store adds only missing and keeps existing stock intact`() = runTest {
        val store = InMemoryStore().also {
            it.upsert(sample[0].copy(name = "Đã sửa", stockBase = 500L, stockValue = 9_999L))
        }
        val seeder = StarterProductSeeder(store, sample)

        val result = seeder.seedIfNeeded()
        assertEquals(StarterProductSeeder.Result.Added(1), result)
        val kept = store.get("s1")!!
        assertEquals("Đã sửa", kept.name)
        assertEquals(500L, kept.stockBase)
        assertEquals(9_999L, kept.stockValue)
        assertEquals("Ống nước", store.get("s2")!!.name)
    }

    @Test
    fun `repository io failure returns Failed result`() = runTest {
        val failingRepo = object : ProductRepository by InMemoryStore() {
            override suspend fun createMissing(products: List<Product>): Int {
                throw IOException("offline")
            }
        }
        val seeder = StarterProductSeeder(failingRepo, sample)

        val result = seeder.seedIfNeeded()
        assertTrue(result is StarterProductSeeder.Result.Failed)
    }

    @Test(expected = CancellationException::class)
    fun `cancellation exception is rethrown`() = runTest {
        val cancelingRepo = object : ProductRepository by InMemoryStore() {
            override suspend fun createMissing(products: List<Product>): Int {
                throw CancellationException("cancelled")
            }
        }
        StarterProductSeeder(cancelingRepo, sample).seedIfNeeded()
    }
}
