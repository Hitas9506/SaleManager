package com.example.salemanager.feature.purchase

import com.example.salemanager.data.memory.InMemoryStore
import com.example.salemanager.domain.Fixtures
import com.example.salemanager.domain.QuickAddResult
import com.example.salemanager.domain.PurchaseOutcome
import com.example.salemanager.domain.model.PurchaseInvoice
import com.example.salemanager.domain.model.Supplier
import com.example.salemanager.domain.repo.CommitResult
import com.example.salemanager.domain.repo.PurchaseRepository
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class PurchaseViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun setup() = InMemoryStore().also {
        runBlocking {
            it.upsert(Fixtures.wire(0, 0).copy(currentCost = null))
            it.upsert(Supplier("s1", "Cadivi"))
        }
    }

    private fun vm(s: InMemoryStore, purchases: PurchaseRepository = s) = PurchaseViewModel(
        products = s,
        suppliers = s,
        purchases = purchases,
        clock = Clock.fixed(Instant.parse("2026-12-05T03:00:00Z"), ZoneOffset.UTC),
        random = Random(1),
    )

    private class FlakyPurchases(private val delegate: PurchaseRepository) : PurchaseRepository {
        val numbers = mutableListOf<String>()
        private var failed = false
        override suspend fun commit(ok: PurchaseOutcome.Ok): CommitResult {
            numbers += ok.invoice.number
            if (!failed) {
                failed = true
                return CommitResult.Failed(IOException("network error"))
            }
            return delegate.commit(ok)
        }
        override fun observePurchasesBetween(from: Instant, to: Instant): Flow<List<PurchaseInvoice>> =
            delegate.observePurchasesBetween(from, to)
    }

    private class GatedPurchases(
        private val delegate: PurchaseRepository,
        private val gate: CompletableDeferred<Unit>,
    ) : PurchaseRepository {
        var calls = 0
        override suspend fun commit(ok: PurchaseOutcome.Ok): CommitResult {
            calls++
            gate.await()
            return delegate.commit(ok)
        }
        override fun observePurchasesBetween(from: Instant, to: Instant): Flow<List<PurchaseInvoice>> =
            delegate.observePurchasesBetween(from, to)
    }

    @Test
    fun `bad quantity text is rejected and no line is added`() = runTest {
        val v = vm(setup())
        v.selectSupplier("s1")
        v.addLine("p1", "m", "0,005", "25000")
        assertTrue(v.state.value.lines.isEmpty())
        assertNotNull(v.state.value.error)
    }

    @Test
    fun `submit commits stock cost and supplier debt`() = runTest {
        val s = setup()
        val v = vm(s)
        v.selectSupplier("s1")
        v.addLine("p1", "roll", "1", "200000")
        v.setPaid("150000")
        assertTrue(v.submit() is SubmitResult.Saved)
        assertEquals(1000L, s.get("p1")!!.stockBase)
        assertEquals(50_000L, s.getSupplier("s1")!!.balance)
    }

    @Test
    fun `a failed submit keeps the invoice number so the retry cannot double buy`() = runTest {
        val s = setup()
        val flaky = FlakyPurchases(s)
        val v = vm(s, flaky)
        v.selectSupplier("s1")
        v.addLine("p1", "roll", "1", "200000")
        assertTrue(v.submit() is SubmitResult.Failed)
        assertTrue(v.submit() is SubmitResult.Saved)
        assertEquals(1, flaky.numbers.distinct().size)
        assertEquals(1000L, s.get("p1")!!.stockBase)
    }

    @Test
    fun `a second submit while the first is running does not reach the repository`() = runTest {
        val s = setup()
        val gate = CompletableDeferred<Unit>()
        val gated = GatedPurchases(s, gate)
        val v = vm(s, gated)
        v.selectSupplier("s1")
        v.addLine("p1", "roll", "1", "200000")
        val first = async { v.submit() }
        runCurrent()
        assertTrue(v.submit() is SubmitResult.Failed)
        gate.complete(Unit)
        assertTrue(first.await() is SubmitResult.Saved)
        assertEquals(1, gated.calls)
    }

    private fun seededWithCost() = InMemoryStore().also {
        runBlocking {
            it.upsert(Fixtures.wire())
            it.upsert(Supplier("s1", "Cadivi"))
        }
    }

    @Test
    fun `tap adds one purchase unit with the current cost prefilled and joins on repeat`() = runTest {
        val s = seededWithCost()
        val v = vm(s)
        v.selectSupplier("s1")
        v.tap("p1")
        v.tap("p1")

        val l = v.state.value.lines.single()
        assertEquals("roll", l.unitId)
        assertEquals(2000L, l.qtyBase)
        assertEquals(200_000L, l.unitCost)
        assertEquals(400_000L, l.lineTotal)
        assertEquals(400_000L, v.state.value.total)
    }

    @Test
    fun `a product without a known cost adds a line that blocks saving until a cost is typed`() = runTest {
        val s = seededWithCost().also {
            it.upsert(Fixtures.wire().copy(id = "p2", name = "Mới", currentCost = null))
        }
        val v = vm(s)
        v.selectSupplier("s1")
        v.tap("p2")

        assertTrue(v.submit() is SubmitResult.Failed)
        v.setCost(0, "180000")
        assertEquals(180_000L, v.state.value.lines.single().lineTotal)
        assertEquals(180_000L, v.state.value.total)
        assertTrue(v.submit() is SubmitResult.Saved)
    }

    @Test
    fun `step down to zero removes the line`() = runTest {
        val v = vm(seededWithCost())
        v.selectSupplier("s1")
        v.tap("p1")
        v.step(0, -1)

        assertTrue(v.state.value.lines.isEmpty())
    }

    @Test
    fun `quick add supplier creates once and selects`() = runTest {
        val s = seededWithCost()
        val v = vm(s)

        val r = v.quickAddSupplier(" Thịnh Phát ") as QuickAddResult.Created<Supplier>
        assertEquals(r.item.id, v.state.value.selectedSupplierId)
        assertTrue(v.quickAddSupplier("thinh phat") is QuickAddResult.Existing<*>)
    }

    @Test
    fun `loadLines merges duplicate product-unit rows and auto-selects matching supplier`() = runTest {
        val v = vm(seededWithCost())
        v.loadLines(
            draftLines = listOf(
                com.example.salemanager.domain.PurchaseDraftLine("p1", "roll", 1000L, 190_000L),
                com.example.salemanager.domain.PurchaseDraftLine("p1", "roll", 2000L, 195_000L),
            ),
            supplierName = "cadivi",
        )
        assertEquals("s1", v.state.value.selectedSupplierId)
        val line = v.state.value.lines.single()
        assertEquals(3000L, line.qtyBase)
        assertEquals(195_000L, line.unitCost)
        assertEquals(585_000L, v.state.value.total)
    }

    @Test
    fun `setCost and setDiscount compute net unitCost and submit discounted total and debt`() = runTest {
        val s = seededWithCost()
        val v = vm(s)
        v.selectSupplier("s1")
        v.tap("p1")
        v.setCost(0, "128000")
        v.setDiscount(0, "52")

        val line = v.state.value.lines.single()
        assertEquals(128_000L, line.grossUnitCost)
        assertEquals(52.0, line.discountPercent, 1e-6)
        assertEquals("52", line.discountText)
        assertEquals(61_440L, line.unitCost)
        assertEquals(61_440L, line.lineTotal)
        assertEquals(61_440L, v.state.value.total)

        v.setPaid("50000")
        assertTrue(v.submit() is SubmitResult.Saved)
        assertEquals(11_440L, s.getSupplier("s1")!!.balance)
    }

    @Test
    fun `loadLines preserves grossUnitCost and discountPercent`() = runTest {
        val v = vm(seededWithCost())
        v.loadLines(
            draftLines = listOf(
                com.example.salemanager.domain.PurchaseDraftLine(
                    productId = "p1",
                    unitId = "roll",
                    qtyBase = 2000L,
                    unitCost = 61_440L,
                    grossUnitCost = 128_000L,
                    discountPercent = 52.0,
                ),
            ),
            supplierName = "cadivi",
        )
        val line = v.state.value.lines.single()
        assertEquals(128_000L, line.grossUnitCost)
        assertEquals(52.0, line.discountPercent, 1e-6)
        assertEquals("52", line.discountText)
        assertEquals(61_440L, line.unitCost)
        assertEquals(122_880L, line.lineTotal)
    }

    @Test
    fun `submit succeeds without selecting supplier by auto-creating default supplier`() = runTest {
        val s = InMemoryStore().also {
            it.upsert(Fixtures.wire(stockBase = 0L, stockValue = 0L))
        }
        val v = vm(s)
        v.tap("p1")
        assertTrue(v.submit() is SubmitResult.Saved)
        assertEquals(1000L, s.get("p1")!!.stockBase)
    }

    @Test
    fun `setCategory keeps preset categories even when exact string is absent or empty`() = runTest {
        val s = InMemoryStore().also {
            it.upsert(Fixtures.wire().copy(id = "p1", name = "Dây điện 2.5", category = "Đồ điện"))
            it.upsert(Fixtures.wire().copy(id = "p2", name = "Ống PVC 21", category = "Ống nước"))
        }
        val v = vm(s)

        v.setCategory("Đồ nước")
        assertEquals("Đồ nước", v.state.value.category)
        assertEquals(listOf("p2"), v.state.value.catalog.map { it.product.id })

        v.setCategory("Phụ kiện nhôm kính")
        assertEquals("Phụ kiện nhôm kính", v.state.value.category)
        assertTrue(v.state.value.catalog.isEmpty())

        v.setCategory("Các vật phẩm khác")
        assertEquals("Các vật phẩm khác", v.state.value.category)

        v.setCategory(null)
        assertEquals(2, v.state.value.catalog.size)
    }
}
