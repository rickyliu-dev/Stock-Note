package com.example.stock.feature.hedge.options

import com.example.stock.core.domain.hedge.model.OptionDonationProgress
import com.example.stock.core.domain.hedge.model.OptionIncomeAllocation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 資金分配「怎麼算的」：步驟裡的數字要和原本畫面上的一樣（2026-12-18 截圖的數字） */
class OptionAllocationStepsTextTest {

    private val allocation = OptionIncomeAllocation(
        takeProfitTotal = 13_049L, reserved = 0L, takeProfitAvailable = 4_699L, takeProfitSpend = 2_350L,
        takeProfitBuyBack = 2_349L, settlementReturn = 6_243L, rentKeep = 2_081L, rentBuyBack = 2_081L, rentSpend = 2_081L,
        lossBeyondReserve = 138L, lossReserveBalance = 1_943L, spendShare = 4_431L, buyBackShare = 4_430L, spent = 0L,
        donatedTotal = 0L, boughtBack = 0L, spendOwed = 4_431L, buyBackOwed = 4_430L,
        donation = OptionDonationProgress(year = 2026, target = 3_600L, donated = 0L, remaining = 3_600L)
    )

    @Test
    fun stepsUseTheSameNumbers() {
        val text = OptionAllocationStepsText.of(allocation, cumulativeNetRent = -2_245L)
        assertEquals(5, text.steps.size)
        assertTrue(text.steps[0].contains("實收合計 13,049"))
        assertTrue(text.steps[0].contains("共 8,350"))
        assertTrue(text.steps[0].contains("剩下 4,699"))
        assertTrue(text.steps[1].contains("拿回來的合計 6,243"))
        assertTrue(text.steps[1].contains("-2,245"))
        assertTrue(text.steps[2].contains("多出的 138"))
        assertTrue(text.steps[2].contains("+1,943"))
        assertTrue(text.steps[3].contains("2,350 ＋ 2,081 = 4,431"))
        assertTrue(text.steps[3].contains("還要拿出來 4,431"))
        assertTrue(text.steps[4].contains("2,349 ＋ 2,081 = 4,430"))
        assertEquals(3, text.notes.size)
    }

    @Test
    fun negativeOwedSaysOverspent() {
        val text = OptionAllocationStepsText.of(allocation.copy(spent = 5_000L, spendOwed = -569L), cumulativeNetRent = 0L)
        assertTrue(text.steps[3].contains("多花了 569"))
    }

    @Test
    fun noLossBeyondReserve() {
        val text = OptionAllocationStepsText.of(
            allocation.copy(lossBeyondReserve = 0L, lossReserveBalance = 2_081L),
            cumulativeNetRent = 0L
        )
        assertTrue(text.steps[2].contains("沒有哪組虧得比預留金多"))
    }
}
