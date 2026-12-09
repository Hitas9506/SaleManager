package com.example.hitasshop.feature.sale

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.hitasshop.domain.Quantities
import com.example.hitasshop.domain.model.Cost
import com.example.hitasshop.domain.model.PriceKind
import com.example.hitasshop.domain.model.PriceRule
import com.example.hitasshop.domain.model.PriceTier
import com.example.hitasshop.domain.model.Product
import com.example.hitasshop.domain.model.UnitDef
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SaleUiTest {
    @get:Rule
    val rule = createComposeRule()

    private val p = Product(
        id = "p1",
        name = "Dây điện 2.5",
        category = "Đồ điện",
        units = listOf(UnitDef("roll", "cuộn", 1000), UnitDef("m", "m", 100), UnitDef("cm", "cm", 1)),
        purchaseUnitId = "roll",
        stockBase = 2500L,
        stockValue = 500_000L,
        currentCost = Cost("roll", 200_000L),
        prices = listOf(
            PriceRule("roll", PriceTier.RETAIL, PriceKind.FIXED, 230_000L),
            PriceRule("m", PriceTier.RETAIL, PriceKind.FIXED, 25_000L),
        ),
    )

    private fun item(inCart: Boolean) = CatalogItemUi(
        product = p,
        priceText = "25.000đ/m",
        stockText = Quantities.format(p.stockBase, p.units),
        outOfStock = false,
        units = p.units,
        cartUnitId = if (inCart) "m" else null,
        cartUnitName = if (inCart) "m" else null,
        cartCount = if (inCart) "3" else null,
        cartLineIndex = if (inCart) 0 else null,
    )

    @Test
    fun rowNotInCartShowsPlusAndTapCallsOnTapOnce() {
        var taps = 0
        rule.setContent { CatalogRow(item(false), { taps++ }, {}, {}, {}) }
        rule.onNodeWithTag("plus_p1").assertIsDisplayed()
        rule.onNodeWithTag("row_p1").performClick()
        assertEquals(1, taps)
    }

    @Test
    fun rowInCartShowsStepperAndPlusMinusCallStep() {
        var step = 0
        rule.setContent { CatalogRow(item(true), {}, { step += it }, {}, {}) }
        rule.onNodeWithTag("qty_p1").assertTextContains("3")
        rule.onNodeWithTag("plus_p1").performClick()
        rule.onNodeWithTag("minus_p1").performClick()
        assertEquals(0, step)
    }

    @Test
    fun cartBarHiddenWhenEmptyAndShowsCountAndTotalOtherwise() {
        var lines by mutableStateOf(0)
        rule.setContent { CartBar(lines, "305.000đ", {}) }
        rule.onNodeWithTag("cart_bar").assertDoesNotExist()
        lines = 3
        rule.onNodeWithTag("cart_bar").assertTextContains("3 dòng · 305.000đ")
    }

    @Test
    fun tierSegmentedSelectsTier() {
        var sel = PriceTier.RETAIL
        rule.setContent { TierSegmented(sel) { sel = it } }
        rule.onNodeWithTag("tier_CONTRACTOR").performClick()
        assertEquals(PriceTier.CONTRACTOR, sel)
    }
}
