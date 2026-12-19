package com.example.salemanager.data.memory

import com.example.salemanager.domain.Fixtures
import com.example.salemanager.domain.LedgerResult
import com.example.salemanager.domain.PurchaseBuilder
import com.example.salemanager.domain.PurchaseDraft
import com.example.salemanager.domain.PurchaseDraftLine
import com.example.salemanager.domain.PurchaseOutcome
import com.example.salemanager.domain.SaleBuilder
import com.example.salemanager.domain.SaleDraft
import com.example.salemanager.domain.SaleDraftLine
import com.example.salemanager.domain.SaleOutcome
import com.example.salemanager.domain.model.Cost
import com.example.salemanager.domain.model.Customer
import com.example.salemanager.domain.model.PartyType
import com.example.salemanager.domain.model.PriceTier
import com.example.salemanager.domain.model.Supplier
import com.example.salemanager.domain.repo.CommitResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.Instant

class InMemoryStoreTest {
    private val now = Instant.parse("2026-12-05T03:00:00Z")

    private fun seeded() = InMemoryStore().also {
        runBlocking {
            it.upsert(Fixtures.wire())
            it.upsert(Customer("c1", "Anh Ba"))
            it.upsert(Supplier("s1", "Cadivi"))
        }
    }

    @Test
    fun `committing a sale lowers stock and raises customer debt`() = runTest {
        val s = seeded()
        val ok = SaleBuilder.build(
            SaleDraft("c1", PriceTier.RETAIL, listOf(SaleDraftLine("p1", "roll", 1000)), 30_000),
            mapOf("p1" to s.get("p1")!!),
            s.getCustomer("c1"),
            "HD1",
            now,
        ) as SaleOutcome.Ok
        s.commit(ok)
        assertEquals(1500L, s.get("p1")!!.stockBase)
        assertEquals(200_000L, s.getCustomer("c1")!!.balance)
        assertNotNull(s.getSale("HD1"))
    }

    @Test
    fun `repeating the same sale commit is idempotent`() = runTest {
        val s = seeded()
        val ok = SaleBuilder.build(
            SaleDraft("c1", PriceTier.RETAIL, listOf(SaleDraftLine("p1", "roll", 1000)), 30_000),
            mapOf("p1" to s.get("p1")!!), s.getCustomer("c1"), "HD-IDEMP", now,
        ) as SaleOutcome.Ok
        s.commit(ok)
        s.commit(ok)
        assertEquals(1500L, s.get("p1")!!.stockBase)
        assertEquals(200_000L, s.getCustomer("c1")!!.balance)
    }

    @Test
    fun `repeating the same purchase commit is idempotent`() = runTest {
        val s = seeded()
        val ok = PurchaseBuilder.build(
            PurchaseDraft("s1", listOf(PurchaseDraftLine("p1", "roll", 1000, 240_000)), 0),
            mapOf("p1" to s.get("p1")!!), s.getSupplier("s1")!!, "NH-IDEMP", now,
        ) as PurchaseOutcome.Ok
        s.commit(ok)
        s.commit(ok)
        assertEquals(3500L, s.get("p1")!!.stockBase)
        assertEquals(240_000L, s.getSupplier("s1")!!.balance)
    }

    @Test
    fun `committing a purchase raises stock updates cost and supplier debt`() = runTest {
        val s = seeded()
        val ok = PurchaseBuilder.build(
            PurchaseDraft("s1", listOf(PurchaseDraftLine("p1", "roll", 1000, 240_000)), 0),
            mapOf("p1" to s.get("p1")!!),
            s.getSupplier("s1")!!,
            "NH1",
            now,
        ) as PurchaseOutcome.Ok
        s.commit(ok)
        assertEquals(3500L, s.get("p1")!!.stockBase)
        assertEquals(Cost("roll", 240_000), s.get("p1")!!.currentCost)
        assertEquals(240_000L, s.getSupplier("s1")!!.balance)
    }

    @Test
    fun `payment lowers balance and over-payment changes nothing`() = runTest {
        val s = seeded()
        s.upsert(Customer("c1", "Anh Ba", balance = 100_000))
        assertEquals(LedgerResult.Ok(40_000), s.record(PartyType.CUSTOMER, "c1", 60_000, "", now, "pay-existing-1"))
        assertEquals(LedgerResult.ExceedsBalance, s.record(PartyType.CUSTOMER, "c1", 50_000, "", now, "pay-existing-2"))
        assertEquals(40_000L, s.getCustomer("c1")!!.balance)
    }

    @Test
    fun `committing the same sale twice applies stock, debt and movement once`() = runTest {
        val s = seeded()
        val ok = SaleBuilder.build(
            SaleDraft("c1", PriceTier.RETAIL, listOf(SaleDraftLine("p1", "roll", 1000)), 30_000),
            mapOf("p1" to s.get("p1")!!),
            s.getCustomer("c1"),
            "HD1",
            now,
        ) as SaleOutcome.Ok
        assertEquals(CommitResult.Committed, s.commit(ok))
        assertEquals(CommitResult.AlreadyCommitted, s.commit(ok))
        assertEquals(1500L, s.get("p1")!!.stockBase)
        assertEquals(200_000L, s.getCustomer("c1")!!.balance)
        assertEquals(1, s.movements.count { it.refId == "HD1" })
    }

