package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.OptionBudgetStatus
import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer
import com.example.stock.core.domain.hedge.model.OptionIncomeTransferKind
import com.example.stock.core.domain.hedge.model.OptionRentConfig
import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.model.OptionSpreadRow
import com.example.stock.core.domain.hedge.model.OptionSpreadType
import java.math.BigDecimal
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 卡 57：收租價差的公式欄、風險預算（Call／Put 分開）、取利與資金分配（預留金、可花、買回現貨）。
 * 預期值來自 Google 追蹤表「收租部位紀錄」「資金分配」頁的公式（每點 50 元），不是照實作反推。
 */
class OptionRentCalculatorsTest {

    private val day = LocalDate(2026, 12, 1)
    private val config = OptionRentConfig.DEFAULT

    private fun spread(
        type: OptionSpreadType,
        sell: Long,
        buy: Long,
        premiumTimes100: Long,
        sets: Long = 1L,
        closeDate: LocalDate? = null,
        realized: Long? = null,
        id: Long = 0L,
        takeProfit: Long? = null
    ) = OptionSpread(
        id = id,
        openDate = day,
        type = type,
        sellStrike = sell,
        buyStrike = buy,
        sets = sets,
        premiumTimes100 = premiumTimes100,
        closeDate = closeDate,
        realizedPnl = realized,
        takeProfitDate = takeProfit?.let { day },
        takeProfitAmount = takeProfit
    )

    private fun row(spread: OptionSpread) = OptionSpreadRow(spread, OptionSpreadCalculator.figures(spread, config.pointValue))

    @Test
    fun `追蹤表 Call 48500／48550 收 12 點 最大虧損 1900 最大獲利 600`() {
        val f = OptionSpreadCalculator.figures(spread(OptionSpreadType.CALL, 48_500L, 48_550L, 1_200L), 50L)
        assertEquals(50L, f.widthPoints)
        assertEquals(3_800L, f.earlyCloseThresholdTimes100)
        assertEquals(1_900L, f.maxLoss)
        assertEquals(600L, f.maxProfit)
    }

    @Test
    fun `追蹤表 Call 49600／49700 收 24 點 最大虧損 3800`() {
        val f = OptionSpreadCalculator.figures(spread(OptionSpreadType.CALL, 49_600L, 49_700L, 2_400L), 50L)
        assertEquals(3_800L, f.maxLoss)
        assertEquals(1_200L, f.maxProfit)
    }

    @Test
    fun `追蹤表 Put 49300／49250 收 10 點 最大虧損 2000`() {
        val f = OptionSpreadCalculator.figures(spread(OptionSpreadType.PUT, 49_300L, 49_250L, 1_000L), 50L)
        assertEquals(2_000L, f.maxLoss)
        assertEquals(500L, f.maxProfit)
    }

    @Test
    fun `組數乘進去 小數點數四捨五入到元`() {
        // 寬 50、收 12.5 點、3 組：門檻 37.5 × 50 × 3 = 5,625；獲利 12.5 × 50 × 3 = 1,875
        val f = OptionSpreadCalculator.figures(50L, 1_250L, 3L, 50L)
        assertEquals(5_625L, f.maxLoss)
        assertEquals(1_875L, f.maxProfit)
        // 收 0.01 點、1 組、每點 50：0.5 元 → 1
        assertEquals(1L, OptionSpreadCalculator.figures(50L, 1L, 1L, 50L).maxProfit)
    }

    @Test
    fun `風險預算 長方名目 × 1% × 33點33% 四捨五入到元`() {
        // 1,070,000 × 1% × 33.33% = 3,566.31 → 3,566（追蹤表用 1/3 是 3,566.67，差不到 1 元）
        val budget = OptionRiskBudgetCalculator.budget(1_070_000L, 0L, emptyList(), config).call
        assertEquals(3_566L, budget.budget)
        assertEquals(OptionBudgetStatus.NO_OPEN, budget.status)
        assertEquals(3_566L, budget.remaining)
    }

    @Test
    fun `Call 用長方名目 Put 用淨空單名目 各自只拿自己那邊的未平倉`() {
        val rows = listOf(
            row(spread(OptionSpreadType.CALL, 48_500L, 48_550L, 1_200L)),
            row(spread(OptionSpreadType.PUT, 49_300L, 49_250L, 1_000L)),
            // 已平倉的不算
            row(spread(OptionSpreadType.CALL, 49_600L, 49_700L, 2_400L, closeDate = day, realized = 747L))
        )
        // 淨空單名目 900,000 × 1% × 33.33% = 2,999.7 → 3,000
        val budget = OptionRiskBudgetCalculator.budget(1_070_000L, 900_000L, rows, config)

        assertEquals(1_900L, budget.call.openMaxLoss)
        assertEquals(BigDecimal("0.532810"), budget.call.usage)
        assertEquals(OptionBudgetStatus.WITHIN, budget.call.status)
        assertEquals(1_666L, budget.call.remaining)

        assertEquals(900_000L, budget.put.notional)
        assertEquals(3_000L, budget.put.budget)
        assertEquals(2_000L, budget.put.openMaxLoss)
        assertEquals(OptionBudgetStatus.WITHIN, budget.put.status)
        assertEquals(1_000L, budget.put.remaining)
    }

