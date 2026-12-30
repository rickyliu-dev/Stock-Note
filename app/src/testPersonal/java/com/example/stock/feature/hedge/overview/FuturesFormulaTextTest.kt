package com.example.stock.feature.hedge.overview

import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.ReservePool
import com.example.stock.core.domain.hedge.model.ReservePoolClaims
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

/** 期貨分頁的公式說明：備用金池代入你的數字 */
class FuturesFormulaTextTest {

    @Test
    fun `備用金池 總池 目標 達成率 差額`() {
        val pool = ReservePool(
            cashTotal = 200_000L,
            equity = 800_000L,
            originalMarginTotal = 300_000L,
            withdrawable = 0L,
            baseValue = 3_000_000L,
            pool = 1_000_000L,
            reserveTarget = 999_900L,
            achievementRate = BigDecimal("1.0001"),
            difference = 100L,
            buyFromCash = 100L,
            buyFromWithdraw = 0L,
            gap = 0L,
            sellReference = 0L,
            distanceToFloor = null,
            hasMarginRecord = true,
            hasCashAccount = true,
            addShort = null
        )
        val text = FuturesFormulaText.reservePool(pool, HedgeRules.DEFAULT)
        fun mine(name: String) = text.items.first { it.name == name }.mine
        assertEquals("200,000 ＋ 800,000 = 1,000,000", mine("總池"))
        assertEquals("3,000,000 × 33.33% = 999,900", mine("目標 T"))
        assertEquals("1,000,000 ÷ 999,900 = 100.01%", mine("達成率"))
        assertEquals("1,000,000 − 999,900 = 100", mine("差額"))
        assertEquals("100 − 0 = 100", mine("可買回"))

        fun buyable(p: ReservePool) = FuturesFormulaText.reservePool(p, HedgeRules.DEFAULT).items.first { it.name == "可買回" }.mine
        assertEquals("100 − 30 = 70", buyable(pool.copy(claims = ReservePoolClaims(unspent = 30L, reserved = 0L))))
        assertEquals("100 − 328，不夠扣 → 0", buyable(pool.copy(claims = ReservePoolClaims(unspent = 328L, reserved = 0L))))
        assertEquals("還沒溢出 → 0", buyable(pool.copy(difference = -5L)))
    }
}
