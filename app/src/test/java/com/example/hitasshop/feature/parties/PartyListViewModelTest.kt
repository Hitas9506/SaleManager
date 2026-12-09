package com.example.hitasshop.feature.parties

import com.example.hitasshop.data.memory.InMemoryStore
import com.example.hitasshop.domain.model.Customer
import com.example.hitasshop.domain.model.PriceTier
import com.example.hitasshop.domain.model.Supplier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PartyListViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private suspend fun store() = InMemoryStore().apply {
        upsert(Customer(id = "c1", name = "An", balance = 0L, defaultTier = PriceTier.RETAIL))
        upsert(Customer(id = "c2", name = "Bình", balance = 250_000L, defaultTier = PriceTier.CONTRACTOR))
        upsert(Customer(id = "c3", name = "Cường", balance = 100_000L, defaultTier = PriceTier.WALK_IN))
        upsert(Supplier(id = "s1", name = "Cadivi", balance = 500_000L))
        upsert(Supplier(id = "s2", name = "Sino", balance = 0L))
    }

    @Test
    fun `lists all customers with debtors first and computes total`() = runTest {
        val s = store()
        val vm = PartyListViewModel(s, s)
        advanceUntilIdle()

        val state = vm.state.value
        assertEquals(PartySegment.CUSTOMERS, state.segment)
        assertEquals(listOf("c2", "c3", "c1"), state.rows.map { it.id })
        assertEquals(350_000L, state.total)
        assertEquals(350_000L, state.totalReceivable)
        assertEquals(500_000L, state.totalPayable)
    }

    @Test
    fun `switches segment to suppliers and filters by folded query`() = runTest {
        val s = store()
        val vm = PartyListViewModel(s, s)
        vm.setSegment(PartySegment.SUPPLIERS)
        vm.setQuery("cad")
        advanceUntilIdle()

        assertEquals(listOf("s1"), vm.state.value.rows.map { it.id })
    }

    @Test
    fun `cycleTier updates tier cleanly while preserving latest balance`() = runTest {
        val s = store()
        val vm = PartyListViewModel(s, s)
        advanceUntilIdle()

        // Concurrent balance increase directly in store (mirrors sale commit or payment sync).
        val latest = s.getCustomer("c1")!!.copy(balance = 175_000L)
        s.upsert(latest)

        vm.cycleTier("c1")
        advanceUntilIdle()
        assertEquals(PriceTier.CONTRACTOR, s.getCustomer("c1")!!.defaultTier)
        assertEquals(175_000L, s.getCustomer("c1")!!.balance)

        vm.cycleTier("c1")
        advanceUntilIdle()
        assertEquals(PriceTier.WALK_IN, s.getCustomer("c1")!!.defaultTier)

        vm.cycleTier("c1")
        advanceUntilIdle()
        assertEquals(PriceTier.RETAIL, s.getCustomer("c1")!!.defaultTier)
        assertEquals(175_000L, s.getCustomer("c1")!!.balance)
    }
}
