package com.example.stock.feature.hedge.options

import com.example.stock.core.domain.hedge.model.OptionDonationProgress
import com.example.stock.core.domain.hedge.model.OptionIncomeAllocation
import com.example.stock.core.domain.hedge.model.OptionRentSplit
import com.example.stock.core.domain.hedge.model.OptionSpendSplit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 資金分配「怎麼算的」：步驟裡的數字要和原本畫面上的一樣（2026-12-18 截圖的數字） */
class OptionAllocationStepsTextTest {

    private val allocation = OptionIncomeAllocation(
        takeProfitTotal = 13_049L, reserved = 0L,
        takeProfitSplits = listOf(OptionSpendSplit(spendBp = 5_000L, amount = 4_699L, spend = 2_350L)),
        reserveSplits = listOf(OptionSpendSplit(spendBp = 0L, amount = 1_000L, spend = 0L)),
        rentSplits = listOf(OptionRentSplit(keepBp = 3_333L, buyBackBp = 3_333L, amount = 6_243L, keep = 2_081L, buyBack = 2_081L)),
        legacyReserveInRent = 6_000L, lossBeyondReserve = 138L, spent = 0L, donatedTotal = 0L, boughtBack = 0L,
        donation = OptionDonationProgress(year = 2026, target = 3_600L, donated = 0L, remaining = 3_600L)
    )

    @Test
    fun stepsUseTheSameNumbers() {
        val text = OptionAllocationStepsText.of(allocation, cumulativeNetRent = -2_245L)
        assertEquals(5, text.steps.size)
        assertTrue(text.steps[0].contains("實收合計 13,049"))
        assertTrue(text.steps[0].contains("共 8,350"))
        assertTrue(text.steps[0].contains("剩下 4,699"))
        assertTrue(text.steps[1].contains("退回 1,000"))
        assertTrue(text.steps[1].contains("可花 0、滾回備用金池 1,000；租金 6,243（含改版前平倉退回的預留金 6,000，照舊規則一起分）"))
        assertTrue(text.steps[1].contains("-2,245"))
        assertTrue(text.steps[2].contains("多出的 138"))
        assertTrue(text.steps[2].contains("+1,943"))
        assertTrue(text.steps[3].contains("2,350 ＋ 0 ＋ 2,081 = 4,431"))
        assertTrue(text.steps[3].contains("還要拿出來 4,431"))
        assertEquals("滾回備用金池：取利 2,349 ＋ 退回的預留金 1,000 ＋ 租金 2,081 = 5,430。", text.steps[4])
        assertEquals(4, text.notes.size)
    }

    @Test
    fun pastBuyBacksAreNotCountedAsRolledIntoPool() {
        fun step(boughtBack: Long) = OptionAllocationStepsText.of(allocation.copy(boughtBack = boughtBack), 0L).steps[4]
        assertTrue(step(5_000L).endsWith("= 5,430，減掉以前已買回的 5,000，滾回池子的是 430。"))
        assertTrue(step(6_000L).endsWith("以前已買回 6,000，比分到的多 570，所以沒有滾回池子。"))
    }

    @Test
    fun negativeOwedSaysOverspent() {
        val text = OptionAllocationStepsText.of(allocation.copy(spent = 5_000L), cumulativeNetRent = 0L)
        assertTrue(text.steps[3].contains("多花了 569"))
    }

    @Test
    fun noLossBeyondReserve() {
        val text = OptionAllocationStepsText.of(
            allocation.copy(lossBeyondReserve = 0L, legacyReserveInRent = 0L),
            cumulativeNetRent = 0L
        )
        assertTrue(text.steps[2].contains("沒有哪組虧得比預留金多"))
        assertTrue(text.steps[1].contains("租金 6,243分成"))
    }

    @Test
    fun clearedReserveAddsUp() {
        val cleared = OptionAllocationStepsText.of(allocation.copy(lossReserveCleared = 1_943L), cumulativeNetRent = 0L)
        assertTrue(cleared.steps[2].contains("留存 2,081，減掉超過預留金的虧損 138、已歸零 1,943，虧損準備餘額 0。"))
        assertEquals(OptionAllocationStepsText.of(allocation, 0L).steps[3], cleared.steps[3])
        assertEquals(OptionAllocationStepsText.of(allocation, 0L).steps[4], cleared.steps[4])

        val lossAfter = OptionAllocationStepsText.of(
            allocation.copy(lossReserveCleared = 1_943L, lossBeyondReserve = 638L),
            cumulativeNetRent = 0L
        )
        assertTrue(lossAfter.steps[2].contains("虧損準備餘額 -500，差的要從現貨取利補。"))
    }
}
