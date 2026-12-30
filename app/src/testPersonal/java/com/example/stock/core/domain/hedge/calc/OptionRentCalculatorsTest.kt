package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.OptionBudgetStatus
import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer
import com.example.stock.core.domain.hedge.model.OptionIncomeTransferKind
import com.example.stock.core.domain.hedge.model.OptionRentConfig
import com.example.stock.core.domain.hedge.model.OptionSettlementRatio
import com.example.stock.core.domain.hedge.model.OptionSpendSplit
import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.model.OptionSpreadRow
import com.example.stock.core.domain.hedge.model.OptionSpreadType
import java.math.BigDecimal
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 卡 57：收租價差的公式欄、風險預算（Call／Put 分開）、取利與資金分配（預留金、兩組固定比例、捐款進度）。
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

    /** 記下 [ratios] 當時比例的一組（v36 起記錄的） */
    private fun OptionSpreadRow.stamped(ratios: OptionRentConfig) =
        copy(spread = OptionRatioStamper.stamp(spread, previous = null, config = ratios))

    private fun transfer(kind: OptionIncomeTransferKind, amount: Long, date: LocalDate = day) =
        OptionIncomeTransfer(date = date, kind = kind, amount = amount)

    private fun allocate(vararg rows: OptionSpreadRow, transfers: List<OptionIncomeTransfer> = emptyList()) =
        OptionIncomeAllocationCalculator.allocate(rows.toList(), transfers, config, 2026)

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
    fun `預設比例 取利可用各半 租金三等分 捐款目標 3600`() {
        assertEquals(5_000L, config.takeProfitSpendBp)
        assertEquals(3_333L, config.rentKeepBp)
        assertEquals(3_333L, config.rentBuyBackBp)
        assertEquals(3_334L, config.rentSpendBp)
        assertEquals(3_600L, config.donationYearlyTarget)
    }

    @Test
    fun `取利後還沒結算 先扣最大虧損當預留金 剩下的分可花和買回`() {
        val a = allocate(example())
        assertEquals(3_000L, a.takeProfitTotal)
        assertEquals(1_500L, a.reserved)
        assertEquals(1_500L, a.takeProfitAvailable)
        assertEquals(750L, a.takeProfitSpend)
        assertEquals(750L, a.takeProfitBuyBack)
        assertEquals(0L, a.rentTotal)
    }

    @Test
    fun `虧滿 預留金付掉 沒有錢退回`() {
        val a = allocate(example(closeDate = day, realized = -1_500L))
        assertEquals(0L, a.reserved)
        assertEquals(1_500L, a.takeProfitAvailable)
        assertEquals(0L, a.rentTotal)
        assertEquals(0L, a.lossBeyondReserve)
        assertEquals(750L, a.spendShare)
        assertEquals(750L, a.buyBackShare)
    }

    @Test
    fun `舊規則 虧一部分 剩下的預留金三等分`() {
        // 虧 600：預留 1,500 付 600，剩 900 → 留存 300、買回 300、可花 300
        val a = allocate(example(closeDate = day, realized = -600L))
        assertEquals(900L, a.rentTotal)
        assertEquals(300L, a.rentKeep)
        assertEquals(300L, a.rentBuyBack)
        assertEquals(300L, a.rentSpend)
        assertEquals(1_050L, a.spendShare)
        assertEquals(1_050L, a.buyBackShare)
        assertEquals(300L, a.lossReserveBalance)
    }

    @Test
    fun `舊規則 取利後沒被突破 預留金和租金一起三等分`() {
        // 預留 1,500 ＋ 租金 500 = 2,000 → 留存 667、買回 667、可花 666（四捨五入，可花拿剩下的）
        val a = allocate(example(closeDate = day, realized = 500L))
        assertEquals(0L, a.reserved)
        assertEquals(2_000L, a.rentTotal)
        assertEquals(667L, a.rentKeep)
        assertEquals(667L, a.rentBuyBack)
        assertEquals(666L, a.rentSpend)
        assertEquals(750L + 666L, a.spendShare)
        assertEquals(750L + 667L, a.buyBackShare)
    }

    @Test
    fun `沒取利 沒被突破 租金三等分`() {
        val a = allocate(example(closeDate = day, realized = 500L, takeProfit = null))
        assertEquals(0L, a.takeProfitAvailable)
        assertEquals(500L, a.rentTotal)
        assertEquals(167L, a.rentKeep)
        assertEquals(167L, a.rentBuyBack)
        assertEquals(166L, a.rentSpend)
    }

    @Test
    fun `沒取利就虧滿 超過預留金的虧損 先從留存扣 不夠是負數`() {
        val lossOnly = allocate(example(closeDate = day, realized = -1_500L, takeProfit = null))
        assertEquals(1_500L, lossOnly.lossBeyondReserve)
        assertEquals(-1_500L, lossOnly.lossReserveBalance)
        assertEquals(0L, lossOnly.spendShare)
        assertEquals(0L, lossOnly.buyBackShare)

        // 前一組收租留存 167，這組虧滿 1,500 → 準備還差 1,333；已經分出去的可花、買回不扣回
        val a = allocate(
            example(closeDate = day, realized = 500L, takeProfit = null, id = 1L),
            example(closeDate = day, realized = -1_500L, takeProfit = null, id = 2L)
        )
        assertEquals(167L, a.rentKeep)
        assertEquals(-1_333L, a.lossReserveBalance)
        assertEquals(166L, a.spendShare)
    }

    @Test
    fun `取利比最大虧損少 預留金就是取利 虧滿時不夠的算超過預留金`() {
        val a = allocate(example(closeDate = day, realized = -1_500L, takeProfit = 1_000L))
        assertEquals(0L, a.takeProfitAvailable)
        assertEquals(500L, a.lossBeyondReserve)
    }

    @Test
    fun `比例可以改 取利可花 30% 收租留存 50% 買回 20%`() {
        val custom = config.copy(takeProfitSpendBp = 3_000L, rentKeepBp = 5_000L, rentBuyBackBp = 2_000L)
        val a = allocate(example(closeDate = day, realized = 500L).stamped(custom))
        assertEquals(450L, a.takeProfitSpend)
        assertEquals(1_050L, a.takeProfitBuyBack)
        // 退回的預留金 1,500 跟取利一樣 30% 可花；租金 500 才分三份
        assertEquals(450L, a.reserveSpend)
        assertEquals(1_050L, a.reserveBuyBack)
        assertEquals(250L, a.rentKeep)
        assertEquals(100L, a.rentBuyBack)
        assertEquals(150L, a.rentSpend)
        assertEquals(0L, a.legacyReserveInRent)
    }

    @Test
    fun `退回的預留金照取利比例 虧一部分時只退剩下的 沒有租金`() {
        val a = allocate(example(closeDate = day, realized = -600L).stamped(config.copy(takeProfitSpendBp = 0L)))
        assertEquals(900L, a.reserveReturn)
        assertEquals(0L, a.reserveSpend)
        assertEquals(900L, a.reserveBuyBack)
        assertEquals(0L, a.rentTotal)
        assertEquals(0L, a.lossReserveBalance)
        assertEquals(1_500L + 900L, a.buyBackShare)
        assertEquals(0L, a.spendShare)
    }

    @Test
    fun `新規則 虧超過預留金照樣從留存扣`() {
        val a = allocate(example(closeDate = day, realized = -1_500L, takeProfit = 1_000L).stamped(config))
        assertEquals(0L, a.reserveReturn)
        assertEquals(500L, a.lossBeyondReserve)
        assertEquals(-500L, a.lossReserveBalance)
    }

    @Test
    fun `改設定的比例 已經記錄的完全不變`() {
        val rows = listOf(
            example(closeDate = day, realized = 500L, id = 1L).stamped(config),
            example(id = 2L).stamped(config),
            example(closeDate = day, realized = 500L, id = 3L)
        )
        val before = OptionIncomeAllocationCalculator.allocate(rows, emptyList(), config, 2026)
        val changed = config.copy(takeProfitSpendBp = 0L, rentKeepBp = 0L, rentBuyBackBp = 10_000L)
        assertEquals(before, OptionIncomeAllocationCalculator.allocate(rows, emptyList(), changed, 2026))
    }

    @Test
    fun `取利比例 50 改 0 再改 30 各自只算自己那段`() {
        val a = allocate(
            example(id = 1L).stamped(config),
            example(id = 2L).stamped(config.copy(takeProfitSpendBp = 0L)),
            example(id = 3L).stamped(config.copy(takeProfitSpendBp = 3_000L))
        )
        assertEquals(
            listOf(OptionSpendSplit(5_000L, 1_500L, 750L), OptionSpendSplit(0L, 1_500L, 0L), OptionSpendSplit(3_000L, 1_500L, 450L)),
            a.takeProfitSplits
        )
        assertEquals(1_200L, a.spendShare)
        assertEquals(3_300L, a.buyBackShare)
    }

    @Test
    fun `50% 取利的組 改 0% 後才平倉 預留金照平倉當時的 0%`() {
        val taken = example(id = 1L).stamped(config).spread
        val closed = OptionRatioStamper.stamp(
            taken.copy(closeDate = day, realizedPnl = 500L), previous = taken, config = config.copy(takeProfitSpendBp = 0L)
        )
        val a = allocate(row(closed))
        assertEquals(750L, a.takeProfitSpend)
        assertEquals(1_500L, a.reserveBuyBack)
        assertEquals(500L, a.rentTotal)
    }

    @Test
    fun `同一個比例的先加總再四捨五入 不會多出誤差`() {
        // 每組取利可用 1 元：分開算每組可花都進位成 1，合起來 3 元 × 50% = 2（1.5 進位）
        val a = allocate(*(1L..3L).map { example(id = it, takeProfit = 1_501L) }.toTypedArray())
        assertEquals(3L, a.takeProfitAvailable)
        assertEquals(2L, a.takeProfitSpend)
        assertEquals(1L, a.takeProfitBuyBack)
    }

    @Test
    fun `舊規則和新規則的組並存 租金同比例合在一起 舊的預留金另外標出來`() {
        val a = allocate(
            example(closeDate = day, realized = 500L, id = 1L),
            example(closeDate = day, realized = 500L, id = 2L).stamped(config)
        )
        assertEquals(1_500L, a.legacyReserveInRent)
        assertEquals(1_500L, a.reserveReturn)
        assertEquals(2_500L, a.rentTotal)
        assertEquals(1, a.rentSplits.size)
        assertEquals(OptionSettlementRatio.LEGACY.rentKeepBp, a.rentSplits.single().keepBp)
    }

    @Test
    fun `已記的可花 捐款和買回扣掉後是欠額 多花是負數`() {
        val a = allocate(
            example(),
            example(closeDate = day, realized = 500L, takeProfit = null, id = 2L),
            transfers = listOf(
                transfer(OptionIncomeTransferKind.SPEND, 700L),
                transfer(OptionIncomeTransferKind.DONATE, 300L),
                transfer(OptionIncomeTransferKind.BUY_BACK, 300L)
            )
        )
        // 可花 750 ＋ 166 = 916，買回 750 ＋ 167 = 917
        assertEquals(916L, a.spendShare)
        assertEquals(917L, a.buyBackShare)
        assertEquals(700L, a.spent)
        assertEquals(300L, a.donatedTotal)
        assertEquals(-84L, a.spendOwed)
        assertEquals(617L, a.rolledIntoPool)
    }

    @Test
    fun `今年捐款進度 只算今年 超過目標還差是 0`() {
        val a = allocate(
            example(),
            transfers = listOf(
                transfer(OptionIncomeTransferKind.DONATE, 1_000L, LocalDate(2025, 12, 31)),
                transfer(OptionIncomeTransferKind.DONATE, 300L, LocalDate(2026, 1, 5)),
                transfer(OptionIncomeTransferKind.DONATE, 300L, LocalDate(2026, 6, 5))
            )
        )
        assertEquals(2026, a.donation.year)
        assertEquals(3_600L, a.donation.target)
        assertEquals(600L, a.donation.donated)
        assertEquals(3_000L, a.donation.remaining)
        assertEquals(1_600L, a.donatedTotal)

        val over = OptionIncomeAllocationCalculator.allocate(
            emptyList(),
            listOf(transfer(OptionIncomeTransferKind.DONATE, 4_000L)),
            config,
            2026
        )
        assertEquals(0L, over.donation.remaining)
    }

    @Test
    fun `捐款起始年 晚於今年時 進度算起始年 撥款照日期的年份歸`() {
        val transfers = listOf(
            transfer(OptionIncomeTransferKind.DONATE, 3_600L, LocalDate(2026, 3, 1)),
            transfer(OptionIncomeTransferKind.DONATE, 500L, LocalDate(2027, 1, 2))
        )
        val startNext = config.copy(donationStartYear = 2027)
        val a = OptionIncomeAllocationCalculator.allocate(emptyList(), transfers, startNext, 2026)
        assertEquals(2027, a.donation.year)
        assertEquals(500L, a.donation.donated)
        assertEquals(3_100L, a.donation.remaining)
        // 可花欠額照樣扣掉所有已撥捐款
        assertEquals(4_100L, a.donatedTotal)

        // 到了 2028 年，照今年算
        assertEquals(2028, OptionIncomeAllocationCalculator.allocate(emptyList(), transfers, startNext, 2028).donation.year)
        // 起始年早於今年或沒設定，都算今年
        assertEquals(2026, config.copy(donationStartYear = 2020).donationYear(2026))
        assertEquals(2026, config.donationYear(2026))
    }

    @Test
    fun `整頁資料 未平倉與已平倉分開 累計淨收租含虧損`() {
        val spreads = listOf(
            spread(OptionSpreadType.CALL, 48_500L, 48_550L, 1_200L, closeDate = LocalDate(2026, 12, 3), realized = 130L, id = 1L),
            spread(OptionSpreadType.CALL, 49_600L, 49_700L, 2_400L, closeDate = LocalDate(2026, 12, 10), realized = -2_491L, id = 2L),
            spread(OptionSpreadType.PUT, 49_300L, 49_250L, 1_000L, id = 3L)
        )
        val overview = OptionRentOverviewBuilder.build(spreads, config, emptyList(), 1_070_000L, 0L, 2026)
        assertEquals(listOf(3L), overview.openRows.map { it.spread.id })
        assertEquals(listOf(2L, 1L), overview.closedRows.map { it.spread.id })
        assertEquals(-2_361L, overview.cumulativeNetRent)
        assertEquals(0L, overview.budget.call.openMaxLoss)
        assertEquals(2_000L, overview.budget.put.openMaxLoss)
    }
}
