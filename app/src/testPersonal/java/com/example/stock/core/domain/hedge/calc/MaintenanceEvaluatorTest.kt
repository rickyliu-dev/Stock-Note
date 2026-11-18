package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.MaintenanceStatus
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 預期值來自 docs/避險功能架構.md 10.5 */
class MaintenanceEvaluatorTest {

    private val rules = HedgeRules.DEFAULT

    @Test
    fun `權益 95000 原始保證金 30000 維持率 316_67 正常 可出金 5000`() {
        val result = MaintenanceEvaluator.evaluate(equity = 95_000L, originalMarginTotal = 30_000L, rules = rules)

        assertEquals(BigDecimal("316.67"), result.ratioPct)
        assertEquals(MaintenanceStatus.OK, result.status)
        assertEquals(5_000L, result.withdrawable)
    }

    @Test
    fun `維持率剛好 300 趴時正常 可出金 0`() {
        val result = MaintenanceEvaluator.evaluate(90_000L, 30_000L, rules)

        assertEquals(MaintenanceStatus.OK, result.status)
        assertEquals(0L, result.withdrawable)
    }

    @Test
    fun `權益 75000 原始保證金 30000 維持率 250 低於基準 可出金 0`() {
        val result = MaintenanceEvaluator.evaluate(75_000L, 30_000L, rules)

        assertEquals(BigDecimal("250.00"), result.ratioPct)
        assertEquals(MaintenanceStatus.BELOW_BASE, result.status)
        assertEquals(0L, result.withdrawable)
    }

    @Test
    fun `維持率剛好 200 趴時是低於基準不是必補`() {
        assertEquals(MaintenanceStatus.BELOW_BASE, MaintenanceEvaluator.evaluate(60_000L, 30_000L, rules).status)
    }

    @Test
    fun `權益 59999 原始保證金 30000 時必補`() {
        assertEquals(MaintenanceStatus.MUST_TOP_UP, MaintenanceEvaluator.evaluate(59_999L, 30_000L, rules).status)
    }

    @Test
    fun `原始保證金為 0 時狀態為 NO_POSITION 且沒有維持率`() {
        val result = MaintenanceEvaluator.evaluate(95_000L, 0L, rules)

        assertEquals(MaintenanceStatus.NO_POSITION, result.status)
        assertNull(result.ratioPct)
        assertEquals(0L, result.withdrawable)
    }

    @Test
    fun `只比 300 趴少 1 元時仍是低於基準`() {
        assertEquals(MaintenanceStatus.BELOW_BASE, MaintenanceEvaluator.evaluate(89_999L, 30_000L, rules).status)
    }

    @Test
    fun `基準改成 250 趴後可出金金額跟著變`() {
        val result = MaintenanceEvaluator.evaluate(95_000L, 30_000L, rules.copy(maintenanceBasePct = 250L))

        assertEquals(20_000L, result.withdrawable)
    }
}
