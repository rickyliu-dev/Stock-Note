package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.MarginRecord
import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.FuturesPositionValuation
import com.example.stock.core.domain.hedge.model.FuturesPriceSource
import com.example.stock.core.domain.hedge.model.FuturesSide
import com.example.stock.core.domain.hedge.model.HedgeBandStatus
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.ResolvedFuturesPrice
import com.example.stock.core.domain.hedge.model.SpotPurchase
import java.math.BigDecimal
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 預期值來自 docs/避險功能架構.md 10.6 與任務卡 23（輔助 B） */
class OptionCalculatorsTest {

    private val rules = HedgeRules.DEFAULT
    private val srf = FuturesContractSpec(code = "SRF", displayName = "小型 0050 期貨", multiplier = 1_000L, proxySymbol = "0050")

    private fun purchase(symbol: String, amount: Long, weightTimes100: Long, counts: Boolean = true) =
        SpotPurchase(accountId = 1L, symbol = symbol, amount = amount, weightTimes100 = weightTimes100, countsTowardBase = counts)

    private fun shortValuation(
        id: Long,
        lots: Long,
        contractMonth: String = "202612",
        openDate: LocalDate = LocalDate(2026, 11, 2),
        openPriceTimes100: Long = 10_250L,
        currentPriceTimes100: Long = 10_000L,
        source: FuturesPriceSource = FuturesPriceSource.MANUAL
    ) = FuturesPositionValuation(
        position = FuturesPosition(
            id = id,
            contractCode = "SRF",
            contractMonth = contractMonth,
            side = FuturesSide.SHORT,
            lots = lots,
            openDate = openDate,
            openPriceTimes100 = openPriceTimes100
        ),
        spec = srf,
        price = ResolvedFuturesPrice(currentPriceTimes100, source),
        notional = currentPriceTimes100 * 10L * lots,
        profit = null
    )

    // ---------- 選擇 3 是否開放 ----------

    @Test
    fun `每口 102500 基礎 1070000 佔 9_58 趴 選擇 3 未開放`() {
        val result = OptionThreeCalculator.eligibility(BigDecimal(102_500), 1_070_000L, rules)

        assertFalse(result.isOpen)
        assertEquals(BigDecimal("9.58"), HedgeDisplayRounding.ratioToPercent(result.perLotRatio!!, decimals = 2))
    }

    @Test
    fun `每口 102500 基礎 2050000 剛好 5 趴 選擇 3 開放`() {
        assertTrue(OptionThreeCalculator.eligibility(BigDecimal(102_500), 2_050_000L, rules).isOpen)
    }

    @Test
    fun `比 5 趴多 1 元就不開放`() {
        assertFalse(OptionThreeCalculator.eligibility(BigDecimal(102_500), 2_049_999L, rules).isOpen)
    }

    @Test
    fun `沒有每口名目或避險基礎為 0 時不開放 也不會除以 0`() {
        assertFalse(OptionThreeCalculator.eligibility(null, 1_070_000L, rules).isOpen)
        assertFalse(OptionThreeCalculator.eligibility(BigDecimal(102_500), 0L, rules).isOpen)
    }

    // ---------- 選擇 3 試算 ----------

    @Test
    fun `空 3 口 SRF 現價 100 進場 102_50 平 1 口 淨空單名目 200000 鎖定獲利 2500`() {
        val result = OptionThreeCalculator.simulate(
            openValuations = listOf(shortValuation(id = 1L, lots = 3L)),
            closeLots = 1L,
            baseValue = 1_070_000L,
            netShortBefore = 300_000L,
            rules = rules
        )

        assertEquals(200_000L, result.netShortAfter)
        assertEquals(2_500L, result.lockedProfit)
        assertEquals(1, result.portions.size)
        assertEquals(1L, result.portions.single().lots)
    }

    @Test
    fun `平倉順序 近月先 同月份進場最早的先`() {
        val result = OptionThreeCalculator.simulate(
            openValuations = listOf(
                shortValuation(id = 3L, lots = 1L, contractMonth = "202701", openDate = LocalDate(2026, 11, 1)),
                shortValuation(id = 2L, lots = 1L, contractMonth = "202612", openDate = LocalDate(2026, 11, 9)),
                shortValuation(id = 1L, lots = 1L, contractMonth = "202612", openDate = LocalDate(2026, 11, 2))
            ),
            closeLots = 2L,
            baseValue = 1_070_000L,
            netShortBefore = 300_000L,
            rules = rules
        )

        assertEquals(listOf(1L, 2L), result.portions.map { it.position.id })
    }

