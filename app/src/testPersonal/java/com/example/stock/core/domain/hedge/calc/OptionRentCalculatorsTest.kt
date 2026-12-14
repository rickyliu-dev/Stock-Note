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
 * 卡 57：收租價差的公式欄、風險預算、資金分配。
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
        id: Long = 0L
    ) = OptionSpread(
        id = id,
        openDate = day,
        type = type,
        sellStrike = sell,
        buyStrike = buy,
        sets = sets,
        premiumTimes100 = premiumTimes100,
        closeDate = closeDate,
        realizedPnl = realized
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
        val budget = OptionRiskBudgetCalculator.budget(1_070_000L, emptyList(), config)
        assertEquals(3_566L, budget.budget)
        assertEquals(OptionBudgetStatus.NO_OPEN, budget.status)
        assertEquals(3_566L, budget.remaining)
    }

    @Test
    fun `只拿 Call 未平倉最大虧損對照預算 Put 只顯示`() {
        val rows = listOf(
            row(spread(OptionSpreadType.CALL, 48_500L, 48_550L, 1_200L)),
            row(spread(OptionSpreadType.PUT, 49_300L, 49_250L, 1_000L)),
            // 已平倉的不算
            row(spread(OptionSpreadType.CALL, 49_600L, 49_700L, 2_400L, closeDate = day, realized = 747L))
        )
        val budget = OptionRiskBudgetCalculator.budget(1_070_000L, rows, config)
        assertEquals(1_900L, budget.callOpenMaxLoss)
        assertEquals(2_000L, budget.putOpenMaxLoss)
        assertEquals(BigDecimal("0.532810"), budget.usage)
        assertEquals(OptionBudgetStatus.WITHIN, budget.status)
        assertEquals(1_666L, budget.remaining)
    }

    @Test
    fun `使用率超過 80% 接近上限 超過 100% 超過預算`() {
        // 寬 100、收 20 點：門檻 80 點 × 50 = 4,000 > 3,566 → 超過預算
        val over = OptionRiskBudgetCalculator.budget(
            1_070_000L,
            listOf(row(spread(OptionSpreadType.CALL, 49_600L, 49_700L, 2_000L))),
            config
        )
        assertEquals(4_000L, over.callOpenMaxLoss)
        assertEquals(OptionBudgetStatus.OVER, over.status)
        assertEquals(-434L, over.remaining)

        // 3,000 ÷ 3,566 = 84% → 接近上限
        val nearLimit = OptionRiskBudgetCalculator.budget(
            1_070_000L,
            listOf(row(spread(OptionSpreadType.CALL, 48_500L, 48_600L, 4_000L))),
            config
        )
        assertEquals(3_000L, nearLimit.callOpenMaxLoss)
        assertEquals(OptionBudgetStatus.NEAR_LIMIT, nearLimit.status)
    }

    @Test
    fun `預算是 0 卻有 Call 未平倉 算超過預算 使用率是 null`() {
        val budget = OptionRiskBudgetCalculator.budget(0L, listOf(row(spread(OptionSpreadType.CALL, 48_500L, 48_550L, 1_200L))), config)
        assertNull(budget.usage)
        assertEquals(OptionBudgetStatus.OVER, budget.status)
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

    @Test
    fun `資金分配 收租收入照 50% 拆 虧損只顯示不扣`() {
        // 追蹤表的 6 筆淨已實現：130、94、−2,491、102、456、747
        val spreads = listOf(130L, 94L, -2_491L, 102L, 456L, 747L).mapIndexed { i, pnl ->
            spread(OptionSpreadType.CALL, 48_500L, 48_550L, 1_200L, closeDate = day, realized = pnl, id = i + 1L)
        } + spread(OptionSpreadType.CALL, 48_500L, 48_550L, 1_200L) // 未平倉不算
        val transfers = listOf(OptionIncomeTransfer(id = 1L, date = day, kind = OptionIncomeTransferKind.WITHDRAW, amount = 500L))

        val a = OptionIncomeAllocationCalculator.allocate(spreads, transfers, 5_000L)

        assertEquals(1_529L, a.rentIncome)
        assertEquals(-2_491L, a.lossTotal)
        assertEquals(500L, a.withdrawn)
        assertEquals(0L, a.replenished)
        assertEquals(1_029L, a.available)
        // 1,529 × 50% = 764.5 → 提領 765，回補拿剩下的 764
        assertEquals(265L, a.withdrawOwed)
        assertEquals(764L, a.replenishOwed)
    }

    @Test
    fun `提領超過應得時欠額是負數`() {
        val spreads = listOf(spread(OptionSpreadType.CALL, 48_500L, 48_550L, 1_200L, closeDate = day, realized = 600L))
        val transfers = listOf(OptionIncomeTransfer(date = day, kind = OptionIncomeTransferKind.WITHDRAW, amount = 400L))
        val a = OptionIncomeAllocationCalculator.allocate(spreads, transfers, 5_000L)
        assertEquals(-100L, a.withdrawOwed)
        assertEquals(300L, a.replenishOwed)
    }

    @Test
    fun `整頁資料 未平倉與已平倉分開 累計淨收租含虧損`() {
        val spreads = listOf(
            spread(OptionSpreadType.CALL, 48_500L, 48_550L, 1_200L, closeDate = LocalDate(2026, 12, 3), realized = 130L, id = 1L),
            spread(OptionSpreadType.CALL, 49_600L, 49_700L, 2_400L, closeDate = LocalDate(2026, 12, 10), realized = -2_491L, id = 2L),
            spread(OptionSpreadType.PUT, 49_300L, 49_250L, 1_000L, id = 3L)
        )
        val overview = OptionRentOverviewBuilder.build(spreads, config, emptyList(), 1_070_000L)
        assertEquals(listOf(3L), overview.openRows.map { it.spread.id })
        assertEquals(listOf(2L, 1L), overview.closedRows.map { it.spread.id })
        assertEquals(-2_361L, overview.cumulativeNetRent)
        assertEquals(0L, overview.budget.callOpenMaxLoss)
        assertEquals(2_000L, overview.budget.putOpenMaxLoss)
    }
}