    @Test
    fun `空單不夠 Put 預算是 0 開了 Put 算超過預算 還能開 0 組`() {
        val rows = listOf(row(spread(OptionSpreadType.PUT, 49_300L, 49_250L, 1_000L)))
        val put = OptionRiskBudgetCalculator.budget(1_070_000L, 0L, rows, config).put
        assertEquals(0L, put.budget)
        assertNull(put.usage)
        assertEquals(OptionBudgetStatus.OVER, put.status)
        assertEquals(-2_000L, put.remaining)
        assertEquals(0L, OptionRiskBudgetCalculator.setsAvailable(put.remaining, 2_000L))
    }

    @Test
    fun `使用率超過 80% 接近上限 超過 100% 超過預算`() {
        // 寬 100、收 20 點：門檻 80 點 × 50 = 4,000 > 3,566 → 超過預算
        val over = OptionRiskBudgetCalculator.budget(
            1_070_000L,
            0L,
            listOf(row(spread(OptionSpreadType.CALL, 49_600L, 49_700L, 2_000L))),
            config
        ).call
        assertEquals(4_000L, over.openMaxLoss)
        assertEquals(OptionBudgetStatus.OVER, over.status)
        assertEquals(-434L, over.remaining)

        // 3,000 ÷ 3,566 = 84% → 接近上限
        val nearLimit = OptionRiskBudgetCalculator.budget(
            1_070_000L,
            0L,
            listOf(row(spread(OptionSpreadType.CALL, 48_500L, 48_600L, 4_000L))),
            config
        ).call
        assertEquals(3_000L, nearLimit.openMaxLoss)
        assertEquals(OptionBudgetStatus.NEAR_LIMIT, nearLimit.status)
    }

    @Test
    fun `還能開幾組 剩下預算除以每組最大虧損 無條件捨去`() {
        assertEquals(1L, OptionRiskBudgetCalculator.setsAvailable(3_566L, 1_900L))
        assertEquals(0L, OptionRiskBudgetCalculator.setsAvailable(1_666L, 1_900L))
        assertEquals(2L, OptionRiskBudgetCalculator.setsAvailable(3_800L, 1_900L))
        // 已經超出預算：0 組（畫面只提醒，不擋新增）
        assertEquals(0L, OptionRiskBudgetCalculator.setsAvailable(-434L, 1_900L))
        assertNull(OptionRiskBudgetCalculator.setsAvailable(3_566L, 0L))
    }

    // 你的例子：寬 40 點、收 10 點、1 組 → 最大虧損 1,500（已扣權利金 500），預設 2 倍 → 建議取利 3,000
    private fun example(closeDate: LocalDate? = null, realized: Long? = null, takeProfit: Long? = 3_000L, id: Long = 1L) =
        row(spread(OptionSpreadType.CALL, 48_500L, 48_540L, 1_000L, closeDate = closeDate, realized = realized, id = id, takeProfit = takeProfit))

    private fun transfer(kind: OptionIncomeTransferKind, amount: Long) =
        OptionIncomeTransfer(date = day, kind = kind, amount = amount)

    private fun allocate(vararg rows: OptionSpreadRow, transfers: List<OptionIncomeTransfer> = emptyList()) =
        OptionIncomeAllocationCalculator.allocate(rows.toList(), transfers, config.spendBp)

    @Test
    fun `建議取利 最大虧損乘取利倍數 預設 2 倍`() {
        assertEquals(1_500L, example().figures.maxLoss)
        assertEquals(500L, example().figures.maxProfit)
        assertEquals(200L, config.takeProfitMultipleTimes100)
        assertEquals(3_000L, OptionTakeProfitCalculator.suggested(1_500L, config.takeProfitMultipleTimes100))
        assertEquals(4_500L, OptionTakeProfitCalculator.suggested(1_500L, 300L))
        // 倍數可以有小數：1.5 倍
        assertEquals(2_250L, OptionTakeProfitCalculator.suggested(1_500L, 150L))
    }

