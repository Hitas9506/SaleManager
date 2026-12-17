package com.example.salemanager.feature.sale

import com.example.salemanager.data.memory.InMemoryStore
import com.example.salemanager.domain.Fixtures
import com.example.salemanager.domain.PriceResolver
import com.example.salemanager.domain.QuickAddResult
import com.example.salemanager.domain.SaleError
import com.example.salemanager.domain.SaleOutcome
import com.example.salemanager.domain.model.Customer
import com.example.salemanager.domain.model.PriceTier
import com.example.salemanager.domain.model.SaleInvoice
import com.example.salemanager.domain.repo.CommitResult
import com.example.salemanager.domain.repo.SaleRepository
import com.example.salemanager.feature.purchase.SubmitResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class SaleViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun seeded() = InMemoryStore().also {
        runBlocking {
            it.upsert(Fixtures.wire())
            it.upsert(Customer("c1", "Anh Ba", defaultTier = PriceTier.CONTRACTOR))
        }
    }

    private fun vm(s: InMemoryStore, sales: SaleRepository = s) = SaleViewModel(
        products = s,
        customers = s,
        sales = sales,
        clock = Clock.fixed(Instant.parse("2026-12-05T03:00:00Z"), ZoneOffset.UTC),
        random = Random(1),
    )

    private class FlakySales(private val delegate: SaleRepository) : SaleRepository {
        val numbers = mutableListOf<String>()
        private var failed = false
        override suspend fun commit(ok: SaleOutcome.Ok): CommitResult {
            numbers += ok.invoice.number
            if (!failed) {
                failed = true
                return CommitResult.Failed(IOException("network error"))
            }
            return delegate.commit(ok)
        }
        override suspend fun getSale(id: String): SaleInvoice? = delegate.getSale(id)
        override fun observeSalesBetween(from: Instant, to: Instant): Flow<List<SaleInvoice>> =
            delegate.observeSalesBetween(from, to)
    }

    private class GatedSales(
        private val delegate: SaleRepository,
        private val gate: CompletableDeferred<Unit>,
    ) : SaleRepository {
        var calls = 0
        override suspend fun commit(ok: SaleOutcome.Ok): CommitResult {
            calls++
            gate.await()
            return delegate.commit(ok)
        }
        override suspend fun getSale(id: String): SaleInvoice? = delegate.getSale(id)
        override fun observeSalesBetween(from: Instant, to: Instant): Flow<List<SaleInvoice>> =
            delegate.observeSalesBetween(from, to)
    }

    @Test
    fun `selecting a customer keeps single default retail tier`() = runTest {
        val v = vm(seeded())
        v.selectCustomer("c1")
        assertEquals(PriceTier.RETAIL, v.state.value.tier)
    }

    @Test
    fun `price override survives a tier change and does not touch the stored price`() = runTest {
        val s = seeded()
        val v = vm(s)
        v.addLine("p1", "m", "3")
        v.overridePrice(0, 20_000)
        v.setTier(PriceTier.RETAIL)
        assertEquals(20_000L, v.state.value.lines[0].unitPrice)
        assertTrue(v.state.value.lines[0].isOverridden)
        assertEquals(25_000L, PriceResolver.price(s.get("p1")!!, "m", PriceTier.RETAIL))
    }

    @Test
    fun `preview shows insufficient stock before submitting`() = runTest {
        val v = vm(seeded())
        v.addLine("p1", "roll", "3")
        assertTrue((v.state.value.preview as SaleOutcome.Rejected).error is SaleError.InsufficientStock)
    }

    @Test
    fun `submit commits the sale and reduces stock`() = runTest {
        val s = seeded()
        val v = vm(s)
        v.addLine("p1", "roll", "1")
        v.addLine("p1", "m", "3")
        assertTrue(v.submit() is SubmitResult.Saved)
        assertEquals(1200L, s.get("p1")!!.stockBase)
    }

    @Test
    fun `a failed submit keeps the invoice number so the retry cannot double sell`() = runTest {
        val s = seeded()
        val flaky = FlakySales(s)
        val v = vm(s, flaky)
        v.addLine("p1", "roll", "1")
        assertTrue(v.submit() is SubmitResult.Failed)
        assertTrue(v.submit() is SubmitResult.Saved)
        assertEquals(1, flaky.numbers.distinct().size)
        assertEquals(1500L, s.get("p1")!!.stockBase)
    }

    @Test
    fun `a second submit while the first is running does not reach the repository`() = runTest {
        val s = seeded()
        val gate = CompletableDeferred<Unit>()
        val gated = GatedSales(s, gate)
        val v = vm(s, gated)
        v.addLine("p1", "roll", "1")
        val first = async { v.submit() }
        runCurrent()
        assertTrue(v.submit() is SubmitResult.Failed)
        gate.complete(Unit)
        assertTrue(first.await() is SubmitResult.Saved)
        assertEquals(1, gated.calls)
    }

    @Test
    fun `tap adds one default unit and a second tap joins the same line`() = runTest {
        val v = vm(seeded())
        v.tap("p1")
        v.tap("p1")
        assertEquals(1, v.state.value.lines.size)
        assertEquals("m", v.state.value.lines[0].unitId)
        assertEquals(200L, v.state.value.lines[0].qtyBase)
    }

    @Test
    fun `step down to zero removes the line and step keeps an overridden price`() = runTest {
        val v = vm(seeded())
        v.tap("p1")
        v.overridePrice(0, 20_000)
        v.step(0, +1)
        assertEquals(20_000L, v.state.value.lines[0].unitPrice)
        assertEquals(200L, v.state.value.lines[0].qtyBase)
        v.step(0, -1)
        v.step(0, -1)
        assertTrue(v.state.value.lines.isEmpty())
    }

    @Test
    fun `changing unit resets to one unit of the new unit with its list price`() = runTest {
        val v = vm(seeded())
        v.tap("p1")
        v.step(0, +2)
        v.setLineUnit(0, "roll")
        assertEquals(1000L, v.state.value.lines[0].qtyBase)
        assertEquals(230_000L, v.state.value.lines[0].listPrice)
    }

    @Test
    fun `tap in another unit creates a second line`() = runTest {
        val v = vm(seeded())
        v.tap("p1")
        v.setLineUnit(0, "roll")
        v.tap("p1")
        assertEquals(2, v.state.value.lines.size)
    }

    @Test
    fun `out of stock product can be tapped and the preview explains why`() = runTest {
        val s = seeded().also { it.upsert(Fixtures.wire(stockBase = 0, stockValue = 0).copy(id = "p2", name = "Hết")) }
        val v = vm(s)
        v.tap("p2")
        assertEquals(1, v.state.value.lines.size)
        assertTrue((v.state.value.preview as SaleOutcome.Rejected).error is SaleError.InsufficientStock)
    }

    @Test
    fun `catalog rows show default price, cart count and follow the search`() = runTest {
        val v = vm(seeded())
        advanceUntilIdle()
        assertEquals("25.000đ/m", v.state.value.catalog.single().priceText)
        v.tap("p1")
        v.tap("p1")
        advanceUntilIdle()
        assertEquals("2", v.state.value.catalog.single().cartCount)
        v.setQuery("zzz")
        advanceUntilIdle()
        assertTrue(v.state.value.catalog.isEmpty())
        v.setQuery("")
        advanceUntilIdle()
        assertEquals("25.000đ/m", v.state.value.catalog.single().priceText)
    }

    @Test
    fun `retrying with unchanged cart keeps pending invoice number`() = runTest {
        val s = seeded()
        val flaky = FlakySales(s)
        val v = vm(s, flaky)
        v.tap("p1")
        assertTrue(v.submit() is SubmitResult.Failed)
        assertTrue(v.submit() is SubmitResult.Saved)
        assertEquals(1, flaky.numbers.distinct().size)
    }

    @Test
    fun `quick add creates a customer with retail tier and selects it`() = runTest {
        val s = seeded()
        val v = vm(s)
        val r = v.quickAddCustomer("  Anh Tư ") as QuickAddResult.Created
        assertEquals("Anh Tư", r.item.name)
        assertEquals(PriceTier.RETAIL, s.getCustomer(r.item.id)!!.defaultTier)
        assertEquals(r.item.id, v.state.value.selectedCustomerId)
    }

    @Test
    fun `a name that already exists ignoring case and accents selects the old customer`() = runTest {
        val s = seeded()
        val v = vm(s)
        val r = v.quickAddCustomer("anh ba") as QuickAddResult.Existing
        assertEquals("c1", r.item.id)
        assertEquals(1, s.observeCustomers().first().size)
    }

    @Test
    fun `blank name creates nothing and matches follow the query`() = runTest {
        val s = seeded()
        val v = vm(s)
        assertEquals(QuickAddResult.BlankName, v.quickAddCustomer("   "))
        v.setCustomerQuery("ba")
        advanceUntilIdle()
        assertEquals(listOf("c1"), v.state.value.customerMatches.map { it.id })
        assertTrue(v.state.value.canQuickAdd)
        v.setCustomerQuery("Anh Ba")
        advanceUntilIdle()
        assertFalse(v.state.value.canQuickAdd)
    }

    @Test
    fun `credit needs a customer, starts at zero paid and resets when the customer is cleared`() = runTest {
        val v = vm(seeded())
        v.tap("p1")
        v.setOnCredit(true)
        assertFalse(v.state.value.onCredit)
        v.selectCustomer("c1")
        v.setOnCredit(true)
        assertEquals(0L, v.state.value.paid)
        assertEquals(v.state.value.total, v.state.value.debt)
        v.selectCustomer(null)
        assertFalse(v.state.value.onCredit)
        assertEquals(v.state.value.total, v.state.value.paid)
    }

    @Test
    fun `submit with credit and prepayment creates debt and customer`() = runTest {
        val s = seeded()
        val v = vm(s)
        v.tap("p1")
        v.setLineUnit(0, "roll")
        val res = v.submitWithDetails("Anh Tư", isCredit = true, prepaymentAmount = 100_000L)
        assertTrue(res is SubmitResult.Saved)
        assertEquals(0L, v.state.value.total)
        val c = s.observeCustomers().first().first { it.name == "Anh Tư" }
        assertEquals(130_000L, c.balance)
        val inv = s.getSale((res as SubmitResult.Saved).number)!!
        assertEquals("Anh Tư", inv.customerName)
        assertEquals(100_000L, inv.paid)
        assertEquals(130_000L, inv.debt)
    }

    @Test
    fun `submit with credit requires customer name or selected customer`() = runTest {
        val s = seeded()
        val v = vm(s)
        v.tap("p1")
        val res = v.submitWithDetails("", isCredit = true, prepaymentAmount = null)
        assertTrue(res is SubmitResult.Failed)
        assertEquals(1, s.observeCustomers().first().size)
    }

    @Test
    fun `submitWithDetails uses selectedCustomerId when name input is blank`() = runTest {
        val s = seeded()
        val cid = s.upsert(Customer("", "Chú Năm"))
        val v = vm(s)
        advanceUntilIdle()
        v.selectCustomer(cid)
        v.tap("p1")
        v.setLineUnit(0, "roll")
        val res = v.submitWithDetails("", isCredit = true, prepaymentAmount = 30_000L)
        assertTrue(res is SubmitResult.Saved)
        val inv = s.getSale((res as SubmitResult.Saved).number)!!
        assertEquals(cid, inv.customerId)
        assertEquals("Chú Năm", inv.customerName)
        assertEquals(200_000L, inv.debt)
    }

    @Test
    fun `submitWithDetails does not create customer when invoice is rejected`() = runTest {
        val s = seeded()
        val v = vm(s)
        v.tap("p1")
        v.setLineUnit(0, "roll")
        v.setLineQty(0, "3") // exceeds 2.5 rolls in stock
        val res = v.submitWithDetails("Khách Mới", isCredit = true, prepaymentAmount = 0L)
        assertTrue(res is SubmitResult.Failed)
        assertTrue(s.observeCustomers().first().none { it.name == "Khách Mới" })
    }

    @Test
    fun `setPaid rejects negative amount`() = runTest {
        val v = vm(seeded())
        v.tap("p1")
        v.setPaid("-5")
        assertEquals("Tiền thu không hợp lệ. Nhập số từ 0 trở lên.", v.state.value.error)
        assertEquals(25_000L, v.state.value.paid)
    }

    @Test
    fun `product missing retail price shows no price instead of contractor fallback`() = runTest {
        val contractorOnly = Fixtures.wire().copy(
            id = "p_con",
            name = "Hàng giá thợ",
            prices = listOf(com.example.salemanager.domain.model.PriceRule("roll", PriceTier.CONTRACTOR, com.example.salemanager.domain.model.PriceKind.FIXED, 200_000L)),
        )
        val s = InMemoryStore().also { it.upsert(contractorOnly) }
        val v = vm(s)
        advanceUntilIdle()
        assertEquals("Chưa có giá", v.state.value.catalog.single().priceText)
        v.tap("p_con")
        assertEquals(0L, v.state.value.lines.single().unitPrice)
        assertTrue((v.state.value.preview as SaleOutcome.Rejected).error is SaleError.NoPrice)
    }

    @Test
    fun `pendingNumber is regenerated when cart changes after failed commit`() = runTest {
        var failNext = true
        val attemptedNumbers = mutableListOf<String>()
        val backing = seeded()
        val flakySales = object : SaleRepository by backing {
            override suspend fun commit(outcome: SaleOutcome.Ok): CommitResult {
                attemptedNumbers += outcome.invoice.number
                return if (failNext) {
                    failNext = false
                    CommitResult.Failed(IOException("network"))
                } else {
                    backing.commit(outcome)
                }
            }
        }
        val fixedClock = Clock.fixed(Instant.parse("2026-12-05T03:00:00Z"), ZoneOffset.UTC)
        val v = SaleViewModel(backing, backing, flakySales, fixedClock, Random(1))
        advanceUntilIdle()
        v.tap("p1")
        val firstFail = v.submit()
        assertTrue(firstFail is SubmitResult.Failed)

        // Change cart content -> should generate a fresh invoice number
        v.tap("p1")
        val secondOk = v.submit() as SubmitResult.Saved
        assertEquals(2, attemptedNumbers.size)
        assertTrue(attemptedNumbers[0] != attemptedNumbers[1])
        assertEquals(attemptedNumbers[1], secondOk.number)
    }

    @Test
    fun `submit without credit records customer name and zero debt`() = runTest {
        val s = seeded()
        val v = vm(s)
        v.tap("p1")
        val res = v.submitWithDetails("Anh Tư", isCredit = false, prepaymentAmount = null)
        assertTrue(res is SubmitResult.Saved)
        val inv = s.getSale((res as SubmitResult.Saved).number)!!
        assertEquals("Anh Tư", inv.customerName)
        assertEquals(25_000L, inv.paid)
        assertEquals(0L, inv.debt)
    }

    @Test
    fun `loadLines merges the same product and unit and keeps over-stock visible`() = runTest {
        val v = vm(seeded())
        v.loadLines(
            listOf(
                com.example.salemanager.domain.SaleDraftLine("p1", "roll", 1000),
                com.example.salemanager.domain.SaleDraftLine("p1", "roll", 2000),
            ),
        )
        assertEquals(1, v.state.value.lines.size)
        assertEquals(3000L, v.state.value.lines[0].qtyBase)
        assertEquals(230_000L, v.state.value.lines[0].unitPrice)
        assertFalse(v.state.value.lines[0].isOverridden)
        assertTrue((v.state.value.preview as SaleOutcome.Rejected).error is SaleError.InsufficientStock)
    }

    @Test
    fun `out of stock and negative stock products are hidden from sale catalog`() = runTest {
        val s = seeded().also {
            it.upsert(Fixtures.wire(stockBase = 0L, stockValue = 0L).copy(id = "p_zero", name = "Hàng hết"))
            it.upsert(Fixtures.wire(stockBase = -100L, stockValue = 0L).copy(id = "p_neg", name = "Hàng âm"))
        }
        val v = vm(s)
        advanceUntilIdle()
        assertEquals(listOf("p1"), v.state.value.catalog.map { it.product.id })
    }
}
