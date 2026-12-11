package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.HedgeSymbolConfig
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.PeriodTrades
import com.example.stock.core.domain.hedge.model.SpotHolding
import com.example.stock.core.domain.hedge.model.SpotTrade
import com.example.stock.core.domain.hedge.model.SpotTradeType
import java.math.BigDecimal
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 預期值來自任務卡 55 的已知答案（架構 10.5c）。未達目標 50%、已達目標 33.33%、賣出上限 20%、基準 300% */
class CheckpointResetCalculatorTest {

    private val rules = HedgeRules.DEFAULT
    private val configs = listOf(
        HedgeSymbolConfig(accountId = 1L, symbol = "0050", includeInExposure = true, weightTimes100 = 100L),
        HedgeSymbolConfig(accountId = 1L, symbol = "00685L", includeInExposure = true, weightTimes100 = 200L)
    )

    private fun reset(
        last: Long? = 700_000L,
        now: Long = 820_000L,
        period: PeriodTrades = PeriodTrades(bought = 20_000L, sold = 0L),
        reachedTarget: Boolean = false,
        sellSymbolValue: Long = 400_000L,
        originalMargin: Long? = 30_000L,
        equity: Long? = 95_000L
    ) = CheckpointResetCalculator.calculate(last, now, period, reachedTarget, sellSymbolValue, originalMargin, equity, rules)

    private fun trade(date: LocalDate, amount: Long, type: SpotTradeType = SpotTradeType.BUY, accountId: Long = 1L, symbol: String = "0050") =
        SpotTrade(accountId = accountId, symbol = symbol, date = date, type = type, amount = BigDecimal(amount))

    private fun periodOf(vararg trades: SpotTrade) =
        CheckpointResetCalculator.periodTrades(trades.toList(), configs, LocalDate(2026, 12, 1), LocalDate(2026, 12, 10))

    @Test
    fun `Google 文件例子 上次 70 萬 期間買 2 萬 現在 82 萬 增加 10 萬`() {
        assertEquals(100_000L, reset().increase)
    }

    @Test
    fun `未達目標 建議賣一半 本次可賣 50000`() {
        val result = reset(reachedTarget = false)

        assertEquals(50_000L, result.suggestedSell)
        assertEquals(50_000L, result.sellNow)
        assertEquals(0L, result.deferred)
    }

    @Test
    fun `已達目標 建議賣 33330`() {
        assertEquals(33_330L, reset(reachedTarget = true).suggestedSell)
    }

    @Test
    fun `有賣出 上次 70 萬 期間賣 3 萬 現在 76 萬 增加 9 萬`() {
        assertEquals(90_000L, reset(now = 760_000L, period = PeriodTrades(bought = 0L, sold = 30_000L)).increase)
    }

    @Test
    fun `下跌 增加金額為負 建議賣 0`() {
        val result = reset(now = 650_000L, period = PeriodTrades(0L, 0L))

        assertEquals(-50_000L, result.increase)
        assertEquals(0L, result.suggestedSell)
        assertEquals(0L, result.sellNow)
    }

    @Test
    fun `超過賣出上限 本次可賣 40000 下次再賣 10000`() {
        val result = reset(sellSymbolValue = 200_000L)

        assertEquals(50_000L, result.suggestedSell)
        assertEquals(40_000L, result.sellNow)
        assertEquals(10_000L, result.deferred)
    }

    @Test
    fun `拆分 先補期貨 15000 回到現金帳戶 35000`() {
        val result = reset(equity = 75_000L)

        assertEquals(50_000L, result.sellNow)
        assertEquals(15_000L, result.topUpFutures)
        assertEquals(35_000L, result.toCash)
    }

    @Test
    fun `期貨已在基準以上 先補期貨 0 全部回現金帳戶`() {
        val result = reset(equity = 95_000L)

        assertEquals(0L, result.topUpFutures)
        assertEquals(50_000L, result.toCash)
    }

    @Test
    fun `缺原始保證金 不算先補期貨 建議賣出照算`() {
        val result = reset(originalMargin = null)

        assertTrue(result.isMarginPerLotMissing)
        assertNull(result.topUpFutures)
        assertNull(result.toCash)
        assertEquals(50_000L, result.suggestedSell)
    }

    @Test
    fun `沒有起點 增加金額 null 不當掉`() {
        val result = reset(last = null)

        assertFalse(result.hasBaseline)
        assertNull(result.increase)
        assertEquals(0L, result.suggestedSell)
    }

    @Test
    fun `實際市值不乘權重 避險基礎照乘`() {
        val holdings = listOf(
            SpotHolding(accountId = 1L, symbol = "0050", shares = BigDecimal.ONE, price = BigDecimal(100_000)),
            SpotHolding(accountId = 1L, symbol = "00685L", shares = BigDecimal.ONE, price = BigDecimal(300_000))
        )

        assertEquals(400_000L, CheckpointResetCalculator.actualMarketValue(holdings, configs))
        assertEquals(700_000L, HedgeBaseCalculator.calculate(holdings, configs))
    }

    @Test
    fun `不勾選的帳戶買進不算`() {
        val period = periodOf(trade(LocalDate(2026, 12, 5), 50_000L, accountId = 2L))

        assertEquals(0L, period.bought)
    }

    @Test
    fun `紀錄當天的交易算在上一次 期間買進只算之後的`() {
        val period = periodOf(
            trade(LocalDate(2026, 12, 1), 10_000L),
            trade(LocalDate(2026, 12, 5), 20_000L)
        )

        assertEquals(20_000L, period.bought)
        assertEquals(100_000L, CheckpointResetCalculator.increase(700_000L, 820_000L, period))
    }

    @Test
    fun `減資退回的現金算期間賣出`() {
        val period = periodOf(trade(LocalDate(2026, 12, 5), 5_000L, type = SpotTradeType.CAPITAL_REDUCTION))

        assertEquals(5_000L, period.sold)
        assertEquals(0L, period.bought)
    }

    @Test
    fun `非新台幣帳戶與今天之後的交易不算`() {
        val period = periodOf(
            trade(LocalDate(2026, 12, 5), 1_000L).copy(currency = "USD"),
            trade(LocalDate(2026, 12, 11), 2_000L)
        )

        assertEquals(0L, period.bought)
    }
}