    @Test
    fun `一筆部位只平一部分時只算平掉的口數`() {
        val result = OptionThreeCalculator.simulate(
            openValuations = listOf(
                shortValuation(id = 1L, lots = 2L, openDate = LocalDate(2026, 11, 2)),
                shortValuation(id = 2L, lots = 3L, openDate = LocalDate(2026, 11, 9))
            ),
            closeLots = 3L,
            baseValue = 1_070_000L,
            netShortBefore = 500_000L,
            rules = rules
        )

        assertEquals(listOf(2L, 1L), result.portions.map { it.lots })
        assertEquals(7_500L, result.lockedProfit)
        assertEquals(200_000L, result.netShortAfter)
    }

    @Test
    fun `平到無現價的部位時鎖定獲利為 0 並標示`() {
        val result = OptionThreeCalculator.simulate(
            openValuations = listOf(
                shortValuation(id = 1L, lots = 1L, currentPriceTimes100 = 10_250L, source = FuturesPriceSource.OPEN_PRICE)
            ),
            closeLots = 1L,
            baseValue = 1_070_000L,
            netShortBefore = 102_500L,
            rules = rules
        )

        assertEquals(0L, result.lockedProfit)
        assertTrue(result.hasPositionWithoutPrice)
        assertEquals(HedgeBandStatus.NO_SHORT, result.ratioAfter.status)
    }

    // ---------- 選擇 2 試算 ----------

    /** 卡 29：simulate 改收備用金池；權益 = 原始保證金 30,000 × 3 ＋ 可出金，現金 0，只為了帶出同樣的可出金金額 */
    private fun poolWithWithdrawable(withdrawable: Long) = ReservePoolCalculator.calculate(
        cashTotal = 0L,
        baseValue = 0L,
        latestMargin = MarginRecord(date = LocalDate(2026, 11, 16), equity = 90_000L + withdrawable, originalMarginTotal = 30_000L),
        netShortNotional = 307_500L,
        holdings = emptyList(),
        rules = rules,
        hasCashAccount = false
    )

    @Test
    fun `出金 100000 買權重 1 的標的 新基礎 1170000 比例 26_28 趴 區間內`() {
        val result = OptionTwoCalculator.simulate(
            baseValue = 1_070_000L,
            netShortNotional = 307_500L,
            pool = poolWithWithdrawable(200_000L),
            purchases = listOf(purchase("0050", 100_000L, 100L)),
            rules = rules
        )

        assertEquals(1_170_000L, result.baseAfter)
        assertEquals(BigDecimal("26.28"), HedgeDisplayRounding.ratioToPercent(result.ratioAfter.ratio!!, decimals = 2))
        assertEquals(HedgeBandStatus.IN_BAND, result.ratioAfter.status)
        assertEquals(HedgeBandStatus.IN_BAND, result.ratioBefore.status)
    }

    @Test
    fun `組合買進 10 萬 0050 加 10 萬 00685L 加 5 萬 2330 出金 250000 避險基礎增加 345000`() {
        val result = OptionTwoCalculator.simulate(
            baseValue = 1_070_000L,
            netShortNotional = 307_500L,
            pool = poolWithWithdrawable(300_000L),
            purchases = listOf(
                purchase("0050", 100_000L, 100L),
                purchase("00685L", 100_000L, 200L),
                purchase("2330", 50_000L, 90L)
            ),
            rules = rules
        )

        assertEquals(250_000L, result.totalAmount)
        assertEquals(345_000L, result.addedBase)
        assertEquals(1_415_000L, result.baseAfter)
    }

    @Test
    fun `買沒勾選計入的標的 避險基礎不變`() {
        val result = OptionTwoCalculator.simulate(
            baseValue = 1_070_000L,
            netShortNotional = 307_500L,
            pool = poolWithWithdrawable(200_000L),
            purchases = listOf(purchase("2330", 100_000L, 90L, counts = false)),
            rules = rules
        )

        assertEquals(0L, result.addedBase)
        assertEquals(1_070_000L, result.baseAfter)
    }
}