    @Test
    fun `取利後還沒結算 先扣最大虧損當預留金 剩下的分可花和買回`() {
        val a = allocate(example())
        assertEquals(3_000L, a.takeProfitTotal)
        assertEquals(1_500L, a.reserved)
        assertEquals(1_500L, a.available)
        assertEquals(750L, a.spendShare)
        assertEquals(750L, a.buyBackShare)
    }

    @Test
    fun `虧滿 預留金付掉 可用不變`() {
        val a = allocate(example(closeDate = day, realized = -1_500L))
        assertEquals(0L, a.reserved)
        assertEquals(1_500L, a.available)
        assertEquals(0L, a.lossBeyondReserve)
    }

    @Test
    fun `虧一部分 剩下的預留金轉可用`() {
        // 虧 600：預留 1,500 付 600，剩 900 轉可用 → 1,500 + 900 = 2,400
        val a = allocate(example(closeDate = day, realized = -600L))
        assertEquals(2_400L, a.available)
        assertEquals(1_200L, a.spendShare)
        assertEquals(1_200L, a.buyBackShare)
    }

    @Test
    fun `取利後沒被突破 預留金和結算租金都轉可用`() {
        // 1,500 ＋ 預留 1,500 ＋ 租金 500 = 3,500
        val a = allocate(example(closeDate = day, realized = 500L))
        assertEquals(0L, a.reserved)
        assertEquals(3_500L, a.available)
        assertEquals(1_750L, a.spendShare)
        assertEquals(1_750L, a.buyBackShare)
    }

    @Test
    fun `沒取利 沒被突破 結算租金直接算可用`() {
        val a = allocate(example(closeDate = day, realized = 500L, takeProfit = null))
        assertEquals(500L, a.available)
        assertEquals(250L, a.spendShare)
        assertEquals(250L, a.buyBackShare)
    }

    @Test
    fun `沒取利就虧滿 超過預留金的虧損從可用扣 不分`() {
        val a = allocate(example(closeDate = day, realized = -1_500L, takeProfit = null))
        assertEquals(-1_500L, a.available)
        assertEquals(1_500L, a.lossBeyondReserve)
        assertEquals(0L, a.spendShare)
        assertEquals(0L, a.buyBackShare)
    }

    @Test
    fun `取利比最大虧損少 預留金就是取利 虧滿時不夠的算超過預留金`() {
        val a = allocate(example(closeDate = day, realized = -1_500L, takeProfit = 1_000L))
        assertEquals(-500L, a.available)
        assertEquals(500L, a.lossBeyondReserve)
    }

    @Test
    fun `已記的可花和買回扣掉後是欠額 多花是負數`() {
        val a = allocate(
            example(),
            example(closeDate = day, realized = 500L, takeProfit = null, id = 2L),
            transfers = listOf(
                transfer(OptionIncomeTransferKind.SPEND, 1_200L),
                transfer(OptionIncomeTransferKind.BUY_BACK, 300L)
            )
        )
        // 可用 1,500 ＋ 500 = 2,000 → 各 1,000
        assertEquals(2_000L, a.available)
        assertEquals(1_200L, a.spent)
        assertEquals(300L, a.boughtBack)
        assertEquals(500L, a.unallocated)
        assertEquals(-200L, a.spendOwed)
        assertEquals(700L, a.buyBackOwed)
    }

    @Test
    fun `奇數元 可花四捨五入 買回拿剩下的`() {
        val a = allocate(example(closeDate = day, realized = 1_529L, takeProfit = null))
        assertEquals(765L, a.spendShare)
        assertEquals(764L, a.buyBackShare)
    }

    @Test
    fun `整頁資料 未平倉與已平倉分開 累計淨收租含虧損`() {
        val spreads = listOf(
            spread(OptionSpreadType.CALL, 48_500L, 48_550L, 1_200L, closeDate = LocalDate(2026, 12, 3), realized = 130L, id = 1L),
            spread(OptionSpreadType.CALL, 49_600L, 49_700L, 2_400L, closeDate = LocalDate(2026, 12, 10), realized = -2_491L, id = 2L),
            spread(OptionSpreadType.PUT, 49_300L, 49_250L, 1_000L, id = 3L)
        )
        val overview = OptionRentOverviewBuilder.build(spreads, config, emptyList(), 1_070_000L, 0L)
        assertEquals(listOf(3L), overview.openRows.map { it.spread.id })
        assertEquals(listOf(2L, 1L), overview.closedRows.map { it.spread.id })
        assertEquals(-2_361L, overview.cumulativeNetRent)
        assertEquals(0L, overview.budget.call.openMaxLoss)
        assertEquals(2_000L, overview.budget.put.openMaxLoss)
    }
}
