package com.example.salemanager.feature.sale

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.salemanager.data.memory.InMemoryStore
import com.example.salemanager.domain.model.Cost
import com.example.salemanager.domain.model.PriceKind
import com.example.salemanager.domain.model.PriceRule
import com.example.salemanager.domain.model.PriceTier
import com.example.salemanager.domain.model.Product
import com.example.salemanager.domain.model.UnitDef
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.random.Random

@RunWith(AndroidJUnit4::class)
class SaleTapBudgetTest {
    @get:Rule
    val rule = createComposeRule()

    private var taps = 0

    private fun tap(tag: String) {
        rule.onNodeWithTag(tag).performClick()
        taps++
    }

    @Test
    fun twoProductsWithQuantityChangeAndSaleTakeAtMost8Taps() {
        val store = InMemoryStore().apply {
            runBlocking {
                upsert(
                    Product(
                        id = "p1",
                        name = "Dây điện 2.5",
                        category = "Đồ điện",
                        units = listOf(
                            UnitDef("roll", "cuộn", 1000),
                            UnitDef("m", "m", 100),
                            UnitDef("cm", "cm", 1),
                        ),
                        purchaseUnitId = "roll",
                        stockBase = 2500L,
                        stockValue = 500_000L,
                        currentCost = Cost("roll", 200_000L),
                        prices = listOf(
                            PriceRule("roll", PriceTier.RETAIL, PriceKind.FIXED, 230_000L),
                            PriceRule("m", PriceTier.RETAIL, PriceKind.FIXED, 25_000L),
                        ),
                    ),
                )
                upsert(
                    Product(
                        id = "p2",
                        name = "Ổ cắm đôi",
                        category = "Đồ điện",
                        units = listOf(UnitDef("cai", "cái", 1)),
                        purchaseUnitId = "cai",
                        stockBase = 20L,
                        stockValue = 400_000L,
                        prices = listOf(PriceRule("cai", PriceTier.RETAIL, PriceKind.FIXED, 30_000L)),
                    ),
                )
            }
        }
        val clock = Clock.fixed(Instant.parse("2026-12-09T03:00:00Z"), ZoneOffset.UTC)
        val vm = SaleViewModel(store, store, store, clock, Random(1))

        rule.setContent {
            SaleScreen(viewModel = vm)
        }

        tap("row_p1")
        tap("plus_p1")
        tap("plus_p1")
        tap("row_p2")
        tap("cart_bar")
        tap("submit_sale")

        assertTrue("taps=$taps", taps <= 8)
        rule.onNodeWithText("Đã lưu hóa đơn", substring = true).assertIsDisplayed()
    }
}
