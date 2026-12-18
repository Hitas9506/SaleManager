package com.example.salemanager.feature

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.salemanager.data.memory.InMemoryStore
import com.example.salemanager.domain.model.Cost
import com.example.salemanager.domain.model.Customer
import com.example.salemanager.domain.model.PriceKind
import com.example.salemanager.domain.model.PriceRule
import com.example.salemanager.domain.model.PriceTier
import com.example.salemanager.domain.model.Product
import com.example.salemanager.domain.model.Supplier
import com.example.salemanager.domain.model.UnitDef
import com.example.salemanager.feature.catalog.ProductListScreen
import com.example.salemanager.feature.catalog.ProductListViewModel
import com.example.salemanager.feature.importer.PriceImportScreen
import com.example.salemanager.feature.importer.PriceImportViewModel
import com.example.salemanager.feature.importer.StockImportScreen
import com.example.salemanager.feature.importer.StockImportViewModel
import com.example.salemanager.feature.parties.DebtsScreen
import com.example.salemanager.feature.parties.PartyListViewModel
import com.example.salemanager.feature.parties.QuickPayViewModel
import com.example.salemanager.feature.sale.SaleScreen
import com.example.salemanager.feature.sale.SaleViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.random.Random

@RunWith(AndroidJUnit4::class)
class NavigationTabsTest {
    @get:Rule
    val rule = createComposeRule()

    private val clock = Clock.fixed(Instant.parse("2026-12-09T03:00:00Z"), ZoneOffset.UTC)

    private fun seededStore() = InMemoryStore().apply {
        runBlocking {
            upsert(
                Product(
                    id = "p1",
                    name = "Dây điện 2.5",
                    category = "Đồ điện",
                    units = listOf(UnitDef("roll", "cuộn", 1000), UnitDef("m", "m", 100)),
                    purchaseUnitId = "roll",
                    stockBase = 2500L,
                    stockValue = 500_000L,
                    currentCost = Cost("roll", 200_000L),
                    prices = listOf(PriceRule("m", PriceTier.RETAIL, PriceKind.FIXED, 25_000L)),
                ),
            )
            upsert(Customer(id = "c1", name = "Anh Ba", balance = 100_000L))
            upsert(Supplier(id = "s1", name = "Cadivi", balance = 50_000L))
        }
    }

    private fun mountShell(store: InMemoryStore = seededStore()) {
        val saleVm = SaleViewModel(store, store, store, clock, Random(1))
        val stockVm = ProductListViewModel(store)
        val partyVm = PartyListViewModel(store, store)
        val payVm = QuickPayViewModel(store, clock)
        val priceImportVm = PriceImportViewModel(store, store, store)
        val stockImportVm = StockImportViewModel(store, store)

        rule.setContent {
            StoreNavigationShell(
                saleContent = { onAddCustomer, onAddProduct, onOpenScan, onSaved ->
                    SaleScreen(
                        onAddCustomer = onAddCustomer,
                        onAddProduct = onAddProduct,
                        onOpenScan = onOpenScan,
                        onSaved = onSaved,
                        viewModel = saleVm,
                    )
                },
                stockContent = { onAdd, onEdit, onOpenPurchase, onOpenPriceImport, onOpenStockImport ->
                    ProductListScreen(
                        onAdd = onAdd,
                        onEdit = onEdit,
                        onOpenPurchase = onOpenPurchase,
                        onOpenPriceImport = onOpenPriceImport,
                        onOpenStockImport = onOpenStockImport,
                        viewModel = stockVm,
                    )
                },
                debtsContent = { onSelectParty, onOpenPriceImport ->
                    DebtsScreen(
                        onSelectParty = onSelectParty,
                        onOpenPriceImport = onOpenPriceImport,
                        viewModel = partyVm,
                        quickPayViewModel = payVm,
                    )
                },
                assistantContent = { _, _, _, _ ->
                    Box(Modifier.fillMaxSize().testTag("assistant_screen")) {
                        Text("Trợ lý")
                    }
                },
                overviewContent = { _, _, _, _, _, _ ->
                    Box(Modifier.fillMaxSize().testTag("overview_screen")) {
                        Text("Tổng quan")
                    }
                },
                scanContent = { _, _ ->
                    Box(Modifier.fillMaxSize().testTag("slip_scan_screen")) {
                        Text("Quét phiếu")
                    }
                },
                priceImportContent = { onOpenStockImport, onBack ->
                    PriceImportScreen(
                        onOpenStockImport = onOpenStockImport,
                        onBack = onBack,
                        viewModel = priceImportVm,
                    )
                },
                stockImportContent = { onBack ->
                    StockImportScreen(
                        onBack = onBack,
                        viewModel = stockImportVm,
                    )
                },
            )
        }
    }

    @Test
    fun fourTabsAndAppOpensOnOverviewFirst() {
        mountShell()
        listOf("tab_overview", "tab_sale", "tab_stock", "tab_more").forEach {
            rule.onNodeWithTag(it).assertIsDisplayed()
        }
        rule.onNodeWithTag("overview_screen").assertIsDisplayed()
        rule.onNodeWithTag("tab_sale").performClick()
        rule.onNodeWithTag("sale_search").assertIsDisplayed()
    }

    @Test
    fun cameraButtonStaysInTheMiddleAndOpensAssistantCamera() {
        mountShell()
        rule.onNodeWithTag("nav_camera_button").assertIsDisplayed().performClick()
        rule.onNodeWithTag("assistant_screen").assertIsDisplayed()
    }

    @Test
    fun assistantButtonIsHiddenOnSaleAndShownOnOtherTabs() {
        mountShell()
        rule.onNodeWithTag("assistant_fab").assertIsDisplayed()
        rule.onNodeWithTag("tab_sale").performClick()
        rule.onNodeWithTag("assistant_fab").assertDoesNotExist()
        listOf("tab_stock", "tab_overview").forEach { tab ->
            rule.onNodeWithTag(tab).performClick()
            rule.onNodeWithTag("assistant_fab").assertIsDisplayed()
        }
        rule.onNodeWithTag("tab_more").performClick()
        rule.onNodeWithTag("more_item_debts").performClick()
        rule.onNodeWithTag("assistant_fab").assertIsDisplayed()
    }

    @Test
    fun listsAreVisibleOnArrivalWithoutPressingAButton() {
        mountShell()
        rule.onNodeWithTag("tab_stock").performClick()
        rule.onNodeWithTag("product_list").assertIsDisplayed()
        rule.onNodeWithTag("tab_more").performClick()
        rule.onNodeWithTag("more_item_debts").performClick()
        rule.onNodeWithTag("party_list").assertIsDisplayed()
    }

    @Test
    fun excelImportScreensAreStillReachableFromTheStockTab() {
        mountShell()
        rule.onNodeWithTag("tab_stock").performClick()
        rule.onNodeWithTag("stock_overflow").performClick()
        rule.onNodeWithText("Nhập bảng giá").performClick()
        rule.onNodeWithTag("price_import_screen").assertIsDisplayed()

        rule.onNodeWithContentDescription("Quay lại").performClick()
        rule.onNodeWithTag("stock_overflow").performClick()
        rule.onNodeWithText("Nhập tồn kho").performClick()
        rule.onNodeWithTag("stock_import_screen").assertIsDisplayed()
    }
}
