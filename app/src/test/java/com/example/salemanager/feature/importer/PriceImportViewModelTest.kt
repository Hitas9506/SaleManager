package com.example.salemanager.feature.importer

import com.example.salemanager.data.excel.XlsxFixture
import com.example.salemanager.data.memory.InMemoryStore
import com.example.salemanager.domain.Fixtures
import com.example.salemanager.domain.import.ImportBlocker
import com.example.salemanager.domain.import.ImportCommitResult
import com.example.salemanager.domain.model.ColumnMapping
import com.example.salemanager.domain.model.Cost
import com.example.salemanager.domain.model.Supplier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream

@OptIn(ExperimentalCoroutinesApi::class)
class PriceImportViewModelTest {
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
    fun `nothing changes until apply and apply updates only approved rows`() = runTest {
        val s = InMemoryStore().also {
            it.upsert(Fixtures.wire().copy(supplierCodes = mapOf("s1" to "D25")))
            it.upsert(Supplier("s1", "Cadivi"))
        }
        val vm = PriceImportViewModel(s, s, s)
        vm.load("s1", ByteArrayInputStream(XlsxFixture.build(listOf(listOf("D25", "Dây", 220000)))))
        vm.setMapping(ColumnMapping(0, 0, 1, 2, null))
        assertEquals(Cost("roll", 200_000), s.get("p1")!!.currentCost)
        vm.toggle("p1", true)
        val result = vm.apply()
        assertEquals(ImportCommitResult.Applied(1), result)
        assertEquals(Cost("roll", 220_000), s.get("p1")!!.currentCost)
        assertNotNull(s.getSupplier("s1")!!.importMapping)
    }

    @Test
    fun `a blocker leaves the store untouched and invalid rows alone do not block`() = runTest {
        val s = InMemoryStore().also {
            it.upsert(Fixtures.wire().copy(supplierCodes = mapOf("s1" to "D25")))
            it.upsert(Supplier("s1", "Cadivi"))
        }
        val vm = PriceImportViewModel(s, s, s)
        vm.load("s1", ByteArrayInputStream(XlsxFixture.build(listOf(listOf("X", "Y", "Z")))))
        vm.setMapping(ColumnMapping(1, 0, 1, 2, null))
        val emptyResult = vm.apply()
        assertEquals(ImportCommitResult.Blocked(listOf(ImportBlocker.EmptySheet)), emptyResult)
        assertEquals(Cost("roll", 200_000), s.get("p1")!!.currentCost)

        vm.load(
            "s1",
            ByteArrayInputStream(
                XlsxFixture.build(
                    listOf(
                        listOf("BAD", "Lỗi", "liên hệ"),
                        listOf("D25", "Dây", 220000),
                    ),
                ),
            ),
        )
        vm.setMapping(ColumnMapping(0, 0, 1, 2, null))
        assertEquals(1, vm.state.value.skipped.size)
        vm.toggle("p1", true)
        val okResult = vm.apply()
        assertEquals(ImportCommitResult.Applied(1), okResult)
        assertEquals(Cost("roll", 220_000), s.get("p1")!!.currentCost)
    }
}
