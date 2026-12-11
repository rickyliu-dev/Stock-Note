package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.MaintenanceAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 預期值來自任務卡 54 的已知答案（架構 6.7 v1.16）。下限 200、基準 300、出金門檻 400、賣出上限 20%，原始保證金 30,000 */
class MaintenanceActionCalculatorTest {

    private val rules = HedgeRules.DEFAULT

    private fun action(
        equity: Long,
        cash: Long = 0L,
        sellSymbolValue: Long = 0L,
        margin: Long = 30_000L,
        rules: HedgeRules = this.rules
    ) = MaintenanceActionCalculator.calculate(equity, margin, cash, sellSymbolValue, rules)

    @Test
    fun `剛好 400 趴 出金 30000`() {
        assertEquals(MaintenanceAction.Withdraw(30_000L), action(equity = 120_000L))
    }

    @Test
    fun `450 趴 出金 45000`() {
        assertEquals(MaintenanceAction.Withdraw(45_000L), action(equity = 135_000L))
    }

    @Test
    fun `差 1 元到 400 趴 不動`() {
        assertEquals(MaintenanceAction.Hold, action(equity = 119_999L))
    }

    @Test
    fun `316 趴 不動 舊規則的可出金 5000 不再出金`() {
        assertEquals(MaintenanceAction.Hold, action(equity = 95_000L))
    }

    @Test
    fun `250 趴 不動 不再提示補回基準`() {
        assertEquals(MaintenanceAction.Hold, action(equity = 75_000L, cash = 10_000L))
    }

    @Test
    fun `剛好 200 趴 不動 不是補回`() {
        assertEquals(MaintenanceAction.Hold, action(equity = 60_000L))
    }

    @Test
    fun `補回 現金夠 全部從現金`() {
        val result = action(equity = 59_999L, cash = 50_000L) as MaintenanceAction.TopUp

        assertEquals(30_001L, result.required)
        assertEquals(30_001L, result.fromCash)
        assertEquals(0L, result.toSell)
    }

    @Test
    fun `補回 現金不夠 賣 00685L 沒超過上限`() {
        val result = action(equity = 50_000L, cash = 20_000L, sellSymbolValue = 200_000L) as MaintenanceAction.TopUp

        assertEquals(40_000L, result.required)
        assertEquals(20_000L, result.fromCash)
        assertEquals(20_000L, result.toSell)
        assertEquals(40_000L, result.sellCap)
        assertEquals(0L, result.overCap)
    }

    @Test
    fun `補回 超過單次賣出上限`() {
        val result = action(equity = 50_000L, cash = 20_000L, sellSymbolValue = 50_000L) as MaintenanceAction.TopUp

        assertEquals(20_000L, result.toSell)
        assertEquals(10_000L, result.sellCap)
        assertEquals(10_000L, result.overCap)
    }

    @Test
    fun `沒有部位 原始保證金 0 沒有動作`() {
        assertNull(action(equity = 95_000L, margin = 0L))
    }

    @Test
    fun `改出金門檻 350 權益 105000 出金 15000`() {
        assertEquals(MaintenanceAction.Withdraw(15_000L), action(equity = 105_000L, rules = rules.copy(withdrawTriggerPct = 350L)))
    }

    @Test
    fun `改下限 250 基準 350 權益 74999 補回 30001`() {
        val result = action(
            equity = 74_999L, cash = 50_000L,
            rules = rules.copy(maintenanceFloorPct = 250L, maintenanceBasePct = 350L)
        ) as MaintenanceAction.TopUp

        assertEquals(30_001L, result.required)
        assertEquals(30_001L, result.fromCash)
    }
}
