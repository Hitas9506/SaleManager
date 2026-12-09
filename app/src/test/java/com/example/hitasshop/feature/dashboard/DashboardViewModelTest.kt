package com.example.hitasshop.feature.dashboard

import com.example.hitasshop.data.memory.InMemoryStore
import com.example.hitasshop.domain.DateRange
import com.example.hitasshop.domain.Fixtures
import com.example.hitasshop.domain.SaleBuilder
import com.example.hitasshop.domain.SaleDraft
import com.example.hitasshop.domain.SaleDraftLine
import com.example.hitasshop.domain.SaleOutcome
import com.example.hitasshop.domain.model.PriceTier
import com.example.hitasshop.domain.model.SaleInvoice
import com.example.hitasshop.domain.repo.CommitResult
import com.example.hitasshop.domain.repo.SaleRepository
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
        val vm = DashboardViewModel(s, s, Clock.systemUTC(), ZoneOffset.UTC)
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
        val vm = DashboardViewModel(spySales, s, clock, zone)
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

        val vm = DashboardViewModel(s, s, virtualClock, zone)
        val job = backgroundScope.launch(stdDispatcher) { vm.today.collect {} }
        runCurrent()
        assertEquals(230_000L, vm.today.value.revenue)

        advanceTimeBy(1_500L)
        runCurrent()
        assertEquals(0L, vm.today.value.revenue)
        job.cancel()
    }
}
