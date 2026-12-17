package com.example.salemanager.feature.purchase

import com.example.salemanager.data.memory.InMemoryStore
import com.example.salemanager.domain.Fixtures
import com.example.salemanager.domain.PurchaseBuilder
import com.example.salemanager.domain.PurchaseDraft
import com.example.salemanager.domain.PurchaseDraftLine
import com.example.salemanager.domain.PurchaseOutcome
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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class PurchaseListViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
    private val now = Instant.parse("2026-12-16T08:00:00Z")
    private val clock = Clock.fixed(now, zone)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private suspend fun addPurchase(
        store: InMemoryStore,
        number: String,
        at: Instant,
    ) {
        val supplier = Supplier(id = "sup_default", name = "Kho tổng")
        store.upsert(supplier)
        val ok = PurchaseBuilder.build(
            draft = PurchaseDraft(
                supplierId = supplier.id,
                lines = listOf(PurchaseDraftLine("p1", "roll", 1000L, 180_000L)),
                paid = 180_000L,
            ),
            products = mapOf("p1" to store.get("p1")!!),
            supplier = supplier,
            number = number,
            now = at,
        ) as PurchaseOutcome.Ok
        store.commit(ok)
    }

    @Test
    fun `filters by date presets, custom range, query, and deletes permanently`() = runTest {
        val store = InMemoryStore().apply {
            upsert(Fixtures.wire(stockBase = 1_000L))
        }
        addPurchase(store, "PN-NOV", Instant.parse("2026-11-20T08:00:00Z"))
        addPurchase(store, "PN-DEC10", Instant.parse("2026-12-10T08:00:00Z"))
        addPurchase(store, "PN-TODAY", Instant.parse("2026-12-16T05:00:00Z"))

        val vm = PurchaseListViewModel(store, clock, zone, dispatcher)
        assertEquals(listOf("PN-TODAY", "PN-DEC10", "PN-NOV"), vm.state.value.purchases.map { it.number })
        assertEquals(0, vm.state.value.activeFilterCount)

        vm.setDateFilter(PurchaseDateFilter.TODAY)
        assertEquals(listOf("PN-TODAY"), vm.state.value.purchases.map { it.number })
        assertEquals(1, vm.state.value.activeFilterCount)

        vm.setDateFilter(PurchaseDateFilter.WEEK)
        assertEquals(listOf("PN-TODAY", "PN-DEC10"), vm.state.value.purchases.map { it.number })

        vm.setDateFilter(PurchaseDateFilter.THIS_MONTH)
        assertEquals(listOf("PN-TODAY", "PN-DEC10"), vm.state.value.purchases.map { it.number })

        vm.setDateFilter(PurchaseDateFilter.LAST_MONTH)
        assertEquals(listOf("PN-NOV"), vm.state.value.purchases.map { it.number })

        vm.setCustomDateRange(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 12))
        assertEquals(listOf("PN-DEC10"), vm.state.value.purchases.map { it.number })
        assertEquals(PurchaseDateFilter.CUSTOM, vm.state.value.dateFilter)

        vm.resetFilters()
        assertEquals(0, vm.state.value.activeFilterCount)

        vm.setQuery("day dien")
        assertEquals(3, vm.state.value.purchases.size)
        vm.setQuery("PN-NOV")
        assertEquals(listOf("PN-NOV"), vm.state.value.purchases.map { it.number })
        vm.setQuery("")

        assertNotNull(store.getPurchase("PN-DEC10"))
        assertEquals(true, vm.deletePurchase("PN-DEC10"))
        assertNull(store.getPurchase("PN-DEC10"))
        assertEquals(listOf("PN-TODAY", "PN-NOV"), vm.state.value.purchases.map { it.number })
    }
}
