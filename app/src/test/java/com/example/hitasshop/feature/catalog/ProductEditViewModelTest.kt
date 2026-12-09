package com.example.hitasshop.feature.catalog

import com.example.hitasshop.data.memory.InMemoryStore
import com.example.hitasshop.domain.Fixtures
import com.example.hitasshop.domain.PriceResolver
import com.example.hitasshop.domain.catalog.UnitTemplate
import com.example.hitasshop.domain.model.PriceTier
import com.example.hitasshop.domain.model.Product
import com.example.hitasshop.domain.repo.ProductRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
            override suspend fun addAlias(productId: String, alias: String) = backing.addAlias(productId, alias)
            override suspend fun adjustStock(productId: String, deltaBase: Long, deltaValue: Long, note: String) =
                backing.adjustStock(productId, deltaBase, deltaValue, note)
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

    @Test
    fun `a quick-added product sells at all three tiers`() = runTest {
        val s = InMemoryStore()
        val vm = ProductEditViewModel(s, null)
        vm.setName("Dây mới")
        vm.applyTemplate(UnitTemplate.ROLL_METRE)
        vm.setRetailPrice("25.000")
        val p = s.get((vm.save() as SaveResult.Saved).id)!!
        PriceTier.entries.forEach {
            assertEquals(it.name, 25_000L, PriceResolver.price(p, "m", it))
        }
        assertEquals(0L, p.stockBase)
        assertNull(p.currentCost)
    }

    @Test
    fun `a customised tier follows the retail price by its percentage`() = runTest {
        val vm = ProductEditViewModel(InMemoryStore(), null)
        vm.setName("X")
        vm.applyTemplate(UnitTemplate.PIECE)
        vm.setRetailPrice("20.000")
        vm.setTierPercent(PriceTier.CONTRACTOR, -1000)
        vm.setRetailPrice("30.000")
        val rules = vm.state.value.prices.associate { it.tier to it.value }
        assertEquals(30_000L, rules[PriceTier.RETAIL])
        assertEquals(27_000L, rules[PriceTier.CONTRACTOR])
        assertEquals(30_000L, rules[PriceTier.WALK_IN])
    }

    @Test
    fun `blank name, zero price and unreadable price are rejected`() = runTest {
        val vm = ProductEditViewModel(InMemoryStore(), null)
        vm.applyTemplate(UnitTemplate.PIECE)
        assertTrue(vm.save() is SaveResult.Invalid)
        vm.setName("X")
        vm.setRetailPrice("0")
        assertTrue(vm.save() is SaveResult.Invalid)
        vm.setRetailPrice("abc")
        assertTrue(vm.save() is SaveResult.Invalid)
    }
}
