package com.example.salemanager.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyTest {
    @Test
    fun `line total for metres`() {
        assertEquals(62_500L, LineMath.lineTotal(25_000, 250, 100))
    }

    @Test
    fun `line total for a whole roll`() {
        assertEquals(230_000L, LineMath.lineTotal(230_000, 1000, 1000))
    }

    @Test
    fun `line total rounds half up`() {
        assertEquals(167L, LineMath.lineTotal(333, 1, 2))
    }
}

class CostingTest {
    private val s = StockState(1000, 200_000, 200_000, 1000)

    @Test
    fun `sale cost is proportional to stock value`() {
        assertEquals(60_000L, Costing.saleCost(s, 300))
    }

    @Test
    fun `selling all remaining stock costs exactly the stock value`() {
        assertEquals(200_000L, Costing.saleCost(s, 1000))
        assertEquals(StockState(0, 0, 200_000, 1000), Costing.afterSale(s, 1000, 200_000))
    }

    @Test
    fun `selling more than stock uses the current cost`() {
        assertEquals(300_000L, Costing.saleCost(s, 1500))
    }

    @Test
    fun `stock value never goes negative`() {
        val low = s.copy(stockBase = 100, stockValue = 20_000)
        val after = Costing.afterSale(low, 150, Costing.saleCost(low, 150))
        assertEquals(-50L, after.stockBase)
        assertEquals(0L, after.stockValue)
    }

    @Test
    fun `purchases average the stock value and refresh current cost`() {
        val first = Costing.afterPurchase(StockState(0, 0, 0, 1), 1000, 200_000, 200_000, 1000)
        val second = Costing.afterPurchase(first, 1000, 240_000, 240_000, 1000)
        assertEquals(StockState(2000, 440_000, 240_000, 1000), second)
    }

    @Test
    fun `purchase into negative stock restarts value from the purchase`() {
        val neg = StockState(-50, 0, 200_000, 1000)
        assertEquals(
            StockState(950, 200_000, 200_000, 1000),
            Costing.afterPurchase(neg, 1000, 200_000, 200_000, 1000),
        )
    }
}