    @Test
    fun `observeSalesBetween is start inclusive and end exclusive`() = runTest {
        val s = seeded()
        suspend fun sellAt(num: String, at: Instant) {
            val ok = SaleBuilder.build(
                SaleDraft(null, PriceTier.RETAIL, listOf(SaleDraftLine("p1", "roll", 100)), 23_000),
                mapOf("p1" to s.get("p1")!!),
                null,
                num,
                at,
            ) as SaleOutcome.Ok
            s.commit(ok)
        }
        val from = Instant.parse("2026-12-04T17:00:00Z")
        val toExclusive = Instant.parse("2026-12-05T17:00:00Z")
        sellAt("HD-BEFORE", from.minusMillis(1))
        sellAt("HD-AT-FROM", from)
        sellAt("HD-INSIDE", from.plusSeconds(60))
        sellAt("HD-AT-END", toExclusive)

        val numbers = s.observeSalesBetween(from, toExclusive).first().map { it.number }.toSet()
        assertEquals(setOf("HD-AT-FROM", "HD-INSIDE"), numbers)
    }

    @Test
    fun `committing the same purchase twice applies stock and supplier debt once`() = runTest {
        val s = seeded()
        val ok = PurchaseBuilder.build(
            PurchaseDraft("s1", listOf(PurchaseDraftLine("p1", "roll", 1000, 240_000)), 0),
            mapOf("p1" to s.get("p1")!!),
            s.getSupplier("s1")!!,
            "NH1",
            now,
        ) as PurchaseOutcome.Ok
        assertEquals(CommitResult.Committed, s.commit(ok))
        assertEquals(CommitResult.AlreadyCommitted, s.commit(ok))
        assertEquals(3500L, s.get("p1")!!.stockBase)
        assertEquals(240_000L, s.getSupplier("s1")!!.balance)
    }

    @Test
    fun `recording the same payment id twice lowers the balance once`() = runTest {
        val s = seeded().also { it.upsert(Customer("c1", "Anh Ba", balance = 100_000)) }
        assertEquals(LedgerResult.Ok(40_000), s.record(PartyType.CUSTOMER, "c1", 60_000, "", now, "pay-1"))
        assertEquals(LedgerResult.Ok(40_000), s.record(PartyType.CUSTOMER, "c1", 60_000, "", now, "pay-1"))
        assertEquals(40_000L, s.getCustomer("c1")!!.balance)
    }

    @Test
    fun `updateDetails keeps stock and cost changed after the profile was read`() = runTest {
        val s = seeded()
        val stale = s.get("p1")!!
        val ok = SaleBuilder.build(
            SaleDraft("c1", PriceTier.RETAIL, listOf(SaleDraftLine("p1", "roll", 1000)), 230_000),
            mapOf("p1" to stale),
            s.getCustomer("c1"),
            "HD1",
            now,
        ) as SaleOutcome.Ok
        s.commit(ok)
        s.updateDetails(stale.copy(name = "Dây điện 2.5 mm"))
        val current = s.get("p1")!!
        assertEquals("Dây điện 2.5 mm", current.name)
        assertEquals(1500L, current.stockBase)
        assertEquals(Cost("roll", 200_000), current.currentCost)
    }

    @Test
    fun `updateDetails keeps supplier codes`() = runTest {
        val s = InMemoryStore().also {
            it.upsert(Fixtures.wire().copy(supplierCodes = mapOf("s1" to "D25")))
        }
        s.updateDetails(s.get("p1")!!.copy(name = "Mới", supplierCodes = emptyMap()))
        assertEquals("D25", s.get("p1")!!.supplierCodes["s1"])
    }

    @Test
    fun `updateDetails updates aliases and keeps supplier codes`() = runTest {
        val s = InMemoryStore().also {
            it.upsert(Fixtures.wire().copy(aliases = listOf("dd 2.5"), supplierCodes = mapOf("s1" to "D25")))
        }
        s.updateDetails(s.get("p1")!!.copy(name = "Mới", aliases = listOf("dây nguồn 2.5"), supplierCodes = emptyMap()))
        assertEquals(listOf("dây nguồn 2.5"), s.get("p1")!!.aliases)
        assertEquals("D25", s.get("p1")!!.supplierCodes["s1"])
    }

    @Test
    fun `addAlias stores once and ignores blanks`() = runTest {
        val s = InMemoryStore().also { it.upsert(Fixtures.wire()) }
        s.addAlias("p1", "dd 2.5")
        s.addAlias("p1", "  DD   2.5 ")
        s.addAlias("p1", "  ")
        assertEquals(listOf("dd 2.5"), s.get("p1")!!.aliases)
    }

    @Test
    fun `updateProfile keeps balance`() = runTest {
        val s = seeded()
        val staleCustomer = s.getCustomer("c1")!!
        val saleOk = SaleBuilder.build(
            SaleDraft("c1", PriceTier.RETAIL, listOf(SaleDraftLine("p1", "roll", 1000)), 30_000),
            mapOf("p1" to s.get("p1")!!),
            staleCustomer,
            "HD1",
            now,
        ) as SaleOutcome.Ok
        s.commit(saleOk)
        s.updateProfile(staleCustomer.copy(phone = "0909"))
        assertEquals(200_000L, s.getCustomer("c1")!!.balance)
        assertEquals("0909", s.getCustomer("c1")!!.phone)

        val staleSupplier = s.getSupplier("s1")!!
        val purchaseOk = PurchaseBuilder.build(
            PurchaseDraft("s1", listOf(PurchaseDraftLine("p1", "roll", 1000, 240_000)), 0),
            mapOf("p1" to s.get("p1")!!),
            staleSupplier,
            "NH1",
            now,
        ) as PurchaseOutcome.Ok
        s.commit(purchaseOk)
        s.updateProfile(staleSupplier.copy(phone = "0808"))
        assertEquals(240_000L, s.getSupplier("s1")!!.balance)
        assertEquals("0808", s.getSupplier("s1")!!.phone)
    }
}
