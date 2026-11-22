package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.SpotHolding
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 預期值來自 docs/避險功能架構.md 10.6 與任務卡 22（輔助 A）。
 * 卡 29：保留水位、可動用備用金與完整試算（plan）由 ReservePoolCalculator 取代，那些測試移到 ReservePoolCalculatorTest／HedgeFundingUseCaseTest。
 */
class HedgeFundingCalculatorTest {

    private val rules = HedgeRules.DEFAULT

    private fun holding(symbol: String, value: Long, currency: String = "TWD", accountId: Long = 1L) =
        SpotHolding(accountId = accountId, symbol = symbol, shares = BigDecimal.ONE, price = BigDecimal(value), currency = currency)

    @Test
    fun `加 1 口 每口原始保證金 10000 所需資金 30000`() {
        assertEquals(30_000L, HedgeFundingCalculator.requiredFunding(1L, 10_000L, rules.maintenanceBasePct))
    }

    @Test
    fun `維持率基準改成 250 趴後所需資金跟著變`() {
        assertEquals(25_000L, HedgeFundingCalculator.requiredFunding(1L, 10_000L, 250L))
    }

    @Test
    fun `賣出上限 00685L 市值 100000 乘 20 趴 等於 20000 不受權重與外幣帳戶影響`() {
        val holdings = listOf(
            holding("00685L", 60_000L, accountId = 1L),
            holding("00685L", 40_000L, accountId = 2L),
            holding("00685L", 999_000L, currency = "USD", accountId = 3L),
            holding("0050", 500_000L)
        )

        val marketValue = HedgeFundingCalculator.sellSymbolMarketValue(holdings, "00685L")

        assertEquals(100_000L, marketValue)
        assertEquals(20_000L, HedgeFundingCalculator.sellCap(marketValue, rules.sellCapBp))
    }
}
