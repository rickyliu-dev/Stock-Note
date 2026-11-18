package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.HedgeSymbolConfig
import com.example.stock.core.domain.hedge.model.HedgeBandStatus
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.SpotHolding
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

/** 預期值來自 docs/避險功能架構.md 10.1 */
class HedgeBaseCalculatorTest {

    /** 「市值」用 股數 1 × 價格 的方式輸入 */
    private fun marketValue(symbol: String, value: Long, accountId: Long = 1L) = SpotHolding(
        accountId = accountId,
        symbol = symbol,
        shares = BigDecimal.ONE,
        price = BigDecimal(value)
    )

    private fun holding(symbol: String, shares: String, price: String, accountId: Long = 1L) = SpotHolding(
        accountId = accountId,
        symbol = symbol,
        shares = BigDecimal(shares),
        price = BigDecimal(price)
    )

    private fun config(symbol: String, weightTimes100: Long, include: Boolean = true, accountId: Long = 1L) =
        HedgeSymbolConfig(accountId, symbol, include, weightTimes100)

    private val etfHoldings = listOf(
        marketValue("0050", 4_513L),
        marketValue("006208", 240_750L),
        marketValue("00685L", 331_344L)
    )

    @Test
    fun `ETF 權重全部勾選時避險基礎為 907951`() {
        val configs = listOf(config("0050", 100L), config("006208", 100L), config("00685L", 200L))

        assertEquals(907_951L, HedgeBaseCalculator.calculate(etfHoldings, configs))
    }

    @Test
    fun `取消勾選 006208 後避險基礎為 667201`() {
        val configs = listOf(
            config("0050", 100L),
            config("006208", 100L, include = false),
            config("00685L", 200L)
        )

        assertEquals(667_201L, HedgeBaseCalculator.calculate(etfHoldings, configs))
    }

    @Test
    fun `個股用 beta 權重 2330 一百股一千元乘 0_9 為 90000`() {
        val holdings = listOf(holding("2330", shares = "100", price = "1000"))

        assertEquals(90_000L, HedgeBaseCalculator.calculate(holdings, listOf(config("2330", 90L))))
    }

    @Test
    fun `個股用 beta 權重 2890 一萬股 25 元乘 0_4 為 100000`() {
        val holdings = listOf(holding("2890", shares = "10000", price = "25"))

        assertEquals(100_000L, HedgeBaseCalculator.calculate(holdings, listOf(config("2890", 40L))))
    }

    @Test
    fun `同一代號在兩個帳戶時只算有勾選的帳戶`() {
        val holdings = listOf(
            marketValue("0050", 100_000L, accountId = 1L),
            marketValue("0050", 250_000L, accountId = 2L)
        )
        val configs = listOf(
            config("0050", 100L, include = true, accountId = 1L),
            config("0050", 100L, include = false, accountId = 2L)
        )

        assertEquals(100_000L, HedgeBaseCalculator.calculate(holdings, configs))
    }

    @Test
    fun `持股存在但沒設定過的標的不計入`() {
        val holdings = listOf(marketValue("0050", 100_000L), marketValue("2330", 500_000L))

        assertEquals(100_000L, HedgeBaseCalculator.calculate(holdings, listOf(config("0050", 100L))))
    }

    @Test
    fun `全部沒勾時避險基礎為 0 且狀態為 NO_BASE`() {
        val configs = listOf(
            config("0050", 100L, include = false),
            config("006208", 100L, include = false),
            config("00685L", 200L, include = false)
        )

        val base = HedgeBaseCalculator.calculate(etfHoldings, configs)

        assertEquals(0L, base)
        assertEquals(
            HedgeBandStatus.NO_BASE,
            HedgeRatioEvaluator.evaluate(netShortNotional = 205_000L, baseValue = base, rules = HedgeRules.DEFAULT).status
        )
    }

    @Test
    fun `有設定但沒有持股的列不影響結果`() {
        val configs = listOf(config("0050", 100L), config("2330", 90L))

        assertEquals(4_513L, HedgeBaseCalculator.calculate(listOf(marketValue("0050", 4_513L)), configs))
    }

    @Test
    fun `每一檔加總後才四捨五入到元`() {
        // 兩檔各 0.5 元：先加總是 1 元；如果各自四捨五入會變成 2 元
        val holdings = listOf(
            holding("A", shares = "1", price = "0.5"),
            holding("B", shares = "1", price = "0.5")
        )
        val configs = listOf(config("A", 100L), config("B", 100L))

        assertEquals(1L, HedgeBaseCalculator.calculate(holdings, configs))
    }

    @Test
    fun `非新台幣帳戶的持股即使有勾選也不計入`() {
        val holdings = listOf(
            marketValue("0050", 100_000L, accountId = 1L),
            SpotHolding(accountId = 2L, symbol = "AAPL", shares = BigDecimal(10), price = BigDecimal(200), currency = "USD")
        )
        val configs = listOf(
            config("0050", 100L, accountId = 1L),
            config("AAPL", 100L, accountId = 2L)
        )

        assertEquals(100_000L, HedgeBaseCalculator.calculate(holdings, configs))
    }

    @Test
    fun `幣別比對忽略大小寫與前後空白`() {
        val holdings = listOf(
            SpotHolding(accountId = 1L, symbol = "0050", shares = BigDecimal.ONE, price = BigDecimal(100_000), currency = " twd ")
        )

        assertEquals(100_000L, HedgeBaseCalculator.calculate(holdings, listOf(config("0050", 100L))))
    }
}
