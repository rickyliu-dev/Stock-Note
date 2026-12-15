package com.example.stock.feature.hedge.overview

import com.example.stock.core.domain.hedge.model.OptionBudgetStatus
import com.example.stock.core.domain.hedge.model.OptionDonationProgress
import com.example.stock.core.domain.hedge.model.OptionIncomeAllocation
import com.example.stock.core.domain.hedge.model.OptionRentConfig
import com.example.stock.core.domain.hedge.model.OptionRentOverview
import com.example.stock.core.domain.hedge.model.OptionRiskBudget
import com.example.stock.core.domain.hedge.model.OptionSideBudget
import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.model.OptionSpreadFigures
import com.example.stock.core.domain.hedge.model.OptionSpreadRow
import com.example.stock.core.domain.hedge.model.OptionSpreadType
import java.math.BigDecimal
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 避險頁改版：選擇權分頁摘要卡的文字與顏色，只挑既有計算結果，不重算 */
class HedgeSummaryTextOptionsTest {

    private fun side(type: OptionSpreadType, budget: Long, used: Long, status: OptionBudgetStatus) =
        OptionSideBudget(
            type = type,
            notional = 0L,
            budget = budget,
            openMaxLoss = used,
            usage = null,
            status = status,
            remaining = budget - used
        )

    private fun overview(
        call: OptionSideBudget = side(OptionSpreadType.CALL, 10_000L, 0L, OptionBudgetStatus.NO_OPEN),
        put: OptionSideBudget = side(OptionSpreadType.PUT, 0L, 0L, OptionBudgetStatus.NO_OPEN),
        spendOwed: Long = 0L,
        donation: OptionDonationProgress = OptionDonationProgress(year = 2026, target = 3_600L, donated = 0L, remaining = 3_600L),
        openRows: List<OptionSpreadRow> = emptyList()
    ) = OptionRentOverview(
        config = OptionRentConfig.DEFAULT,
        openRows = openRows,
        closedRows = emptyList(),
        budget = OptionRiskBudget(call = call, put = put),
        cumulativeNetRent = 0L,
        allocation = OptionIncomeAllocation(
            takeProfitTotal = 0L, reserved = 0L, takeProfitAvailable = 0L, takeProfitSpend = 0L,
            takeProfitBuyBack = 0L, settlementReturn = 0L, rentKeep = 0L, rentBuyBack = 0L, rentSpend = 0L,
            lossBeyondReserve = 0L, lossReserveBalance = 0L, spendShare = 0L, buyBackShare = 0L, spent = 0L,
            donatedTotal = 0L, boughtBack = 0L, spendOwed = spendOwed, buyBackOwed = 0L, donation = donation
        ),
        transfers = emptyList()
    )

    @Test
    fun `沒有未平倉 持有部位顯示 0 組`() {
        val text = HedgeSummaryText.optionPositions(overview(), null)
        assertEquals("0 組", text.value)
        assertEquals("沒有未平倉的價差", text.sub)
    }

    private fun row(sell: Long, buy: Long, expiry: LocalDate?) = OptionSpreadRow(
        spread = OptionSpread(
            openDate = LocalDate(2026, 12, 14),
            type = OptionSpreadType.CALL,
            sellStrike = sell,
            buyStrike = buy,
            sets = 1L,
            premiumTimes100 = 1_000L,
            expiryDate = expiry
        ),
        figures = OptionSpreadFigures(widthPoints = buy - sell, earlyCloseThresholdTimes100 = 9_000L, maxLoss = 4_500L, maxProfit = 500L)
    )

    @Test
    fun `持有部位 主數字是最近一組離 SC 幾點 副標是組數和最近結算日`() {
        val text = HedgeSummaryText.optionPositions(
            overview(openRows = listOf(row(28_000L, 28_100L, LocalDate(2026, 12, 16)), row(28_500L, 28_600L, null))),
            BigDecimal("27900")
        )
        assertEquals("離 SC 100 點", text.value)
        assertEquals("2 組，最近結算 12/16", text.sub)
        assertEquals(SummaryTone.NORMAL, text.tone)
    }

    @Test
    fun `持有部位 碰到 BC 紅字`() {
        val text = HedgeSummaryText.optionPositions(overview(openRows = listOf(row(28_000L, 28_100L, null))), BigDecimal("28200"))
        assertEquals("碰到 BC", text.value)
        assertEquals(SummaryTone.ERROR, text.tone)
    }

    @Test
    fun `持有部位 沒有指數 顯示組數`() {
        val text = HedgeSummaryText.optionPositions(overview(openRows = listOf(row(28_000L, 28_100L, null))), null)
        assertEquals("1 組", text.value)
        assertEquals("結算日未填，沒有指數", text.sub)
    }

    @Test
    fun `風險預算 任一邊超過 紅字並註明超過`() {
        val text = HedgeSummaryText.optionBudget(
            overview(call = side(OptionSpreadType.CALL, 10_000L, 12_000L, OptionBudgetStatus.OVER))
        )
        assertEquals(SummaryTone.ERROR, text.tone)
        assertTrue(text.sub.endsWith("，超過"))
    }

    @Test
    fun `風險預算 沒超過 一般顏色`() {
        val text = HedgeSummaryText.optionBudget(
            overview(call = side(OptionSpreadType.CALL, 10_000L, 5_000L, OptionBudgetStatus.WITHIN))
        )
        assertEquals(SummaryTone.NORMAL, text.tone)
        assertTrue(!text.sub.contains("超過"))
    }

    @Test
    fun `可花是負的 紅字`() {
        assertEquals(SummaryTone.ERROR, HedgeSummaryText.optionCash(overview(spendOwed = -100L)).tone)
        assertEquals(SummaryTone.NORMAL, HedgeSummaryText.optionCash(overview(spendOwed = 100L)).tone)
    }

    @Test
    fun `捐款達成 綠字並註明已達成`() {
        val done = HedgeSummaryText.optionDonation(
            overview(donation = OptionDonationProgress(year = 2026, target = 3_600L, donated = 3_600L, remaining = 0L))
        )
        assertEquals(SummaryTone.GOOD, done.tone)
        assertEquals("2026 年進度，已達成", done.sub)

        val notYet = HedgeSummaryText.optionDonation(overview())
        assertEquals(SummaryTone.NORMAL, notYet.tone)
        assertEquals("2026 年進度", notYet.sub)
    }
}
