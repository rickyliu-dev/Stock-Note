package com.example.stock.feature.hedge.options

import com.example.stock.core.domain.hedge.calc.OptionSpreadCalculator
import com.example.stock.core.domain.hedge.model.OptionBudgetStatus
import com.example.stock.core.domain.hedge.model.OptionDonationProgress
import com.example.stock.core.domain.hedge.model.OptionEntry
import com.example.stock.core.domain.hedge.model.OptionExpiryKind
import com.example.stock.core.domain.hedge.model.OptionIncomeAllocation
import com.example.stock.core.domain.hedge.model.OptionRentConfig
import com.example.stock.core.domain.hedge.model.OptionRentSplit
import com.example.stock.core.domain.hedge.model.OptionRiskBudget
import com.example.stock.core.domain.hedge.model.OptionSideBudget
import com.example.stock.core.domain.hedge.model.OptionSpendSplit
import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.model.OptionSpreadFigures
import com.example.stock.core.domain.hedge.model.OptionSpreadRow
import com.example.stock.core.domain.hedge.model.OptionSpreadType
import com.example.stock.feature.hedge.common.FormulaExplanation
import java.math.BigDecimal
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 公式說明（點 i）：用你的數字代入，結果要和畫面上的數字一樣 */
class OptionFormulaTextTest {

    private val config = OptionRentConfig.DEFAULT

    /** 賣方 [sell] 點、買方 [buy] 點，週五選每口 12 元 */
    private fun entry(sell: Long, buy: Long) = OptionEntry(sell * 100L, buy * 100L, OptionExpiryKind.FRIDAY, feePerLot = 12L)

    private fun FormulaExplanation.mine(name: String): String =
        items.first { it.name == name }.mine ?: error("$name 沒有代入")

    private val budget = OptionRiskBudget(
        call = OptionSideBudget(
            type = OptionSpreadType.CALL,
            notional = 3_000_000L,
            budget = 9_999L,
            openMaxLoss = 1_500L,
            usage = BigDecimal("0.150015"),
            status = OptionBudgetStatus.WITHIN,
            remaining = 8_499L
        ),
        put = OptionSideBudget(
            type = OptionSpreadType.PUT,
            notional = 0L,
            budget = 0L,
            openMaxLoss = 0L,
            usage = null,
            status = OptionBudgetStatus.NO_OPEN,
            remaining = 0L
        )
    )

    @Test
    fun `風險預算 代入名目 1% 和 1 除以 3`() {
        val text = OptionFormulaText.budget(budget, config)
        assertEquals("3,000,000 × 1% × 33.33% = 9,999", text.mine("Bear Call 風險預算"))
        assertEquals("1,500 ÷ 9,999 = 15.0%", text.mine("Bear Call 使用率"))
        assertEquals("9,999 − 1,500 = 8,499", text.mine("Bear Call 剩下的預算"))
        assertEquals("風險預算是 0，算不出使用率。", text.mine("Bull Put 使用率"))
    }

    @Test
    fun `組數試算 寬 40 收 10 每組虧 1,500 還能開 5 組`() {
        val text = OptionFormulaText.trial(OptionSpreadType.CALL, 40L, entry(30L, 20L), OptionExpiryKind.FRIDAY, 8_499L, config, null)
        assertEquals("40 − 10 = 30 點", text.mine("提前平倉門檻"))
        assertEquals("(40 − 10) × 50 = 1,500", text.mine("每組最大虧損"))
        assertEquals("30 − 20 = 10 點", text.mine("收到點數"))
        assertEquals("12 × 2 = 24", text.mine("手續費"))
        assertEquals("賣方 30 × 50 × 0.1% → 2；買方 20 × 50 × 0.1% → 1；合計 3", text.mine("期交稅"))
        assertEquals("10 × 50 − 24 − 3 = 473", text.mine("每組最大獲利"))
        assertEquals("1,500 × 2 = 3,000", text.mine("突破時建議取利（每組）"))
        assertEquals("8,499 ÷ 1,500 = 5.66，小數捨去 → 5 組", text.mine("Bear Call 還能開幾組"))
    }

    @Test
    fun `組數試算 還沒填時用寬度 50 收 12 舉例`() {
        val text = OptionFormulaText.trial(OptionSpreadType.PUT, null, null, OptionExpiryKind.WEDNESDAY, 0L, config, null)
        assertTrue(text.intro!!.contains("舉例"))
        assertEquals("(50 − 12) × 50 = 1,900", text.mine("每組最大虧損"))
        assertEquals("18 × 2 = 36", text.mine("手續費"))
        assertEquals("剩下的預算 0，不夠一組 → 0 組", text.mine("Bull Put 還能開幾組"))
    }

    @Test
    fun `建議點位 有指數時代入`() {
        val call = OptionFormulaText.strikeItem(OptionSpreadType.CALL, BigDecimal("27936.5"), config, 50L)
        assertEquals("27,936.5 × 1.01（1 + 1%）= 28,215.87 → SC 28250，BC 28300", call.mine)
        val put = OptionFormulaText.strikeItem(OptionSpreadType.PUT, null, config, null)
        assertTrue(put.mine!!.contains("還沒有加權指數"))
    }

    @Test
    fun `建議點位 照設定的履約價間距取整`() {
        val item = OptionFormulaText.strikeItem(
            OptionSpreadType.CALL,
            BigDecimal("27936.5"),
            config.copy(strikeIntervalPoints = 100L),
            null
        )
        assertTrue(item.formula.contains("100 點的整數倍"))
        assertTrue(item.mine!!.endsWith("SC 28300"))
    }

