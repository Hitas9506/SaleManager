package com.example.salemanager.feature.catalog

import com.example.salemanager.data.memory.InMemoryStore
import com.example.salemanager.domain.Fixtures
import com.example.salemanager.domain.catalog.StockFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProductListViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `filters and search combine and negative stock is flagged`() = runTest {
        val s = InMemoryStore().also {
            it.upsert(Fixtures.wire(stockBase = -50, stockValue = 0).copy(category = "Đồ điện"))
        }
        val vm = ProductListViewModel(s)
        vm.setStockFilter(StockFilter.NEGATIVE)
        advanceUntilIdle()
        assertTrue(vm.state.value.rows.single().negativeStock)
        vm.setQuery("zzz")
        advanceUntilIdle()
        assertTrue(vm.state.value.rows.isEmpty())
    }
}
