package com.example.salemanager.feature.dashboard

import com.example.salemanager.data.memory.InMemoryStore
import com.example.salemanager.domain.DateRange
import com.example.salemanager.domain.Fixtures
import com.example.salemanager.domain.PurchaseBuilder
import com.example.salemanager.domain.PurchaseDraft
import com.example.salemanager.domain.PurchaseDraftLine
import com.example.salemanager.domain.PurchaseOutcome
import com.example.salemanager.domain.SaleBuilder
import com.example.salemanager.domain.SaleDraft
import com.example.salemanager.domain.SaleDraftLine
import com.example.salemanager.domain.SaleOutcome
import com.example.salemanager.domain.model.PriceTier
import com.example.salemanager.domain.model.SaleInvoice
import com.example.salemanager.domain.model.Supplier
import com.example.salemanager.domain.repo.CommitResult
import com.example.salemanager.domain.repo.SaleRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelTest {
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
    fun `negative stock products need review`() = runTest {
        val s = InMemoryStore().also { it.upsert(Fixtures.wire(stockBase = -50, stockValue = 0)) }
        val vm = DashboardViewModel(s, s, s, Clock.systemUTC(), ZoneOffset.UTC)
        assertEquals(listOf("p1"), vm.needsReview.first { it.isNotEmpty() }.map { it.id })
    }

    @Test
    fun `queries exact DateRange bounds for today and month`() = runTest {
        val zone = ZoneId.of("Asia/Ho_Chi_Minh")
        val clock = Clock.fixed(Instant.parse("2026-12-06T03:00:00Z"), zone)
        val s = InMemoryStore()
        val observedRanges = mutableListOf<Pair<Instant, Instant>>()
        val spySales = object : SaleRepository {
            override suspend fun commit(ok: SaleOutcome.Ok): CommitResult = s.commit(ok)
            override suspend fun getSale(id: String): SaleInvoice? = s.getSale(id)
            override fun observeSalesBetween(from: Instant, to: Instant): Flow<List<SaleInvoice>> {
                observedRanges += from to to
                return s.observeSalesBetween(from, to)
            }
        }
        val vm = DashboardViewModel(spySales, s, s, clock, zone, dispatcher)
        vm.today.first()
        vm.thisMonth.first()

        val expectedDay = DateRange.ofDay(LocalDate.of(2026, 12, 6), zone)
        val expectedMonth = DateRange.ofMonth(YearMonth.of(2026, 12), zone)
        assertEquals(
            setOf(expectedDay.from to expectedDay.toExclusive, expectedMonth.from to expectedMonth.toExclusive),
            observedRanges.toSet(),
        )
    }

    @Test
    fun `today summary refreshes across local midnight`() = runTest {
        val stdDispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(stdDispatcher)
        val zone = ZoneId.of("Asia/Ho_Chi_Minh")
        // 2026-12-06 23:59:59+07:00
        val base = Instant.parse("2026-12-06T16:59:59Z")
        val virtualClock = object : Clock() {
            override fun getZone(): ZoneId = zone
            override fun withZone(zone: ZoneId): Clock = this
            override fun instant(): Instant = base.plusMillis(testScheduler.currentTime)
        }
        val s = InMemoryStore().also {
            it.upsert(Fixtures.wire(stockBase = 10_000L, stockValue = 2_000_000L))
        }
        val dec6Ok = SaleBuilder.build(
            SaleDraft(null, PriceTier.RETAIL, listOf(SaleDraftLine("p1", "roll", 1000)), 230_000),
            mapOf("p1" to s.get("p1")!!),
            null,
            "HD-DEC6",
            Instant.parse("2026-12-06T10:00:00Z"),
        ) as SaleOutcome.Ok
        s.commit(dec6Ok)

        val vm = DashboardViewModel(s, s, s, virtualClock, zone, stdDispatcher)
        val job = backgroundScope.launch(stdDispatcher) { vm.today.collect {} }
        runCurrent()
        assertEquals(230_000L, vm.today.value.revenue)

        advanceTimeBy(1_500L)
        runCurrent()
        assertEquals(0L, vm.today.value.revenue)
        job.cancel()
    }

    @Test
    fun `weeklyRevenue returns 7 daily points ending today`() = runTest {
        val zone = ZoneId.of("Asia/Ho_Chi_Minh")
        val clock = Clock.fixed(Instant.parse("2026-12-06T05:00:00Z"), zone)
        val s = InMemoryStore().also {
            it.upsert(Fixtures.wire(stockBase = 10_000L, stockValue = 2_000_000L))
        }
        val dec5 = SaleBuilder.build(
            SaleDraft(null, PriceTier.RETAIL, listOf(SaleDraftLine("p1", "roll", 1000)), 230_000),
            mapOf("p1" to s.get("p1")!!),
            null,
            "HD-DEC5",
            Instant.parse("2026-12-05T08:00:00Z"),
        ) as SaleOutcome.Ok
        s.commit(dec5)

        val vm = DashboardViewModel(s, s, s, clock, zone)
        val points = vm.weeklyRevenue.first { it.isNotEmpty() }
        assertEquals(7, points.size)
        assertEquals("30/11", points.first().label)
        assertEquals("06/12", points.last().label)
        assertEquals(230_000L, points[5].revenue)
        assertEquals(0L, points[6].revenue)
    }

    @Test
    fun `purchaseSpend aggregates today and month purchase totals`() = runTest {
        val zone = ZoneId.of("Asia/Ho_Chi_Minh")
        val clock = Clock.fixed(Instant.parse("2026-12-06T05:00:00Z"), zone)
        val supplier = Supplier("s1", "Ngọc Vinh")
        val s = InMemoryStore().also {
            it.upsert(Fixtures.wire(stockBase = 0L, stockValue = 0L))
            it.upsert(supplier)
        }
        val wire = s.get("p1")!!
        val dec2 = PurchaseBuilder.build(
            PurchaseDraft("s1", listOf(PurchaseDraftLine("p1", "roll", 2000L, 190_000L)), 380_000L),
            mapOf("p1" to wire),
            supplier,
            "NH-DEC2",
            Instant.parse("2026-12-02T04:00:00Z"),
        ) as PurchaseOutcome.Ok
        s.commit(dec2)

        val dec6 = PurchaseBuilder.build(
            PurchaseDraft("s1", listOf(PurchaseDraftLine("p1", "roll", 1000L, 195_000L)), 195_000L),
            mapOf("p1" to s.get("p1")!!),
            supplier,
            "NH-DEC6",
            Instant.parse("2026-12-06T04:00:00Z"),
        ) as PurchaseOutcome.Ok
        s.commit(dec6)

        val vm = DashboardViewModel(s, s, s, clock, zone)
        val summary = vm.purchaseSpend.first { it.monthCount == 2 }
        assertEquals(195_000L, summary.todayTotal)
        assertEquals(1, summary.todayCount)
        assertEquals(575_000L, summary.monthTotal)
        assertEquals(2, summary.monthCount)
    }
}
