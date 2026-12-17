package com.example.salemanager.feature.parties

import com.example.salemanager.data.memory.InMemoryStore
import com.example.salemanager.domain.Fixtures
import com.example.salemanager.domain.LedgerResult
import com.example.salemanager.domain.SaleBuilder
import com.example.salemanager.domain.SaleDraft
import com.example.salemanager.domain.SaleDraftLine
import com.example.salemanager.domain.SaleOutcome
import com.example.salemanager.domain.model.Customer
import com.example.salemanager.domain.model.PartyType
import com.example.salemanager.domain.model.PriceTier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class DebtInvoiceUiTest {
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
    fun `per-invoice debt selection allocates tagged payments accurately`() = runTest {
        val s = InMemoryStore().also {
            runBlocking {
                it.upsert(Fixtures.wire(stockBase = 10_000L, stockValue = 2_000_000L))
                it.upsert(Customer("c1", "Anh Ba", balance = 0L))
            }
        }
        val wire = s.get("p1")!!

        val inv1 = SaleBuilder.build(
            SaleDraft("c1", PriceTier.RETAIL, listOf(SaleDraftLine("p1", "roll", 1000L)), 100_000L),
            mapOf("p1" to wire),
            s.getCustomer("c1")!!,
            "HD-001",
            Instant.parse("2026-12-01T03:00:00Z"),
        ) as SaleOutcome.Ok
        runBlocking { s.commit(inv1) }

        val inv2 = SaleBuilder.build(
            SaleDraft("c1", PriceTier.RETAIL, listOf(SaleDraftLine("p1", "roll", 2000L)), 200_000L),
            mapOf("p1" to s.get("p1")!!),
            s.getCustomer("c1")!!,
            "HD-002",
            Instant.parse("2026-12-02T03:00:00Z"),
        ) as SaleOutcome.Ok
        runBlocking { s.commit(inv2) }

        val vm = PartyDetailViewModel(PartyType.CUSTOMER, "c1", s, s, s, Clock.fixed(Instant.now(), ZoneOffset.UTC))

        val invoices = vm.debtInvoices.first { it.size == 2 }
        val hd1 = invoices.first { it.invoice.number == "HD-001" }
        val hd2 = invoices.first { it.invoice.number == "HD-002" }
        assertEquals(130_000L, hd1.remainingDebt)
        assertEquals(260_000L, hd2.remainingDebt)

        val res = vm.paySelectedInvoices(listOf(hd2), "260000", "Trả đơn 2")
        assertTrue(res is LedgerResult.Ok)

        val afterPay = vm.debtInvoices.first { it.size == 1 }
        assertEquals("HD-001", afterPay.single().invoice.number)
        assertEquals(130_000L, afterPay.single().remainingDebt)

        val res2 = vm.paySelectedInvoices(afterPay, "130000", "")
        assertTrue(res2 is LedgerResult.Ok)
        val afterPay2 = vm.debtInvoices.first { it.isEmpty() }
        assertTrue(afterPay2.isEmpty())
    }
}
