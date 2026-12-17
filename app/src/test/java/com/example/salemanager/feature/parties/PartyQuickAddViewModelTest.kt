package com.example.salemanager.feature.parties

import com.example.salemanager.data.memory.InMemoryStore
import com.example.salemanager.domain.model.Customer
import com.example.salemanager.domain.model.PartyType
import com.example.salemanager.domain.model.PriceTier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class PartyQuickAddViewModelTest {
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
    fun `creates retail customer from name only`() = runTest {
        val s = InMemoryStore()
        val vm = PartyQuickAddViewModel(PartyType.CUSTOMER, s, s)
        vm.setName("Anh Hùng")

        val res = vm.save()
        assertTrue(res is PartyQuickAddResult.Created)
        val created = s.getCustomer((res as PartyQuickAddResult.Created).id)!!
        assertEquals("Anh Hùng", created.name)
        assertEquals(PriceTier.RETAIL, created.defaultTier)
    }

    @Test
    fun `duplicate folded name returns Existing without adding copy`() = runTest {
        val s = InMemoryStore().apply {
            upsert(Customer(id = "c1", name = "Anh Hùng"))
        }
        val vm = PartyQuickAddViewModel(PartyType.CUSTOMER, s, s)
        vm.setName("anh hung")

        val res = vm.save()
        assertTrue(res is PartyQuickAddResult.Existing)
        assertEquals("c1", (res as PartyQuickAddResult.Existing).id)
    }

    @Test
    fun `blank name and bad phone are rejected without writing`() = runTest {
        val s = InMemoryStore()
        val vm = PartyQuickAddViewModel(PartyType.CUSTOMER, s, s)

        assertEquals(PartyQuickAddResult.BlankName, vm.save())

        vm.setName("Chị Lan")
        vm.setPhone("abc12")
        val phoneRes = vm.save()
        assertTrue(phoneRes is PartyQuickAddResult.Invalid)
    }

    @Test
    fun `supplier needs only name`() = runTest {
        val s = InMemoryStore()
        val vm = PartyQuickAddViewModel(PartyType.SUPPLIER, s, s)
        vm.setName("Nhà phân phối Điện Quang")

        val res = vm.save()
        assertTrue(res is PartyQuickAddResult.Created)
        val created = s.getSupplier((res as PartyQuickAddResult.Created).id)!!
        assertEquals("Nhà phân phối Điện Quang", created.name)
    }
}
