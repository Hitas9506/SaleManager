package com.example.salemanager.data.firestore

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.salemanager.core.StorePaths
import com.example.salemanager.domain.DateRange
import com.example.salemanager.domain.SaleBuilder
import com.example.salemanager.domain.SaleDraft
import com.example.salemanager.domain.SaleDraftLine
import com.example.salemanager.domain.SaleOutcome
import com.example.salemanager.domain.import.ImportCommitResult
import com.example.salemanager.domain.import.ImportRow
import com.example.salemanager.domain.import.MatchKey
import com.example.salemanager.domain.import.PriceChange
import com.example.salemanager.domain.import.StockAdjustment
import com.example.salemanager.domain.import.StockPlan
import com.example.salemanager.domain.import.StockRow
import com.example.salemanager.domain.model.ColumnMapping
import com.example.salemanager.domain.model.Cost
import com.example.salemanager.domain.model.Customer
import com.example.salemanager.domain.model.PriceKind
import com.example.salemanager.domain.model.PriceRule
import com.example.salemanager.domain.model.PriceTier
import com.example.salemanager.domain.model.Product
import com.example.salemanager.domain.model.Supplier
import com.example.salemanager.domain.model.UnitDef
import com.example.salemanager.domain.repo.CommitResult
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class FirestoreRepositoriesTest {
    private lateinit var dbA: FirebaseFirestore
    private lateinit var dbB: FirebaseFirestore
    private lateinit var products: FirestoreProductRepository
    private val paths = StorePaths("test")

    private fun wire() = Product(
        id = "p1",
        name = "Dây điện 2.5",
        category = "Đồ điện",
        units = listOf(UnitDef("roll", "cuộn", 1000), UnitDef("m", "m", 100), UnitDef("cm", "cm", 1)),
        purchaseUnitId = "roll",
        stockBase = 2500L,
        stockValue = 500_000L,
        currentCost = Cost("roll", 200_000L),
        prices = listOf(PriceRule("roll", PriceTier.RETAIL, PriceKind.FIXED, 230_000L)),
    )

    private fun saleOk(number: String, qtyBase: Long): SaleOutcome.Ok =
        SaleBuilder.build(
            SaleDraft(null, PriceTier.RETAIL, listOf(SaleDraftLine("p1", "roll", qtyBase)), 230_000L),
            mapOf("p1" to wire()),
            null,
            number,
            Instant.EPOCH,
        ) as SaleOutcome.Ok

    private fun emulatorFirestore(name: String): FirebaseFirestore {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val app = FirebaseApp.getApps(ctx).find { it.name == name }
            ?: FirebaseApp.initializeApp(
                ctx,
                FirebaseOptions.Builder().setProjectId("demo-test").setApplicationId("1:1:android:1").build(),
                name,
            )
        return FirebaseFirestore.getInstance(app).apply {
            useEmulator("127.0.0.1", 8080)
        }
    }

    @Before
    fun setUp() {
        dbA = emulatorFirestore("testA")
        dbB = emulatorFirestore("testB")
        products = FirestoreProductRepository(dbA, paths)
    }

    @Test
    fun twoDevicesSellingAtOnceBothReduceStock() = runBlocking {
        val repoA = FirestoreSaleRepository(dbA, paths)
        val repoB = FirestoreSaleRepository(dbB, paths)
        products.upsert(wire())
        repoA.commit(saleOk("HD-A", qtyBase = 1000))
        repoB.commit(saleOk("HD-B", qtyBase = 1000))
        assertEquals(500L, products.get("p1")!!.stockBase)
    }

    @Test
    fun mapperToleratesMissingAndUnknownFields() = runBlocking {
        dbA.document("stores/test/products/old").set(mapOf("name" to "Cũ", "legacy" to true)).await()
        assertEquals("Cũ", products.get("old")!!.name)
    }

    @Test
    fun saleWrittenWhileOfflineIsAppliedAfterReconnect() = runBlocking {
        val repoA = FirestoreSaleRepository(dbA, paths)
        products.upsert(wire())
        dbA.disableNetwork().await()
        repoA.commit(saleOk("HD-OFF", qtyBase = 1000))
        dbA.enableNetwork().await()
        assertEquals(1500L, products.get("p1")!!.stockBase)
    }

    @Test
    fun offlineCommitReturnsQueuedSecondAlreadyCommittedStockDropsOnceAfterReconnect() = runBlocking {
        val repoA = FirestoreSaleRepository(dbA, paths)
        products.upsert(wire())
        val ok = saleOk("HD-OFF-IDEMP", qtyBase = 1000)
        dbA.disableNetwork().await()
        assertEquals(CommitResult.Queued, repoA.commit(ok))
        assertEquals(CommitResult.AlreadyCommitted, repoA.commit(ok))
        dbA.enableNetwork().await()
        assertEquals(1500L, products.get("p1")!!.stockBase)
    }

    @Test
    fun updateDetailsKeepsStockAndCost() = runBlocking {
        val sales = FirestoreSaleRepository(dbA, paths)
        products.upsert(wire())
        val stale = products.get("p1")!!
        sales.commit(saleOk("HD-UPD", qtyBase = 1000))
        products.updateDetails(stale.copy(name = "Dây điện 2.5 mm"))
        val updated = products.get("p1")!!
        assertEquals("Dây điện 2.5 mm", updated.name)
        assertEquals(1500L, updated.stockBase)
        assertEquals(Cost("roll", 200_000L), updated.currentCost)
    }

    @Test
    fun updateProfileKeepsBalance() = runBlocking {
        val customers = FirestoreCustomerRepository(dbA, paths)
        customers.upsert(Customer("c1", "Anh Ba", balance = 200_000L))
        val stale = customers.getCustomer("c1")!!
        customers.updateProfile(stale.copy(phone = "0909", balance = 0L))
        val updated = customers.getCustomer("c1")!!
        assertEquals("0909", updated.phone)
        assertEquals(200_000L, updated.balance)
    }

    @Test
    fun monthRevenueCountsAll1200Invoices() = runBlocking {
        val sales = FirestoreSaleRepository(dbA, paths)
        products.upsert(wire().copy(stockBase = 100_000_000L, stockValue = 0L))
        val zone = ZoneId.of("Asia/Ho_Chi_Minh")
        val r = DateRange.ofMonth(YearMonth.of(2026, 12), zone)
        repeat(1200) { i ->
            val ok = SaleBuilder.build(
                SaleDraft(null, PriceTier.RETAIL, listOf(SaleDraftLine("p1", "roll", 1)), 230L),
                mapOf("p1" to products.get("p1")!!),
                null,
                "HD1200-$i",
                r.from.plusSeconds(i.toLong()),
            ) as SaleOutcome.Ok
            sales.commit(ok)
        }
        val invoices = sales.observeSalesBetween(r.from, r.toExclusive).first()
        assertEquals(1200, invoices.size)
    }

    @Test
    fun oneMissingProductFailsWholePriceImportBatch() = runBlocking {
        val imports = FirestoreImportRepository(dbA, paths)
        val suppliers = FirestoreSupplierRepository(dbA, paths)
        val wire = wire()
        products.upsert(wire)
        suppliers.upsert(Supplier("s1", "Cadivi"))
        val mapping = ColumnMapping(1, 0, 1, 2, null)
        fun changeFor(id: String) = PriceChange(
            product = wire.copy(id = id),
            row = ImportRow(2, "D25", "x", 220_000L, ""),
            newCost = Cost("roll", 220_000L),
            oldCost = wire.currentCost,
            previews = emptyList(),
            matchedBy = MatchKey.SUPPLIER_CODE,
        )
        val r = imports.applyPriceImport("s1", mapping, listOf(changeFor("p1"), changeFor("ghost")))
        org.junit.Assert.assertTrue(r is ImportCommitResult.Failed)
        assertEquals(Cost("roll", 200_000L), products.get("p1")!!.currentCost)
    }

    @Test
    fun stockImportAppliedTwiceWithOneIdChangesStockOnce() = runBlocking {
        val imports = FirestoreImportRepository(dbA, paths)
        products.upsert(wire().copy(stockBase = 0L, stockValue = 0L))
        val plan = StockPlan(
            adjustments = listOf(StockAdjustment("p1", 1000L, 200_000L, StockRow(2, "Dây điện 2.5", "cuộn", 1000L, 200_000L))),
            newProducts = emptyList(),
            skipped = emptyList(),
        )
        val first = imports.applyStockImport("imp-1", plan)
        val second = imports.applyStockImport("imp-1", plan)
        assertEquals(ImportCommitResult.Applied(1), first)
        assertEquals(ImportCommitResult.Applied(0), second)
        assertEquals(1000L, products.get("p1")!!.stockBase)
    }

    @Test
    fun addAliasUsesArrayUnionAndKeepsOneCopy() = runBlocking {
        products.upsert(wire())
        products.addAlias("p1", "dd 2.5")
        products.addAlias("p1", "dd 2.5")
        assertEquals(listOf("dd 2.5"), products.get("p1")!!.aliases)
    }
}
