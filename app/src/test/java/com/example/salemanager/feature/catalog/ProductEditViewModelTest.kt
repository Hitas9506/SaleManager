package com.example.salemanager.feature.catalog

import com.example.salemanager.data.memory.InMemoryStore
import com.example.salemanager.domain.Fixtures
import com.example.salemanager.domain.PriceResolver
import com.example.salemanager.domain.catalog.UnitTemplate
import com.example.salemanager.domain.model.PriceTier
import com.example.salemanager.domain.model.Product
import com.example.salemanager.domain.repo.ProductRepository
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
    fun `edit calls updateDetails without upsert, creating calls upsert`() = runTest {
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
            override suspend fun delete(id: String) = backing.delete(id)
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
    fun `a quick-added product saves a single selling price rule`() = runTest {
        val s = InMemoryStore()
        val vm = ProductEditViewModel(s, null)
        vm.setName("Dây mới")
        vm.applyTemplate(UnitTemplate.ROLL_METRE)
        vm.setRetailPrice("25.000")
        val p = s.get((vm.save() as SaveResult.Saved).id)!!
        assertEquals(1, p.prices.size)
        assertEquals(PriceTier.RETAIL, p.prices.single().tier)
        assertEquals(25_000L, PriceResolver.defaultPrice(p, "m"))
        assertEquals(0L, p.stockBase)
        assertNull(p.currentCost)
    }

    @Test
    fun `updating the single selling price replaces existing retail rule`() = runTest {
        val vm = ProductEditViewModel(InMemoryStore(), null)
        vm.setName("X")
        vm.applyTemplate(UnitTemplate.PIECE)
        vm.setRetailPrice("20.000")
        vm.setRetailPrice("30.000")
        assertEquals(1, vm.state.value.prices.size)
        assertEquals(30_000L, vm.state.value.prices.single().value)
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

    @Test
    fun `location, imageKey and locationImageKey are persisted on create and update`() = runTest {
        val s = InMemoryStore()
        val createVm = ProductEditViewModel(s, null)
        createVm.setName("Ổ cắm")
        createVm.setLocation("Kệ B1")
        createVm.setImageKey("custom:test")
        createVm.setLocationImageKey("loc:test")
        createVm.applyTemplate(UnitTemplate.PIECE)
        createVm.setRetailPrice("15.000")
        val id = (createVm.save() as SaveResult.Saved).id
        val created = s.get(id)!!
        assertEquals("Kệ B1", created.location)
        assertEquals("custom:test", created.imageKey)
        assertEquals("loc:test", created.locationImageKey)

        val editVm = ProductEditViewModel(s, id)
        editVm.setLocation("Kệ C4")
        editVm.setLocationImageKey("loc:$id")
        editVm.save()
        val updated = s.get(id)!!
        assertEquals("Kệ C4", updated.location)
        assertEquals("loc:$id", updated.locationImageKey)
    }

    @Test
    fun `adding and removing aliases persists on create and edit`() = runTest {
        val (vm, s) = vm()
        vm.setName("Băng keo điện")
        vm.addUnit("cuộn", 1)
        vm.addAliases("băng keo nano, bk đen")
        val id = (vm.save() as SaveResult.Saved).id
        val created = s.get(id)!!
        assertTrue(created.aliases.contains("băng keo nano"))
        assertTrue(created.aliases.contains("bkd"))

        val editVm = ProductEditViewModel(s, id)
        editVm.removeAlias("bk đen")
        editVm.addAliases("băng keo 3m")
        editVm.save()
        val updated = s.get(id)!!
        assertTrue(updated.aliases.contains("băng keo 3m"))
        assertTrue(updated.aliases.none { it == "bk đen" })
    }
}
