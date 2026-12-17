package com.example.salemanager.feature.invoice

import com.example.salemanager.data.memory.InMemoryStore
import com.example.salemanager.domain.Fixtures
import com.example.salemanager.domain.SaleBuilder
import com.example.salemanager.domain.SaleDraft
import com.example.salemanager.domain.SaleDraftLine
import com.example.salemanager.domain.SaleOutcome
import com.example.salemanager.domain.model.Customer
import com.example.salemanager.domain.model.PriceTier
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
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class InvoiceListViewModelTest {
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

    private suspend fun addSale(
        store: InMemoryStore,
        number: String,
        customerName: String,
        paid: Long,
        at: Instant,
    ) {
        val cust = Customer(id = "c_$number", name = customerName)
        store.upsert(cust)
        val ok = SaleBuilder.build(
            draft = SaleDraft(
                customerId = cust.id,
                tier = PriceTier.RETAIL,
                lines = listOf(SaleDraftLine("p1", "roll", 1000L)),
                paid = paid,
            ),
            products = mapOf("p1" to store.get("p1")!!),
            customer = cust,
            number = number,
            now = at,
        ) as SaleOutcome.Ok
        store.commit(ok)
    }

    @Test
    fun `filters by status, date range, and query while sorting newest first`() = runTest {
        val store = InMemoryStore().apply {
            upsert(Fixtures.wire(stockBase = 10_000L))
        }
        addSale(store, "HD-OLD", "Chú Sáu", paid = 230_000L, at = Instant.parse("2026-12-01T08:00:00Z"))
        addSale(store, "HD-WEEK", "Anh Ba", paid = 100_000L, at = Instant.parse("2026-12-12T08:00:00Z"))
        addSale(store, "HD-TODAY", "Chị Tư", paid = 230_000L, at = Instant.parse("2026-12-16T05:00:00Z"))

        val vm = InvoiceListViewModel(store, clock, zone, dispatcher)
        assertEquals(listOf("HD-TODAY", "HD-WEEK", "HD-OLD"), vm.state.value.invoices.map { it.number })

        vm.setStatusFilter(InvoiceStatusFilter.DEBT)
        assertEquals(listOf("HD-WEEK"), vm.state.value.invoices.map { it.number })

        vm.setStatusFilter(InvoiceStatusFilter.PAID)
        assertEquals(listOf("HD-TODAY", "HD-OLD"), vm.state.value.invoices.map { it.number })

        vm.setStatusFilter(InvoiceStatusFilter.ALL)
        vm.setDateFilter(InvoiceDateFilter.TODAY)
        assertEquals(listOf("HD-TODAY"), vm.state.value.invoices.map { it.number })

        vm.setDateFilter(InvoiceDateFilter.WEEK)
        assertEquals(listOf("HD-TODAY", "HD-WEEK"), vm.state.value.invoices.map { it.number })

        vm.setDateFilter(InvoiceDateFilter.ALL)
        vm.setQuery("chu sau")
        assertEquals(listOf("HD-OLD"), vm.state.value.invoices.map { it.number })

        vm.setQuery("day dien")
        assertEquals(3, vm.state.value.invoices.size)

        assertEquals(true, vm.deleteInvoice("HD-WEEK"))
        assertEquals(listOf("HD-TODAY", "HD-OLD"), vm.state.value.invoices.map { it.number })
    }

    @Test
    fun `filters by this month, last month, custom date range, and resetFilters`() = runTest {
        val store = InMemoryStore().apply {
            upsert(Fixtures.wire(stockBase = 10_000L))
        }
        addSale(store, "HD-NOV", "Cô Hai", paid = 230_000L, at = Instant.parse("2026-11-20T08:00:00Z"))
        addSale(store, "HD-DEC05", "Chú Bảy", paid = 230_000L, at = Instant.parse("2026-12-05T08:00:00Z"))
        addSale(store, "HD-DEC16", "Anh Năm", paid = 100_000L, at = Instant.parse("2026-12-16T05:00:00Z"))

        val vm = InvoiceListViewModel(store, clock, zone, dispatcher)

        vm.setDateFilter(InvoiceDateFilter.THIS_MONTH)
        assertEquals(listOf("HD-DEC16", "HD-DEC05"), vm.state.value.invoices.map { it.number })
        assertEquals(1, vm.state.value.activeFilterCount)

        vm.setDateFilter(InvoiceDateFilter.LAST_MONTH)
        assertEquals(listOf("HD-NOV"), vm.state.value.invoices.map { it.number })

        vm.setCustomDateRange(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 10))
        assertEquals(listOf("HD-DEC05"), vm.state.value.invoices.map { it.number })
        assertEquals(InvoiceDateFilter.CUSTOM, vm.state.value.dateFilter)

        vm.setStatusFilter(InvoiceStatusFilter.DEBT)
        assertEquals(2, vm.state.value.activeFilterCount)

        vm.resetFilters()
        assertEquals(0, vm.state.value.activeFilterCount)
        assertEquals(listOf("HD-DEC16", "HD-DEC05", "HD-NOV"), vm.state.value.invoices.map { it.number })
    }
}
