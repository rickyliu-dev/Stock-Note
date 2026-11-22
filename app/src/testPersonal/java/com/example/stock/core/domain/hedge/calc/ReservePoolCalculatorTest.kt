package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.HedgeCashAccountConfig
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.MarginRecord
import com.example.stock.core.domain.hedge.model.SpotAccount
import com.example.stock.core.domain.hedge.model.SpotHolding
import java.math.BigDecimal
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 預期值來自 docs/避險功能架構.md 10.6b（卡 29）。T 倍數 4.5、基準 300%、下限 200%、賣出上限 20% */
class ReservePoolCalculatorTest {

    private val rules = HedgeRules.DEFAULT

    private fun margin(equity: Long, original: Long) =
        MarginRecord(date = LocalDate(2026, 11, 21), equity = equity, originalMarginTotal = original)

    private fun holding(symbol: String, value: Long) =
        SpotHolding(accountId = 1L, symbol = symbol, shares = BigDecimal.ONE, price = BigDecimal(value))

    private fun pool(
        cash: Long,
        margin: MarginRecord?,
        notional: Long = 0L,
        holdings: List<SpotHolding> = emptyList(),
        rules: HedgeRules = this.rules,
        addLots: Long = 0L,
        marginPerLot: Long = 0L
    ) = ReservePoolCalculator.calculate(cash, margin, notional, holdings, rules, hasCashAccount = true, addLots, marginPerLot)

    @Test
    fun `現金合計 只算勾選的新台幣且開現金管理的帳戶`() {
        val accounts = listOf(
            SpotAccount(1L, "A", "TWD", cashManagementEnabled = true),
            SpotAccount(2L, "B", "TWD", cashManagementEnabled = true),
            SpotAccount(3L, "C", "USD", cashManagementEnabled = true)
        )
        val balances = mapOf(1L to BigDecimal(50_000), 2L to BigDecimal(30_000), 3L to BigDecimal(1_000))
        val configs = listOf(HedgeCashAccountConfig(1L, true), HedgeCashAccountConfig(3L, true))

        val rows = HedgeCashAccountCalculator.rows(accounts, balances, configs)

        assertEquals(50_000L, HedgeCashAccountCalculator.cashTotal(rows))
        val c = rows.single { it.accountId == 3L }
        assertFalse(c.isSelectable)
        assertFalse(c.included)
    }

    @Test
    fun `沒開現金管理的帳戶不能勾 也沒有現金`() {
        val rows = HedgeCashAccountCalculator.rows(
            listOf(SpotAccount(1L, "A", "TWD", cashManagementEnabled = false)),
            mapOf(1L to BigDecimal(50_000)),
            listOf(HedgeCashAccountConfig(1L, true))
        )

        assertEquals(HedgeCashAccountCalculator.REASON_NO_CASH_MANAGEMENT, rows.single().disabledReason)
        assertNull(rows.single().cashBalance)
        assertEquals(0L, HedgeCashAccountCalculator.cashTotal(rows))
    }

    @Test
    fun `可買 全用現金`() {
        val result = pool(cash = 50_000L, margin = margin(95_000L, 30_000L))

        assertEquals(145_000L, result.pool)
        assertEquals(135_000L, result.reserveTarget)
        assertEquals(10_000L, result.buyable)
        assertEquals(10_000L, result.buyFromCash)
        assertEquals(0L, result.buyFromWithdraw)
    }

    @Test
    fun `可買 要出金 不超過可出金不加註`() {
        val result = pool(cash = 10_000L, margin = margin(150_000L, 30_000L))

        assertEquals(160_000L, result.pool)
        assertEquals(25_000L, result.buyable)
        assertEquals(10_000L, result.buyFromCash)
        assertEquals(15_000L, result.buyFromWithdraw)
        assertEquals(60_000L, result.withdrawable)
        assertFalse(result.withdrawExceedsBase)
    }

    @Test
    fun `缺口 賣出參考取賣出上限與缺口較小者`() {
        val result = pool(cash = 5_000L, margin = margin(95_000L, 30_000L), holdings = listOf(holding("00685L", 100_000L)))

        assertEquals(100_000L, result.pool)
        assertEquals(35_000L, result.gap)
        assertEquals(20_000L, result.sellReference)
        assertEquals(0L, result.buyable)
    }

    @Test
    fun `補回基準 現金不足`() {
        val result = pool(cash = 10_000L, margin = margin(75_000L, 30_000L))

        assertEquals(15_000L, result.topUpToBase)
        assertEquals(5_000L, result.topUpCashShort)
    }

    @Test
    fun `距 200 趴的漲幅`() {
        val result = pool(cash = 0L, margin = margin(95_000L, 30_000L), notional = 307_500L)

        // (95,000 − 60,000) ÷ 307,500 = 11.38…%
        assertEquals(BigDecimal("11.38"), result.distanceToFloor!!.movePointRight(2).setScale(2, java.math.RoundingMode.DOWN))
    }

    @Test
    fun `加空可動用 現金加可出金 不夠的部分要賣`() {
        // 權益 95,000、原始保證金 30,000 → 可出金 5,000
        val result = pool(
            cash = 20_000L, margin = margin(95_000L, 30_000L),
            holdings = listOf(holding("00685L", 100_000L)), addLots = 1L, marginPerLot = 10_000L
        )
        val add = result.addShort!!

        assertEquals(30_000L, add.requiredForSuggested)
        assertEquals(25_000L, add.available)
        assertEquals(1L, add.affordableAddLots)
        assertEquals(5_000L, add.toSell)
    }

    @Test
    fun `少加一口 可動用加賣出上限不夠兩口時只加一口`() {
        val result = pool(
            cash = 20_000L, margin = margin(95_000L, 30_000L),
            holdings = listOf(holding("00685L", 100_000L)), addLots = 2L, marginPerLot = 10_000L
        )
        val add = result.addShort!!

        assertEquals(60_000L, add.requiredForSuggested)
        assertEquals(1L, add.affordableAddLots)
        assertEquals(15_000L, add.shortfall)
    }

    @Test
    fun `加空後的 T`() {
        val result = pool(
            cash = 100_000L, margin = margin(95_000L, 30_000L), addLots = 1L, marginPerLot = 10_000L
        )

        assertEquals(180_000L, result.addShort!!.reserveTargetAfter)
    }

    @Test
    fun `改倍數 5_0 倍 T 跟著變`() {
        val result = pool(cash = 0L, margin = margin(95_000L, 30_000L), rules = rules.copy(reserveMultipleTimes100 = 500L))

        assertEquals(150_000L, result.reserveTarget)
    }

    @Test
    fun `沒有維持率紀錄 總池只有現金 T 為 0 標示沒有紀錄`() {
        val result = pool(cash = 50_000L, margin = null)

        assertEquals(50_000L, result.pool)
        assertEquals(0L, result.reserveTarget)
        assertFalse(result.hasMarginRecord)
        assertNull(result.distanceToFloor)
    }

    @Test
    fun `不用加空時沒有加空資金`() {
        assertNull(pool(cash = 0L, margin = margin(95_000L, 30_000L)).addShort)
        assertTrue(pool(cash = 0L, margin = margin(95_000L, 30_000L), addLots = 1L, marginPerLot = 0L).addShort!!.isMarginPerLotMissing)
    }
}
