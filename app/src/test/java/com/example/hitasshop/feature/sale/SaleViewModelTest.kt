package com.example.hitasshop.feature.sale

import com.example.hitasshop.data.memory.InMemoryStore
import com.example.hitasshop.domain.Fixtures
import com.example.hitasshop.domain.PriceResolver
import com.example.hitasshop.domain.SaleError
import com.example.hitasshop.domain.SaleOutcome
import com.example.hitasshop.domain.model.Customer
import com.example.hitasshop.domain.model.PriceTier
import com.example.hitasshop.domain.model.SaleInvoice
import com.example.hitasshop.domain.repo.CommitResult
import com.example.hitasshop.domain.repo.SaleRepository
import com.example.hitasshop.feature.purchase.SubmitResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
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
    fun `selecting a customer switches to their default tier`() = runTest {
        val v = vm(seeded())
        v.selectCustomer("c1")
        assertEquals(PriceTier.CONTRACTOR, v.state.value.tier)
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
}
