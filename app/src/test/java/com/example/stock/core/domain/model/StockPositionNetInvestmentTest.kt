package com.example.stock.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

/** 淨投入＝買進總額 − 賣出總額，最低 0（詳情頁看板累積模式的「淨投入」） */
class StockPositionNetInvestmentTest {

    private fun position(totalBuy: Double, totalSell: Double) =
        StockPosition(symbol = "2880", totalBuyAmount = totalBuy, totalSellAmount = totalSell)

    @Test
    fun `沒有賣出時淨投入等於買進總額`() {
        assertEquals(39_327.0, position(39_327.0, 0.0).netInvestment, 0.0001)
    }

    @Test
    fun `部分賣出後淨投入扣掉賣出拿回的錢`() {
        assertEquals(60_000.0, position(100_000.0, 40_000.0).netInvestment, 0.0001)
    }

    @Test
    fun `賣出拿回的錢超過買進時淨投入為 0`() {
        assertEquals(0.0, position(100_000.0, 150_000.0).netInvestment, 0.0001)
    }

    @Test
    fun `買進與賣出剛好相等時淨投入為 0`() {
        assertEquals(0.0, position(50_000.0, 50_000.0).netInvestment, 0.0001)
    }
}
