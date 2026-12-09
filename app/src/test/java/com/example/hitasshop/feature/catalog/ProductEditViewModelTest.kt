package com.example.hitasshop.feature.catalog

import com.example.hitasshop.data.memory.InMemoryStore
import com.example.hitasshop.domain.Fixtures
import com.example.hitasshop.domain.model.Product
import com.example.hitasshop.domain.repo.CostUpdate
import com.example.hitasshop.domain.repo.ProductRepository
import com.example.hitasshop.domain.repo.StockAdjustmentWrite
import com.example.hitasshop.domain.repo.SupplierCodeLink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProductEditViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun vm(store: InMemoryStore = InMemoryStore()) = ProductEditViewModel(store, null) to store

    @Test
    fun `saves a roll and metre product`() = runTest {
        val (vm, store) = vm()
        vm.setName("Dây điện 2.5")
        vm.setCategory("Đồ điện")
        vm.addUnit("cm", 1)
        vm.addUnit("m", 100)
        vm.addUnit("cuộn", 1000)
        vm.setPurchaseUnit(vm.state.value.units.first { it.name == "cuộn" }.id)
        val r = vm.save() as SaveResult.Saved
        assertEquals(3, store.get(r.id)!!.units.size)
    }

    @Test
    fun `rejects duplicate unit names and missing base unit`() = runTest {
        val (vm, _) = vm()
        vm.setName("X")
        vm.addUnit("m", 100)
        assertTrue(vm.save() is SaveResult.Invalid)
        vm.addUnit("cm", 1)
        vm.addUnit("M", 50)
        assertTrue(vm.save() is SaveResult.Invalid)
    }

    @Test
    fun `editing keeps stock fields`() = runTest {
        val store = InMemoryStore().also { it.upsert(Fixtures.wire()) }
        val vm = ProductEditViewModel(store, "p1")
        vm.setName("Dây điện 2.5 mm")
        vm.save()
        assertEquals(2500L, store.get("p1")!!.stockBase)
    }

    @Test
    fun `editing existing product calls updateDetails without upsert, creating calls upsert`() = runTest {
        val backing = InMemoryStore().also { it.upsert(Fixtures.wire()) }
        var upsertCalls = 0
        var updateDetailsCalls = 0
        val spy = object : ProductRepository {
            override fun observeAll(): Flow<List<Product>> = backing.observeAll()
            override suspend fun get(id: String): Product? = backing.get(id)
            override suspend fun upsert(product: Product): String {
                upsertCalls++
                return backing.upsert(product)
            }
            override suspend fun updateDetails(product: Product) {
                updateDetailsCalls++
                backing.updateDetails(product)
            }
            override suspend fun createMissing(products: List<Product>): Int = backing.createMissing(products)
            override suspend fun updateCosts(updates: List<CostUpdate>) = backing.updateCosts(updates)
            override suspend fun linkSupplierCode(productId: String, supplierId: String, code: String) =
                backing.linkSupplierCode(productId, supplierId, code)
            override suspend fun adjustStock(productId: String, deltaBase: Long, deltaValue: Long, note: String) =
                backing.adjustStock(productId, deltaBase, deltaValue, note)
            override suspend fun applyPriceImport(updates: List<CostUpdate>, links: List<SupplierCodeLink>) =
                backing.applyPriceImport(updates, links)
            override suspend fun applyStockImport(newProducts: List<Product>, adjustments: List<StockAdjustmentWrite>) =
                backing.applyStockImport(newProducts, adjustments)
        }

        val editVm = ProductEditViewModel(spy, "p1")
        editVm.setName("Dây điện mới")
        editVm.save()
        assertEquals(1, updateDetailsCalls)
        assertEquals(0, upsertCalls)

        val createVm = ProductEditViewModel(spy, null)
        createVm.setName("Hàng mới")
        createVm.addUnit("cái", 1)
        createVm.save()
        assertEquals(1, upsertCalls)
    }
}
