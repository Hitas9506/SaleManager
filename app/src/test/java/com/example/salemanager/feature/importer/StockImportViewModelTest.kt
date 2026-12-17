package com.example.salemanager.feature.importer

import com.example.salemanager.data.excel.XlsxFixture
import com.example.salemanager.data.memory.InMemoryStore
import com.example.salemanager.domain.Fixtures
import com.example.salemanager.domain.import.ImportBlocker
import com.example.salemanager.domain.import.ImportCommitResult
import com.example.salemanager.domain.import.StockColumns
import com.example.salemanager.domain.import.StockPlan
import com.example.salemanager.domain.model.ColumnMapping
import com.example.salemanager.domain.repo.ImportRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream

@OptIn(ExperimentalCoroutinesApi::class)
class StockImportViewModelTest {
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
    fun `applying twice with the same import id changes stock once`() = runTest {
        val s = InMemoryStore().also {
            it.upsert(Fixtures.wire(stockBase = 0, stockValue = 0))
        }
        val vm = StockImportViewModel(s, s)
        val xlsx = XlsxFixture.build(
            listOf(
                listOf("Tên", "ĐVT", "SL", "Giá"),
                listOf("Dây điện 2.5", "cuộn", "2", "200000"),
                listOf("Công tắc đôi", "cái", "10", "15000"),
            ),
        )
        vm.load(ByteArrayInputStream(xlsx))
        val first = vm.apply()
        val second = vm.apply()

        assertEquals(ImportCommitResult.Applied(2), first)
        assertEquals(ImportCommitResult.Applied(0), second)
        assertEquals(2000L, s.get("p1")!!.stockBase)
        assertEquals(400_000L, s.get("p1")!!.stockValue)
        assertEquals(2, s.movements.size)
        assertEquals("ADJUSTMENT", s.movements.first().type)
    }

    @Test
    fun `blocker prevents calling repository`() = runTest {
        var calls = 0
        val backing = InMemoryStore()
        val spy = object : ImportRepository {
            override suspend fun applyPriceImport(
                supplierId: String,
                mapping: ColumnMapping,
                approved: List<com.example.salemanager.domain.import.PriceChange>,
            ): ImportCommitResult = backing.applyPriceImport(supplierId, mapping, approved)

            override suspend fun applyStockImport(importId: String, plan: StockPlan): ImportCommitResult {
                calls++
                return backing.applyStockImport(importId, plan)
            }
        }
        val vm = StockImportViewModel(backing, spy)
        vm.load(ByteArrayInputStream(XlsxFixture.build(listOf(listOf("Tên", "ĐVT", "SL", "Giá")))))
        val result = vm.apply()
        assertEquals(ImportCommitResult.Blocked(listOf(ImportBlocker.EmptySheet)), result)
        assertEquals(0, calls)
    }
}
