package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.OptionEntry
import com.example.stock.core.domain.hedge.model.OptionExpiryKind
import com.example.stock.core.domain.hedge.model.OptionOpenCost
import com.example.stock.core.domain.hedge.model.OptionRentConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 最大獲利扣掉開倉的手續費和期交稅（2026-12-30）；預期值是手算的，兩腳點數是編的 */
class OptionOpenCostCalculatorTest {

    private fun entry(sell: Long, buy: Long, fee: Long = 12L) =
        OptionEntry(sellPremiumTimes100 = sell, buyPremiumTimes100 = buy, kind = OptionExpiryKind.FRIDAY, feePerLot = fee)

    @Test
    fun `一組 兩腳各收一次手續費和稅`() {
        // 40 × 50 × 0.1% = 2；25 × 50 × 0.1% = 1.25 → 1；手續費 12 × 2
        assertEquals(OptionOpenCost(fee = 24L, sellTax = 2L, buyTax = 1L), OptionOpenCostCalculator.of(entry(4_000L, 2_500L), 1L, 50L))
    }

    @Test
    fun `稅先算每口再乘組數 半元進位`() {
        // 每口 30 × 50 × 0.1% = 1.5 → 2，三組 6（整筆一起算會是 4.5 → 5）；買方 5 × 50 × 0.1% = 0.25 → 0
        val cost = OptionOpenCostCalculator.of(entry(3_000L, 500L, fee = 18L), 3L, 50L)
        assertEquals(OptionOpenCost(fee = 108L, sellTax = 6L, buyTax = 0L), cost)
        assertEquals(114L, cost.total)
    }

    @Test
    fun `稅照兩腳各自的點數算 不是照相減後的點數`() {
        // 收 15 點：205 − 190，稅 10.25 → 10 和 9.5 → 10；只用 15 點算會是 1
        assertEquals(20L, OptionOpenCostCalculator.of(entry(20_500L, 19_000L), 1L, 50L).tax)
    }

    @Test
    fun `最大獲利是淨額 最大虧損和門檻不變`() {
        val net = OptionSpreadCalculator.figures(100L, entry(4_000L, 2_500L), 1L, 50L)
        val old = OptionSpreadCalculator.figures(100L, 1_500L, 1L, 50L)
        assertEquals(723L, net.maxProfit) // 750 − 24 − 3
        assertEquals(750L, net.grossProfit)
        assertEquals(750L, old.maxProfit)
        assertNull(old.openCost)
        assertEquals(4_250L, net.maxLoss)
        assertEquals(old.maxLoss, net.maxLoss)
        assertEquals(old.earlyCloseThresholdTimes100, net.earlyCloseThresholdTimes100)
    }

    @Test
    fun `預設手續費 週三選 18 週五選和月選 12`() {
        val config = OptionRentConfig.DEFAULT
        assertEquals(listOf(18L, 12L, 12L), OptionExpiryKind.entries.map { config.feePerLot(it) })
    }
}