    @Test
    fun `持有部位 最大虧損合計列出每組`() {
        fun row(sell: Long, buy: Long, maxLoss: Long) = OptionSpreadRow(
            spread = OptionSpread(
                openDate = LocalDate(2026, 12, 14),
                type = OptionSpreadType.CALL,
                sellStrike = sell,
                buyStrike = buy,
                sets = 1L,
                premiumTimes100 = 1_000L
            ),
            figures = OptionSpreadFigures(widthPoints = buy - sell, earlyCloseThresholdTimes100 = 3_000L, maxLoss = maxLoss, grossProfit = 500L)
        )
        val text = OptionFormulaText.positions(
            listOf(row(28_000L, 28_040L, 1_500L), row(28_100L, 28_150L, 2_000L)),
            BigDecimal("27900"),
            config
        )
        assertEquals("1,500 ＋ 2,000 = 3,500", text.mine("最大虧損合計"))
        assertEquals("(40 − 10) × 50 × 1 = 1,500", text.mine("最大虧損"))
        assertEquals("28000 − 27,900 ≈ 100 點；28040 − 27,900 ≈ 140 點", text.mine("離 SC／BC 幾點"))
    }

    private fun positionText(entry: OptionEntry?, sets: Long): FormulaExplanation {
        val spread = OptionSpread(
            openDate = LocalDate(2026, 12, 28), type = OptionSpreadType.CALL, sellStrike = 40_300L, buyStrike = 40_400L,
            sets = sets, premiumTimes100 = 1_500L, entry = entry
        )
        return OptionFormulaText.positions(listOf(OptionSpreadRow(spread, OptionSpreadCalculator.figures(spread, 50L))), null, config)
    }

    @Test
    fun `持有部位 最大獲利列出手續費和稅 不說期貨商確認過`() {
        val text = positionText(entry(40L, 25L), sets = 2L)
        assertEquals("12 × 2 × 2 組 = 48", text.mine("手續費"))
        assertEquals("賣方 40 × 50 × 0.1% × 2 組 → 4；買方 25 × 50 × 0.1% × 2 組 → 2；合計 6", text.mine("期交稅"))
        assertEquals("15 × 50 × 2 − 48 − 6 = 1,446", text.mine("最大獲利"))
        assertTrue(text.items.first { it.name == "最大獲利" }.formula.contains("還沒跟期貨商確認"))
    }

    @Test
    fun `持有部位 舊紀錄沒有兩腳 標明沒扣`() {
        val text = positionText(entry = null, sets = 1L)
        assertEquals("15 × 50 = 750（沒扣手續費和稅）", text.mine("最大獲利"))
        assertTrue(text.items.none { it.name == "手續費" || it.name == "期交稅" })
    }

    @Test
    fun `資金分配 取利扣預留金後一半可花`() {
        val allocation = OptionIncomeAllocation(
            takeProfitTotal = 3_000L, reserved = 1_500L,
            takeProfitSplits = listOf(OptionSpendSplit(spendBp = 5_000L, amount = 1_500L, spend = 750L)),
            reserveSplits = emptyList(), rentSplits = emptyList(), legacyReserveInRent = 0L,
            lossBeyondReserve = 0L, spent = 0L, donatedTotal = 300L,
            donation = OptionDonationProgress(year = 2026, target = 3_600L, donated = 300L, remaining = 3_300L)
        )
        val text = OptionFormulaText.allocation(allocation, config)
        assertEquals("3,000 − 1,500 = 1,500", text.mine("取利可用"))
        assertEquals("1,500 × 50% = 750；1,500 − 750 = 750", text.mine("取利的可花／滾回池子"))
        assertEquals("目前沒有。", text.mine("退回的預留金"))
        assertEquals("(750 ＋ 0 ＋ 0) − 0 − 300 = 450", text.mine("可花欠額"))
    }

    @Test
    fun `資金分配 用過兩種比例時各列一行再加合計 現在設定只當說明`() {
        val allocation = OptionIncomeAllocation(
            takeProfitTotal = 6_000L, reserved = 0L,
            takeProfitSplits = listOf(
                OptionSpendSplit(spendBp = 5_000L, amount = 1_500L, spend = 750L),
                OptionSpendSplit(spendBp = 0L, amount = 1_500L, spend = 0L)
            ),
            reserveSplits = listOf(OptionSpendSplit(spendBp = 0L, amount = 1_500L, spend = 0L)),
            rentSplits = listOf(OptionRentSplit(keepBp = 3_333L, buyBackBp = 3_333L, amount = 2_000L, keep = 667L, buyBack = 667L)),
            legacyReserveInRent = 1_500L, lossBeyondReserve = 0L, spent = 0L, donatedTotal = 0L,
            donation = OptionDonationProgress(year = 2026, target = 3_600L, donated = 0L, remaining = 3_600L)
        )
        val text = OptionFormulaText.allocation(allocation, config.copy(takeProfitSpendBp = 3_000L))
        assertEquals(
            "1,500 × 50% = 750；1,500 − 750 = 750\n1,500 × 0% = 0；1,500 − 0 = 1,500\n合計可花 750、滾回池子 2,250",
            text.mine("取利的可花／滾回池子")
        )
        assertTrue(text.items.first { it.name == "取利的可花／滾回池子" }.formula.contains("現在設定 30%"))
        assertTrue(text.mine("租金").startsWith("2,000，其中 1,500 是改版前"))
        assertEquals("2,250 ＋ 1,500 ＋ 667 = 4,417", text.mine("滾回備用金池"))
        assertEquals("667 − 0 − 0 = 667", text.mine("虧損準備餘額"))
        val cleared = OptionFormulaText.allocation(allocation.copy(lossReserveCleared = 667L), config)
        assertEquals("667 − 0 − 667 = 0", cleared.mine("虧損準備餘額"))
        assertEquals(text.mine("滾回備用金池"), cleared.mine("滾回備用金池"))
    }
}
