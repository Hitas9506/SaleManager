package com.example.salemanager.feature.parties

import com.example.salemanager.data.memory.InMemoryStore
import com.example.salemanager.domain.LedgerResult
import com.example.salemanager.domain.model.Customer
import com.example.salemanager.domain.model.PartyType
import com.example.salemanager.domain.model.Payment
import com.example.salemanager.domain.model.Supplier
import com.example.salemanager.domain.repo.PaymentRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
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

@OptIn(ExperimentalCoroutinesApi::class)
class PartiesViewModelTest {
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
    fun `lists only people with a balance, biggest debt first, with totals`() = runTest {
        val s = InMemoryStore().also {
            it.upsert(Customer("c1", "A", balance = 100_000))
            it.upsert(Customer("c2", "B", balance = 300_000))
            it.upsert(Customer("c3", "C", balance = 0))
            it.upsert(Supplier("s1", "S", balance = 50_000))
        }
        val vm = PartiesViewModel(s, s)
        assertEquals(listOf("c2", "c1"), vm.customersOwing.first { it.isNotEmpty() }.map { it.id })
        assertEquals(400_000L, vm.totalReceivable.first { it > 0 })
        assertEquals(50_000L, vm.totalPayable.first { it > 0 })
    }

    @Test
    fun `partial payment and over payment`() = runTest {
        val s = InMemoryStore().also { it.upsert(Customer("c1", "A", balance = 100_000)) }
        val vm = PartyDetailViewModel(PartyType.CUSTOMER, "c1", s, Clock.systemUTC())
        assertEquals(LedgerResult.Ok(60_000), vm.pay("40000", "đợt 1"))
        assertEquals(LedgerResult.ExceedsBalance, vm.pay("70000", ""))
        assertEquals(LedgerResult.NonPositive, vm.pay("abc", ""))
    }

    @Test
    fun `a failed payment keeps the payment id so the retry cannot double deduct`() = runTest {
        val s = InMemoryStore().also { it.upsert(Customer("c1", "A", balance = 100_000)) }
        val spy = object : PaymentRepository {
            val ids = mutableListOf<String>()
            private var failed = false
            override suspend fun record(
                type: PartyType,
                partyId: String,
                amount: Long,
                note: String,
                now: Instant,
                paymentId: String,
            ): LedgerResult {
                ids += paymentId
                if (!failed) {
                    failed = true
                    throw IOException("network")
                }
                return s.record(type, partyId, amount, note, now, paymentId)
            }

            override fun observeFor(partyId: String): Flow<List<Payment>> = s.observeFor(partyId)
        }
        val vm = PartyDetailViewModel(PartyType.CUSTOMER, "c1", spy, Clock.systemUTC())
        var threw = false
        try {
            vm.pay("40000", "")
        } catch (_: IOException) {
            threw = true
        }
        assertTrue(threw)
        assertEquals(LedgerResult.Ok(60_000), vm.pay("40000", ""))
        assertEquals(1, spy.ids.distinct().size)
        assertEquals(60_000L, s.getCustomer("c1")!!.balance)
    }
}
