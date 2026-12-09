package com.example.hitasshop.feature

import com.example.hitasshop.data.firestore.StarterProductSeeder
import com.example.hitasshop.data.memory.InMemoryStore
import com.example.hitasshop.domain.model.Product
import com.example.hitasshop.domain.model.UnitDef
import com.example.hitasshop.domain.repo.ProductRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class StoreSeedViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val sample = listOf(
        Product(
            id = "s1",
            name = "Dây điện",
            category = "Dây điện",
            units = listOf(UnitDef("cai", "cái", 1L)),
            purchaseUnitId = "cai",
        ),
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `seed runs once and ignores repeated calls when Loading or Completed`() = runTest {
        var calls = 0
        val gate = CompletableDeferred<Unit>()
        val backing = InMemoryStore()
        val repo = object : ProductRepository by backing {
            override suspend fun createMissing(products: List<Product>): Int {
                calls++
                gate.await()
                return backing.createMissing(products)
            }
        }
        val vm = StoreSeedViewModel(StarterProductSeeder(repo, sample))

        val first = async { vm.seed() }
        runCurrent()
        assertEquals(StoreSeedViewModel.State.Loading, vm.state.value)

        val concurrent = async { vm.seed() }
        runCurrent()
        gate.complete(Unit)
        first.await()
        concurrent.await()
        advanceUntilIdle()

        vm.seed()
        assertEquals(1, calls)
        assertEquals(
            StoreSeedViewModel.State.Completed(StarterProductSeeder.Result.Added(1)),
            vm.state.value,
        )
    }

    @Test
    fun `retry only runs after Failed and ignores retry after success`() = runTest {
        var shouldFail = true
        var calls = 0
        val backing = InMemoryStore()
        val repo = object : ProductRepository by backing {
            override suspend fun createMissing(products: List<Product>): Int {
                calls++
                if (shouldFail) throw IOException("offline")
                return backing.createMissing(products)
            }
        }
        val vm = StoreSeedViewModel(StarterProductSeeder(repo, sample))

        vm.seed()
        assertTrue(
            (vm.state.value as? StoreSeedViewModel.State.Completed)?.result is StarterProductSeeder.Result.Failed,
        )
        assertEquals(1, calls)

        shouldFail = false
        vm.retry()
        assertEquals(
            StoreSeedViewModel.State.Completed(StarterProductSeeder.Result.Added(1)),
            vm.state.value,
        )
        assertEquals(2, calls)

        vm.retry()
        assertEquals(2, calls)
    }
}
