package com.example.stock.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

/** 累積模式的損益兩平價＝（買進總額 − 賣出總額 − [含息時扣股息]）÷ 持有股數，最低 0 */
class StockPositionBreakEvenTest {

    private fun position(totalBuy: Double, totalSell: Double, dividend: Double, shares: Double) =
        StockPosition(
            symbol = "2880",
            shares = shares,
            totalBuyAmount = totalBuy,
            totalSellAmount = totalSell,
            dividendAmount = dividend
        )

    @Test
    fun `沒有賣出也沒有股息時等於買進總額除以股數`() {
        val p = position(totalBuy = 39_300.0, totalSell = 0.0, dividend = 0.0, shares = 1_000.0)

        assertEquals(39.3, p.cumulativeBreakEvenPrice(includeDividends = true), 0.0001)
    }

    @Test
    fun `含息時扣掉股息、不含息時不扣`() {
        val p = position(totalBuy = 100_000.0, totalSell = 30_000.0, dividend = 5_000.0, shares = 2_000.0)

        assertEquals(32.5, p.cumulativeBreakEvenPrice(includeDividends = true), 0.0001)
        assertEquals(35.0, p.cumulativeBreakEvenPrice(includeDividends = false), 0.0001)
    }

    @Test
    fun `本金已全部收回時為 0`() {
        val p = position(totalBuy = 100_000.0, totalSell = 120_000.0, dividend = 0.0, shares = 500.0)

        assertEquals(0.0, p.cumulativeBreakEvenPrice(includeDividends = false), 0.0001)
    }

    @Test
    fun `沒有持股時為 0`() {
        val p = position(totalBuy = 100_000.0, totalSell = 90_000.0, dividend = 0.0, shares = 0.0)

        assertEquals(0.0, p.cumulativeBreakEvenPrice(includeDividends = true), 0.0001)
    }
}
